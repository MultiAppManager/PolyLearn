import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Handles serialization and deserialization of trained Perceptron models.
 * Models are saved as JSON files containing weights, config, and metadata.
 */
public final class ModelSerializer {
    private static final Path MODELS_DIR = Paths.get("artifacts", "models");
    private static final DateTimeFormatter TIMESTAMP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    private ModelSerializer() {
    }

    /**
     * Saved model metadata and weights.
     */
    public record SerializedModel(
            String modelId,
            String timestamp,
            String datasetLabel,
            int samples,
            int dimensions,
            List<String> labels,
            double accuracy,
            double macroF1,
            TrainingConfig config,
            FeatureEngineering.Expansion expansion,
            DataNormalization.Strategy normalization,
            double[] normalizationMeans,
            double[] normalizationStdDevs,
            double[] normalizationMins,
            double[] normalizationMaxs,
            double[][] weights
    ) {
    }

    /**
     * Result of a save operation.
     */
    public record SaveResult(Path path, String modelId) {
    }

    /**
     * Save a trained perceptron model to disk.
     */
    public static SaveResult saveModel(
            Perceptron perceptron,
            String datasetLabel,
            int samples,
            int dimensions,
            DataNormalization.Result normalizationResult,
            String customName) throws IOException {

        Files.createDirectories(MODELS_DIR);

        String timestamp = LocalDateTime.now().format(TIMESTAMP_FMT);
        String modelId = customName != null && !customName.isBlank()
                ? sanitizeFilename(customName)
                : "model-" + timestamp;

        Path modelPath = MODELS_DIR.resolve(modelId + ".json");

        // Extract normalization parameters
        double[] means = new double[0];
        double[] stdDevs = new double[0];
        double[] mins = new double[0];
        double[] maxs = new double[0];

        if (normalizationResult != null) {
            DataNormalization.Stats stats = normalizationResult.stats();
            if (stats != null) {
                means = stats.means();
                stdDevs = stats.stdDevs();
                mins = stats.mins();
                maxs = stats.maxs();
            }
        }

        SerializedModel model = new SerializedModel(
                modelId,
                timestamp,
                datasetLabel,
                samples,
                dimensions,
                perceptron.labels(),
                perceptron.accuracy(),
                perceptron.macroF1(),
                perceptron.config(),
                perceptron.expansion(),
                normalizationResult != null ? normalizationResult.strategy() : DataNormalization.Strategy.NONE,
                means,
                stdDevs,
                mins,
                maxs,
                perceptron.weights()
        );

        String json = toJson(model);
        Files.writeString(modelPath, json, StandardCharsets.UTF_8);

        return new SaveResult(modelPath, modelId);
    }

    /**
     * Load a trained model from disk.
     */
    public static SerializedModel loadModel(String modelId) throws IOException {
        Path modelPath = MODELS_DIR.resolve(modelId + ".json");
        if (!Files.exists(modelPath)) {
            modelPath = Paths.get(modelId); // Try as absolute path
            if (!Files.exists(modelPath)) {
                throw new IOException("Model not found: " + modelId);
            }
        }

        String json = Files.readString(modelPath, StandardCharsets.UTF_8);
        return fromJson(json);
    }

    /**
     * List all available models.
     */
    public static List<Path> listModels() throws IOException {
        if (!Files.exists(MODELS_DIR)) {
            return List.of();
        }

        try (var stream = Files.list(MODELS_DIR)) {
            return stream
                    .filter(p -> p.toString().endsWith(".json"))
                    .sorted()
                    .toList();
        }
    }

    /**
     * Predict using a loaded model.
     */
    public static String predict(SerializedModel model, double[] features) {
        // Apply normalization if needed
        double[] normalizedFeatures = applyNormalization(features, model);

        // Apply feature expansion
        double[] expandedFeatures = applyExpansion(normalizedFeatures, model.expansion());

        // Add bias term
        double[] input = new double[expandedFeatures.length + 1];
        System.arraycopy(expandedFeatures, 0, input, 0, expandedFeatures.length);
        input[input.length - 1] = 1.0; // bias

        // Validate weights dimensions
        if (model.weights().length == 0) {
            throw new IllegalStateException("Model has no weights");
        }
        if (model.weights()[0].length != input.length) {
            throw new IllegalStateException(String.format(
                    "Weight dimension mismatch: weights[0].length=%d, input.length=%d (features=%d, expanded=%d)",
                    model.weights()[0].length, input.length, features.length, expandedFeatures.length));
        }

        // One-vs-rest prediction
        double maxScore = Double.NEGATIVE_INFINITY;
        int bestClass = 0;

        for (int c = 0; c < model.labels().size(); c++) {
            double score = 0.0;
            for (int i = 0; i < input.length; i++) {
                score += model.weights()[c][i] * input[i];
            }
            if (score > maxScore) {
                maxScore = score;
                bestClass = c;
            }
        }

        return model.labels().get(bestClass);
    }

    /**
     * Batch prediction for multiple samples.
     */
    public static List<String> predictBatch(SerializedModel model, List<double[]> featureList) {
        List<String> predictions = new ArrayList<>(featureList.size());
        for (double[] features : featureList) {
            predictions.add(predict(model, features));
        }
        return predictions;
    }

    private static double[] applyNormalization(double[] features, SerializedModel model) {
        if (model.normalization() == DataNormalization.Strategy.NONE) {
            return features;
        }

        // Validate feature count matches model dimensions
        if (features.length != model.dimensions()) {
            throw new IllegalArgumentException(String.format(
                    "Feature count mismatch: expected %d, got %d",
                    model.dimensions(), features.length));
        }

        double[] normalized = new double[features.length];
        
        switch (model.normalization()) {
            case Z_SCORE:
                if (model.normalizationMeans().length == 0 || model.normalizationStdDevs().length == 0) {
                    return features; // No normalization params available
                }
                for (int i = 0; i < features.length; i++) {
                    double mean = model.normalizationMeans()[i];
                    double stdDev = model.normalizationStdDevs()[i];
                    normalized[i] = stdDev > 0 ? (features[i] - mean) / stdDev : 0.0;
                }
                break;
            case MIN_MAX:
                if (model.normalizationMins().length == 0 || model.normalizationMaxs().length == 0) {
                    return features; // No normalization params available
                }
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

    private static String sanitizeFilename(String name) {
        return name.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    // Simple JSON serialization (avoiding external dependencies)
    private static String toJson(SerializedModel model) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append(String.format("  \"modelId\": \"%s\",\n", model.modelId()));
        json.append(String.format("  \"timestamp\": \"%s\",\n", model.timestamp()));
        json.append(String.format("  \"datasetLabel\": \"%s\",\n", model.datasetLabel()));
        json.append(String.format("  \"samples\": %d,\n", model.samples()));
        json.append(String.format("  \"dimensions\": %d,\n", model.dimensions()));
        json.append(String.format("  \"accuracy\": %.8f,\n", model.accuracy()));
        json.append(String.format("  \"macroF1\": %.8f,\n", model.macroF1()));
        
        // Labels
        json.append("  \"labels\": [");
        for (int i = 0; i < model.labels().size(); i++) {
            if (i > 0) json.append(", ");
            json.append("\"").append(model.labels().get(i)).append("\"");
        }
        json.append("],\n");

        // Config
        json.append("  \"config\": {\n");
        json.append(String.format("    \"learningRate\": %.8f,\n", model.config().learningRate()));
        json.append(String.format("    \"maxEpochs\": %d,\n", model.config().maxEpochs()));
        json.append(String.format("    \"adaptiveLearningRate\": %s,\n", model.config().adaptiveLearningRate()));
        json.append(String.format("    \"decay\": %.8f,\n", model.config().decay()));
        json.append(String.format("    \"momentum\": %.8f\n", model.config().momentum()));
        json.append("  },\n");

        json.append(String.format("  \"expansion\": \"%s\",\n", model.expansion().name()));
        json.append(String.format("  \"normalization\": \"%s\",\n", model.normalization().name()));

        // Normalization arrays
        json.append("  \"normalizationMeans\": ").append(arrayToJson(model.normalizationMeans())).append(",\n");
        json.append("  \"normalizationStdDevs\": ").append(arrayToJson(model.normalizationStdDevs())).append(",\n");
        json.append("  \"normalizationMins\": ").append(arrayToJson(model.normalizationMins())).append(",\n");
        json.append("  \"normalizationMaxs\": ").append(arrayToJson(model.normalizationMaxs())).append(",\n");

        // Weights
        json.append("  \"weights\": [\n");
        for (int i = 0; i < model.weights().length; i++) {
            if (i > 0) json.append(",\n");
            json.append("    ").append(arrayToJson(model.weights()[i]));
        }
        json.append("\n  ]\n");

        json.append("}");
        return json.toString();
    }

    private static String arrayToJson(double[] array) {
        if (array.length == 0) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < array.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(String.format(Locale.ROOT, "%.8f", array[i]));
        }
        sb.append("]");
        return sb.toString();
    }

    private static SerializedModel fromJson(String json) {
        // Simple JSON parser (in production, use Jackson or Gson)
        // This is a minimal implementation for demonstration
        
        String modelId = extractString(json, "modelId");
        String timestamp = extractString(json, "timestamp");
        String datasetLabel = extractString(json, "datasetLabel");
        int samples = extractInt(json, "samples");
        int dimensions = extractInt(json, "dimensions");
        double accuracy = extractDouble(json, "accuracy");
        double macroF1 = extractDouble(json, "macroF1");
        
        List<String> labels = extractStringArray(json, "labels");
        
        // Extract config
        String configBlock = extractBlock(json, "config");
        double learningRate = extractDouble(configBlock, "learningRate");
        int maxEpochs = extractInt(configBlock, "maxEpochs");
        boolean adaptiveLR = extractBoolean(configBlock, "adaptiveLearningRate");
        double decay = extractDouble(configBlock, "decay");
        double momentum = extractDouble(configBlock, "momentum");
        TrainingConfig config = new TrainingConfig(learningRate, maxEpochs, adaptiveLR, decay, momentum);
        
        FeatureEngineering.Expansion expansion = FeatureEngineering.Expansion.valueOf(extractString(json, "expansion"));
        DataNormalization.Strategy normalization = DataNormalization.Strategy.valueOf(extractString(json, "normalization"));
        
        double[] normalizationMeans = extractDoubleArray(json, "normalizationMeans");
        double[] normalizationStdDevs = extractDoubleArray(json, "normalizationStdDevs");
        double[] normalizationMins = extractDoubleArray(json, "normalizationMins");
        double[] normalizationMaxs = extractDoubleArray(json, "normalizationMaxs");
        
        double[][] weights = extract2DArray(json, "weights");
        
        return new SerializedModel(
                modelId, timestamp, datasetLabel, samples, dimensions,
                labels, accuracy, macroF1, config, expansion, normalization,
                normalizationMeans, normalizationStdDevs, normalizationMins, normalizationMaxs,
                weights
        );
    }

    private static String extractString(String json, String key) {
        String pattern = "\"" + key + "\":\\s*\"([^\"]+)\"";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : "";
    }

    private static int extractInt(String json, String key) {
        String pattern = "\"" + key + "\":\\s*(\\d+)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static double extractDouble(String json, String key) {
        String pattern = "\"" + key + "\":\\s*([\\d.eE+-]+)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        return m.find() ? Double.parseDouble(m.group(1)) : 0.0;
    }

    private static boolean extractBoolean(String json, String key) {
        String pattern = "\"" + key + "\":\\s*(true|false)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        return m.find() && m.group(1).equals("true");
    }

    private static List<String> extractStringArray(String json, String key) {
        String pattern = "\"" + key + "\":\\s*\\[([^\\]]+)\\]";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (!m.find()) return List.of();
        
        String content = m.group(1);
        List<String> result = new ArrayList<>();
        java.util.regex.Pattern itemPattern = java.util.regex.Pattern.compile("\"([^\"]+)\"");
        java.util.regex.Matcher itemMatcher = itemPattern.matcher(content);
        while (itemMatcher.find()) {
            result.add(itemMatcher.group(1));
        }
        return result;
    }

    private static double[] extractDoubleArray(String json, String key) {
        String pattern = "\"" + key + "\":\\s*\\[([^\\]]+)\\]";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (!m.find()) return new double[0];
        
        String content = m.group(1).trim();
        if (content.isEmpty()) return new double[0];
        
        String[] parts = content.split(",");
        double[] result = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = Double.parseDouble(parts[i].trim());
        }
        return result;
    }

    private static double[][] extract2DArray(String json, String key) {
        // Find the array start
        String marker = "\"" + key + "\":";
        int startIndex = json.indexOf(marker);
        if (startIndex == -1) return new double[0][0];
        
        // Find the opening bracket
        int openBracket = json.indexOf('[', startIndex);
        if (openBracket == -1) return new double[0][0];
        
        // Find the matching closing bracket (accounting for nested brackets)
        int bracketCount = 0;
        int closeIndex = -1;
        for (int i = openBracket; i < json.length(); i++) {
            if (json.charAt(i) == '[') bracketCount++;
            else if (json.charAt(i) == ']') {
                bracketCount--;
                if (bracketCount == 0) {
                    closeIndex = i;
                    break;
                }
            }
        }
        
        if (closeIndex == -1) return new double[0][0];
        
        // Extract the content between brackets
        String content = json.substring(openBracket + 1, closeIndex);
        
        // Parse individual rows
        java.util.regex.Pattern rowPattern = java.util.regex.Pattern.compile("\\[([^\\]]+)\\]");
        java.util.regex.Matcher rowMatcher = rowPattern.matcher(content);
        
        List<double[]> rows = new ArrayList<>();
        while (rowMatcher.find()) {
            String rowContent = rowMatcher.group(1).trim();
            String[] parts = rowContent.split(",");
            double[] row = new double[parts.length];
            for (int i = 0; i < parts.length; i++) {
                row[i] = Double.parseDouble(parts[i].trim());
            }
            rows.add(row);
        }
        
        return rows.toArray(new double[0][]);
    }

    private static String extractBlock(String json, String key) {
        String pattern = "\"" + key + "\":\\s*\\{([^}]+)\\}";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : "";
    }

    /**
     * CLI entry point for model serialization operations.
     * 
     * Usage:
     *   Save: ModelSerializer save --model-id <id> --dataset <path> --dataset-label <label>
     *                              --learning-rate <rate> --max-epochs <epochs> 
     *                              --normalization <strategy> --expansion <type>
     *   Load: ModelSerializer load --model-path <path> --features <f1,f2,...>
     */
    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            printUsage();
            return;
        }

        String command = args[0].toLowerCase();
        
        switch (command) {
            case "save" -> handleSave(args);
            case "load" -> handleLoad(args);
            default -> {
                System.err.println("Unknown command: " + command);
                printUsage();
                System.exit(1);
            }
        }
    }

    private static void handleSave(String[] args) throws IOException {
        // Parse arguments
        String modelName = getArg(args, "--model-id");
        String datasetPath = getArg(args, "--dataset");
        String datasetLabel = getArg(args, "--dataset-label");
        String learningRateStr = getArg(args, "--learning-rate");
        String maxEpochsStr = getArg(args, "--max-epochs");
        String normalizationStr = getArg(args, "--normalization");
        String expansionStr = getArg(args, "--expansion");

        // Validate required arguments
        if (modelName == null || datasetPath == null || datasetLabel == null) {
            System.err.println("Error: Missing required arguments for save command");
            printUsage();
            System.exit(1);
        }

        // Parse numeric args with defaults
        double learningRate = learningRateStr != null ? Double.parseDouble(learningRateStr) : 0.01;
        int maxEpochs = maxEpochsStr != null ? Integer.parseInt(maxEpochsStr) : 1000;

        // Parse enums with defaults
        DataNormalization.Strategy normStrategy = normalizationStr != null 
                ? DataNormalization.Strategy.valueOf(normalizationStr) 
                : DataNormalization.Strategy.NONE;
        FeatureEngineering.Expansion expansion = expansionStr != null 
                ? FeatureEngineering.Expansion.valueOf(expansionStr) 
                : FeatureEngineering.Expansion.NONE;

        // Load dataset
        System.out.println("Loading dataset: " + datasetPath);
        Dataset dataset = Dataset.load(Paths.get(datasetPath));

        if (dataset.samples().isEmpty()) {
            System.err.println("Error: Failed to load dataset from " + datasetPath);
            System.exit(1);
        }

        System.out.println("Dataset loaded: " + dataset.size() + " samples, " + 
                         dataset.dimensions() + " dimensions");

        // Apply normalization
        System.out.println("Normalizing data with strategy: " + normStrategy);
        DataNormalization.Result normResult = DataNormalization.apply(dataset, normStrategy);

        // Train perceptron with feature expansion
        System.out.println("Training model with expansion: " + expansion);
        TrainingConfig config = new TrainingConfig(learningRate, maxEpochs, false, 0.0, 0.0);
        Perceptron perceptron = new Perceptron(normResult.dataset(), config, expansion);

        // Save model
        System.out.println("Saving model...");
        SaveResult result = saveModel(
                perceptron,
                datasetLabel,
                dataset.size(),
                dataset.dimensions(),
                normResult,
                modelName
        );

        System.out.println("\n✅ Model saved successfully!");
        System.out.println("   Model ID: " + result.modelId());
        System.out.println("   Path: " + result.path());
        System.out.println("   Samples: " + dataset.size());
        System.out.println("   Dimensions: " + dataset.dimensions());
        System.out.println("   Accuracy: " + String.format("%.2f%%", perceptron.accuracy() * 100));
        System.out.println("   Macro F1: " + String.format("%.4f", perceptron.macroF1()));
    }

    private static void handleLoad(String[] args) throws IOException {
        // Parse arguments
        String modelPath = getArg(args, "--model-path");
        String featuresStr = getArg(args, "--features");

        if (modelPath == null) {
            System.err.println("Error: Missing required argument --model-path");
            printUsage();
            System.exit(1);
        }

        // Load model (loadModel takes String modelId, not Path)
        System.out.println("Loading model from: " + modelPath);
        
        // If full path given, extract just the filename without extension
        Path path = Paths.get(modelPath);
        String modelId;
        if (path.getParent() != null) {
            // Full path given - extract filename
            String filename = path.getFileName().toString();
            modelId = filename.endsWith(".json") ? filename.substring(0, filename.length() - 5) : filename;
        } else {
            // Just filename given
            modelId = modelPath.endsWith(".json") ? modelPath.substring(0, modelPath.length() - 5) : modelPath;
        }

        SerializedModel model = loadModel(modelId);

        System.out.println("\n📊 Model Information:");
        System.out.println("   Model ID: " + model.modelId());
        System.out.println("   Timestamp: " + model.timestamp());
        System.out.println("   Dataset: " + model.datasetLabel());
        System.out.println("   Samples: " + model.samples());
        System.out.println("   Dimensions: " + model.dimensions());
        System.out.println("   Labels: " + model.labels());
        System.out.println("   Accuracy: " + String.format("%.2f%%", model.accuracy() * 100));
        System.out.println("   Macro F1: " + String.format("%.4f", model.macroF1()));
        System.out.println("   Normalization: " + model.normalization());
        System.out.println("   Expansion: " + model.expansion());
        System.out.println("   DEBUG: Norm means length: " + model.normalizationMeans().length);
        System.out.println("   DEBUG: Weights dimensions: " + model.weights().length + " x " + 
                         (model.weights().length > 0 ? model.weights()[0].length : 0));

        // Make prediction if features provided
        if (featuresStr != null) {
            String[] parts = featuresStr.split(",");
            double[] features = new double[parts.length];
            for (int i = 0; i < parts.length; i++) {
                features[i] = Double.parseDouble(parts[i].trim());
            }

            System.out.println("\n🔮 Making prediction...");
            System.out.println("   Input features: " + java.util.Arrays.toString(features));
            
            String prediction = predict(model, features);
            System.out.println("   ✅ Predicted class: " + prediction);
        }
    }

    private static String getArg(String[] args, String flag) {
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equalsIgnoreCase(flag)) {
                return args[i + 1];
            }
        }
        return null;
    }

    private static void printUsage() {
        System.out.println("Usage: ModelSerializer <command> [options]");
        System.out.println();
        System.out.println("Commands:");
        System.out.println("  save    Train and save a new model");
        System.out.println("  load    Load an existing model and optionally predict");
        System.out.println();
        System.out.println("Save options:");
        System.out.println("  --model-id <id>              Unique model identifier");
        System.out.println("  --dataset <path>             Path to dataset file");
        System.out.println("  --dataset-label <label>      Human-readable dataset name");
        System.out.println("  --learning-rate <rate>       Learning rate (e.g., 0.01)");
        System.out.println("  --max-epochs <epochs>        Maximum training epochs");
        System.out.println("  --normalization <strategy>   NONE, MIN_MAX, or Z_SCORE");
        System.out.println("  --expansion <type>           NONE, POLYNOMIAL, or RBF");
        System.out.println();
        System.out.println("Load options:");
        System.out.println("  --model-path <path>          Path to saved model JSON file");
        System.out.println("  --features <f1,f2,...>       (Optional) Features for prediction");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  Save:");
        System.out.println("    ModelSerializer save --model-id my-model --dataset lineClass0.txt \\");
        System.out.println("      --dataset-label \"Production Model\" --learning-rate 0.01 \\");
        System.out.println("      --max-epochs 100 --normalization Z_SCORE --expansion NONE");
        System.out.println();
        System.out.println("  Load:");
        System.out.println("    ModelSerializer load --model-path artifacts/models/my-model.json");
        System.out.println();
        System.out.println("  Load and predict:");
        System.out.println("    ModelSerializer load --model-path artifacts/models/my-model.json \\");
        System.out.println("      --features 1.5,2.3");
    }
}
