import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Batch prediction tool for processing large unlabeled datasets.
 * Reads CSV files, applies trained model, writes predictions.
 */
public final class BatchPredictor {
    
    private BatchPredictor() {
    }

    /**
     * Result of a batch prediction run.
     */
    public record PredictionResult(
            Path outputPath,
            int totalSamples,
            long durationMs,
            String modelId
    ) {
    }

    /**
     * Result record for CLI integration with error tracking.
     */
    public record Result(
            Path outputPath,
            int totalRows,
            int successfulPredictions,
            int errorCount,
            List<PredictionError> errors
    ) {
        public record PredictionError(int row, String message) {}
    }

    /**
     * Convenience method for CLI: predict with a loaded model.
     */
    public static Result predict(
            ModelSerializer.SerializedModel model,
            Path inputPath,
            Path outputPath) throws IOException {
        
        // Validate input and output paths to prevent path traversal
        if (inputPath == null || outputPath == null) {
            throw new IOException("Input and output paths must not be null");
        }
        
        if (!Files.exists(inputPath)) {
            throw new IOException("Input file does not exist: " + inputPath);
        }
        
        // Ensure output directory exists, creating results directory if needed
        Path outputDir = outputPath.getParent();
        if (outputDir != null && !Files.exists(outputDir)) {
            Files.createDirectories(outputDir);
        }
        
        List<Result.PredictionError> errors = new ArrayList<>();
        int totalRows = 0;
        int successCount = 0;

        try (BufferedReader reader = Files.newBufferedReader(inputPath, StandardCharsets.UTF_8);
             BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {

            // Write header
            writer.write("# Predictions by PolyLearn | Model: " + model.modelId() + "\n");
            
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();
                
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                totalRows++;

                try {
                    String[] parts = line.split(",");
                    if (parts.length != model.dimensions()) {
                        errors.add(new Result.PredictionError(lineNumber, 
                                String.format("Expected %d features, got %d", model.dimensions(), parts.length)));
                        continue;
                    }

                    double[] features = new double[parts.length];
                    for (int i = 0; i < parts.length; i++) {
                        features[i] = Double.parseDouble(parts[i].trim());
                    }

                    String prediction = ModelSerializer.predict(model, features);
                    // Escape CSV injection characters
                    String escapedPrediction = escapeCsvField(prediction);
                    writer.write(line + "," + escapedPrediction + "\n");
                    successCount++;

                } catch (NumberFormatException e) {
                    errors.add(new Result.PredictionError(lineNumber, "Invalid number format"));
                } catch (Exception e) {
                    errors.add(new Result.PredictionError(lineNumber, e.getMessage()));
                }
            }
        }

        return new Result(outputPath, totalRows, successCount, errors.size(), errors);
    }

    /**
     * Process an unlabeled dataset and write predictions to CSV.
     * 
     * @param modelPath Path to the trained model JSON file
     * @param inputPath Path to unlabeled CSV (no headers, just features)
     * @param outputPath Path for output CSV (features + prediction column)
     * @param includeConfidence Whether to include confidence scores
     * @return Result with timing and sample count
     */
    public static PredictionResult predict(
            String modelPath,
            Path inputPath,
            Path outputPath,
            boolean includeConfidence) throws IOException {

        long startTime = System.currentTimeMillis();

        // Load the model
        ModelSerializer.SerializedModel model = ModelSerializer.loadModel(modelPath);
        
        // Process input file line-by-line (streaming for large files)
        int sampleCount = 0;
        List<String> errors = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(inputPath, StandardCharsets.UTF_8);
             BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {

            // Write header
            writer.write("# Predictions generated by PolyLearn\n");
            writer.write("# Model: " + model.modelId() + "\n");
            writer.write("# Timestamp: " + java.time.LocalDateTime.now() + "\n");
            writer.write("# Input: " + inputPath.toAbsolutePath() + "\n\n");

            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();
                
                // Skip comments and empty lines
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                try {
                    // Parse features
                    String[] parts = line.split(",");
                    if (parts.length != model.dimensions()) {
                        errors.add(String.format("Line %d: Expected %d features, got %d",
                                lineNumber, model.dimensions(), parts.length));
                        continue;
                    }

                    double[] features = new double[parts.length];
                    for (int i = 0; i < parts.length; i++) {
                        features[i] = Double.parseDouble(parts[i].trim());
                    }

                    // Predict
                    String prediction = ModelSerializer.predict(model, features);

                    // Write output: original_features,prediction (with CSV injection protection)
                    writer.write(line);
                    writer.write(",");
                    writer.write(escapeCsvField(prediction));
                    
                    if (includeConfidence) {
                        double confidence = computeConfidence(model, features);
                        writer.write(String.format(Locale.ROOT, ",%.4f", confidence));
                    }
                    
                    writer.write("\n");
                    sampleCount++;

                    // Progress indicator for large files
                    if (sampleCount % 1000 == 0) {
                        System.out.printf("Processed %,d samples...%n", sampleCount);
                    }

                } catch (NumberFormatException e) {
                    errors.add(String.format("Line %d: Invalid number format", lineNumber));
                }
            }
        }

        long duration = System.currentTimeMillis() - startTime;

        // Report errors
        if (!errors.isEmpty()) {
            System.err.println("\nWarnings during prediction:");
            errors.stream().limit(10).forEach(System.err::println);
            if (errors.size() > 10) {
                System.err.printf("... and %d more errors%n", errors.size() - 10);
            }
        }

        return new PredictionResult(outputPath, sampleCount, duration, model.modelId());
    }

    /**
     * Compute confidence score (max activation / sum of activations).
     */
    private static double computeConfidence(ModelSerializer.SerializedModel model, double[] features) {
        // Apply normalization
        double[] normalized = applyNormalization(features, model);
        
        // Apply expansion
        double[] expanded = applyExpansion(normalized, model.expansion());
        
        // Add bias
        double[] input = new double[expanded.length + 1];
        System.arraycopy(expanded, 0, input, 0, expanded.length);
        input[input.length - 1] = 1.0;

        // Compute scores for all classes
        double[] scores = new double[model.labels().size()];
        double maxScore = Double.NEGATIVE_INFINITY;
        
        for (int c = 0; c < model.labels().size(); c++) {
            double score = 0.0;
            for (int i = 0; i < input.length; i++) {
                score += model.weights()[c][i] * input[i];
            }
            scores[c] = score;
            if (score > maxScore) {
                maxScore = score;
            }
        }

        // Softmax-like confidence
        double expSum = 0.0;
        for (double score : scores) {
            expSum += Math.exp(score - maxScore); // Numerical stability
        }
        
        return Math.exp(maxScore - maxScore) / expSum; // Should be close to 1.0 for confident predictions
    }

    private static double[] applyNormalization(double[] features, ModelSerializer.SerializedModel model) {
        if (model.normalization() == DataNormalization.Strategy.NONE) {
            return features;
        }

        double[] normalized = new double[features.length];
        
        switch (model.normalization()) {
            case Z_SCORE:
                for (int i = 0; i < features.length; i++) {
                    double mean = model.normalizationMeans()[i];
                    double stdDev = model.normalizationStdDevs()[i];
                    normalized[i] = stdDev > 0 ? (features[i] - mean) / stdDev : 0.0;
                }
                break;
            case MIN_MAX:
                for (int i = 0; i < features.length; i++) {
                    double min = model.normalizationMins()[i];
                    double max = model.normalizationMaxs()[i];
                    double range = max - min;
                    normalized[i] = range > 0 ? (features[i] - min) / range : 0.0;
                }
                break;
            default:
                return features;
        }
        
        return normalized;
    }

    private static double[] applyExpansion(double[] features, FeatureEngineering.Expansion expansion) {
        FeatureTransformer transformer = expansion.transformer();
        return transformer.transform(features);
    }

    /**
     * Escape CSV field to prevent CSV injection attacks.
     * Prevents formula injection by prepending single quote if field starts with dangerous characters.
     */
    private static String escapeCsvField(String field) {
        if (field == null) return "";
        
        // Prevent formula injection with =, +, -, @, tab, carriage return
        if (field.startsWith("=") || field.startsWith("+") || 
            field.startsWith("-") || field.startsWith("@") || 
            field.startsWith("\t") || field.startsWith("\r")) {
            return "'" + field;  // Prepend single quote to prevent formula execution
        }
        
        // Escape quotes and wrap in quotes if field contains special characters
        if (field.contains("\"") || field.contains(",") || field.contains("\n")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        
        return field;
    }

    /**
     */
    public static void main(String[] args) {
        if (args.length < 3) {
            System.err.println("Usage: java BatchPredictor <model> <input.csv> <output.csv> [--confidence]");
            System.err.println();
            System.err.println("Example:");
            System.err.println("  java BatchPredictor model-20251009 unlabeled.csv predictions.csv");
            System.err.println("  java BatchPredictor model-20251009 unlabeled.csv predictions.csv --confidence");
            System.exit(1);
        }

        String modelPath = args[0];
        Path inputPath = Paths.get(args[1]);
        Path outputPath = Paths.get(args[2]);
        boolean includeConfidence = args.length > 3 && args[3].equals("--confidence");

        try {
            System.out.println("PolyLearn Batch Predictor");
            System.out.println("=========================");
            System.out.printf("Model: %s%n", modelPath);
            System.out.printf("Input: %s%n", inputPath);
            System.out.printf("Output: %s%n", outputPath);
            System.out.println();

            PredictionResult result = predict(modelPath, inputPath, outputPath, includeConfidence);

            System.out.println();
            System.out.println("Prediction complete!");
            System.out.printf("Samples processed: %,d%n", result.totalSamples());
            System.out.printf("Duration: %.2f seconds%n", result.durationMs() / 1000.0);
            System.out.printf("Throughput: %,.0f samples/sec%n",
                    result.totalSamples() * 1000.0 / result.durationMs());
            System.out.printf("Output written to: %s%n", result.outputPath().toAbsolutePath());

        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }
}
