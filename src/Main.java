import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        printWelcome();
        if (!configureAnsiColours()) {
            System.out.println("Exiting...");
            Util.closeTerminal();
            return;
        }

        printQuickStart();

        while (true) {
            List<Path> datasetOptions = discoverDatasets();
            printDatasetOptions(datasetOptions);
            System.out.println(" G) Generate synthetic dataset");
            System.out.println(" R) Refresh dataset list");

            System.out.println();
            String input = Util.readLine("Enter dataset number/path, G to generate, or 0 to exit: ");
            if (input.equals("0")) {
                break;
            }
            if (input.equalsIgnoreCase("R")) {
                continue;
            }

            Dataset dataset;
            String datasetLabel;
            String datasetSource;
            boolean synthetic;

            if (input.equalsIgnoreCase("G")) {
                DatasetGenerator.GeneratedDataset generated = generateSyntheticDataset();
                if (generated == null) {
                    continue;
                }
                dataset = generated.dataset();
                datasetLabel = "Synthetic:" + generated.preset().name();
                datasetSource = String.format(Locale.ROOT,
                        "%s (seed=%d, noise=%s)",
                        generated.preset().name(),
                        generated.seed(),
                        generated.noiseLevel().name());
                synthetic = true;
                System.out.println(Util.colourize(
                        "synthetic dataset -> " + generated.preset().name()
                                + " | samples=" + generated.samples()
                                + " | noise=" + generated.noiseLevel().label(),
                        "yellow"));
            } else {
                Path datasetPath = resolveDatasetSelection(input, datasetOptions);
                dataset = Dataset.load(datasetPath);
                datasetLabel = datasetPath.getFileName().toString();
                datasetSource = datasetPath.toAbsolutePath().toString();
                synthetic = false;
            }

            if (!dataset.isLoaded()) {
                System.out.println(Util.colourize("dataset load failed -> check path and ensure rows look like label,feature1,feature2", "red"));
                continue;
            }

            Map<String, Long> labelCounts = labelHistogram(dataset);
            if (labelCounts.size() < 2) {
                System.out.println(Util.colourize("dataset invalid -> requires at least two distinct labels", "red"));
                continue;
            }

            handleDatasetWorkflow(dataset, datasetLabel, datasetSource, synthetic, labelCounts);
        }

        System.out.println("Successfully exited!");
        Util.closeTerminal();
    }

    private static boolean configureAnsiColours() {
        Util.section("visual mode");
        System.out.println(" 1) neon (ansi colours on)");
        System.out.println(" 2) minimal (ansi colours off)");
        System.out.println(" 0) Exit");
        while (true) {
            String choice = Util.readLine("Select an option [1]: ");
            if (choice.isBlank()) {
                choice = "1";
            }
            switch (choice) {
                case "0":
                    return false;
                case "1":
                    Util.setAnsiEnabled(true);
                    return true;
                case "2":
                    Util.setAnsiEnabled(false);
                    return true;
                default:
                    System.out.println("Invalid selection. Please try again.");
            }
        }
    }

    private static Path resolveDatasetPath(String input) {
        Path path = Paths.get(input);
        if (Files.exists(path)) {
            return path;
        }
        Path fallback = Paths.get("data", input);
        if (Files.exists(fallback)) {
            return fallback;
        }
        return path; // let the loader attempt and fail gracefully
    }

    private static Path resolveDatasetSelection(String input, List<Path> options) {
        if (input.matches("\\d+")) {
            try {
                int index = Integer.parseInt(input);
                if (index >= 1 && index <= options.size()) {
                    return options.get(index - 1);
                }
            } catch (NumberFormatException ignored) {
                // fall back to default resolution
            }
        }
        return resolveDatasetPath(input);
    }

    private static List<Path> discoverDatasets() {
        Path dataDir = Paths.get("data");
        if (!Files.isDirectory(dataDir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dataDir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".txt"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                    .collect(Collectors.toList());
        } catch (IOException e) {
            return List.of();
        }
    }

    private static void printDatasetOptions(List<Path> datasets) {
        if (datasets.isEmpty()) {
            Util.section("datasets");
            System.out.println("no datasets detected in data/. paste a path or generate one.");
            return;
        }

        Util.section("datasets");
        int index = 1;
        for (Path path : datasets) {
            long rows = countRows(path);
            String summary = rows >= 0 ? rows + " rows" : "unknown size";
            System.out.printf(Locale.ROOT, " %d) %-24s %s%n", index++, path.getFileName(), summary);
        }
        System.out.println(Util.colourize("drop .txt files into data/ for instant discovery", "yellow"));
    }

    private static long countRows(Path path) {
        try (Stream<String> lines = Files.lines(path)) {
            return lines
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .count();
        } catch (IOException e) {
            return -1;
        }
    }

    private static void handleDatasetWorkflow(Dataset dataset,
                                              String datasetLabel,
                                              String datasetSource,
                                              boolean synthetic,
                                              Map<String, Long> labelCounts) {
        printDatasetSummary(datasetLabel, dataset, labelCounts);
        DatasetValidator.ValidationReport validation = DatasetValidator.analyse(dataset);
        printValidationReport(validation);

        boolean continueSession = true;
        while (continueSession) {
            DataNormalization.Result normalization = promptNormalization(dataset);
            Dataset workingDataset = normalization.dataset();
            if (normalization.strategy() != DataNormalization.Strategy.NONE) {
                System.out.println(Util.colourize("normalisation -> " + normalization.strategy().name(), "yellow"));
                printNormalizationSummary(normalization);
            }

            FeatureEngineering.Expansion expansion = promptFeatureExpansion();
            TrainingConfig trainingConfig = promptTrainingConfig(workingDataset);

            Util.section("run in progress");
            System.out.println(Util.colourize("dataset -> " + datasetLabel, "green"));
            System.out.println(Util.colourize("normalisation -> " + normalization.strategy().name(), "green"));
            System.out.println(Util.colourize("expansion -> " + expansion.name(), "green"));

            LinearRegression regression = new LinearRegression(workingDataset);
            regression.printReport();
            System.out.println();
            Perceptron perceptron = new Perceptron(workingDataset, trainingConfig, expansion);
            perceptron.printReport();

            RunLogger.RunData data = new RunLogger.RunData(
                    datasetLabel,
                    synthetic,
                    dataset.size(),
                    dataset.dimensions(),
                    datasetSource,
                    validation,
                    normalization,
                    expansion,
                    trainingConfig,
                    regression,
                    perceptron);
            RunLogger.LogResult logResult = RunLogger.logRun(data);
            if (logResult.path() != null) {
                System.out.println(Util.colourize("Run summary saved to " + logResult.path(), "cyan"));
            }

            continueSession = postRunMenu(workingDataset, regression, perceptron, expansion, datasetLabel, normalization.strategy(), logResult);
        }

        System.out.println();
            System.out.println(Util.colourize("back to datasets ^", "cyan"));
    }

    private static boolean postRunMenu(Dataset dataset,
                                       LinearRegression regression,
                                       Perceptron perceptron,
                                       FeatureEngineering.Expansion expansion,
                                       String datasetLabel,
                                       DataNormalization.Strategy normalization,
                                       RunLogger.LogResult logResult) {
        boolean awaitingChoice = true;
        while (awaitingChoice) {
            Util.section("next");
            System.out.println(" 1) export svg plot");
            System.out.println(" 2) open run log path");
            System.out.println(" 3) save model (persistence)");
            System.out.println(" 4) load & predict with saved model");
            System.out.println(" 5) batch predict from CSV");
            System.out.println(" 6) rerun with tweaks");
            System.out.println(" 0) exit to datasets");
            String choice = Util.readLine("choose [6]: ").trim();
            if (choice.isEmpty()) {
                choice = "6";
            }
            switch (choice) {
                case "1":
                    if (dataset.dimensions() < 2) {
                        System.out.println(Util.colourize("Plot export requires at least two feature dimensions.", "red"));
                        break;
                    }
                    try {
                        Path plot = PlotExporter.export(dataset, regression, perceptron, expansion, datasetLabel, normalization, logResult.runId());
                        RunLogger.appendPlotPath(logResult.path(), plot);
                        System.out.println(Util.colourize("SVG plot saved to " + plot, "green"));
                    } catch (IllegalArgumentException ex) {
                        System.out.println(Util.colourize(ex.getMessage(), "red"));
                    } catch (IOException ex) {
                        System.out.println(Util.colourize("Failed to export plot: " + ex.getMessage(), "red"));
                    }
                    break;
                case "2":
                    if (logResult.path() == null) {
                        System.out.println(Util.colourize("log file unavailable", "red"));
                    } else {
                        System.out.println(Util.colourize("log -> " + logResult.path().toAbsolutePath(), "yellow"));
                    }
                    break;
                case "3":
                    handleModelSave(perceptron, dataset, datasetLabel, normalization, expansion);
                    break;
                case "4":
                    handleModelLoad();
                    break;
                case "5":
                    handleBatchPredict();
                    break;
                case "6":
                    return true;
                case "0":
                    return false;
                default:
                    System.out.println("Unknown option. Please choose 0-6.");
            }
        }
        return false;
    }

    private static void printWelcome() {
    Util.section("polylearn algorithm atlas");
        System.out.println(Util.colourize("curate a dataset | test a separator | export the story", "yellow"));
        System.out.println();
    }

    private static void printQuickStart() {
        Util.section("quick start");
        System.out.println(" • pick an existing dataset or generate a preset");
        System.out.println(" • optionally normalise and expand features");
        System.out.println(" • run regression + perceptron, then export plots/logs");
    System.out.println(Util.colourize("format -> label,feature1,feature2,... (comments with #)", "yellow"));
        System.out.println();
    }

    private static void printDatasetSummary(String label, Dataset dataset, Map<String, Long> labelCounts) {
    System.out.println();
    Util.section("dataset snapshot");
    System.out.println(" • source: " + label);
    System.out.printf(Locale.ROOT, " • %d samples  |  %d dimensions%n", dataset.size(), dataset.dimensions());

        if (!labelCounts.isEmpty()) {
            String labels = labelCounts.entrySet().stream()
                    .map(entry -> entry.getKey() + ": " + entry.getValue())
                    .collect(Collectors.joining(", "));
            System.out.println(" • labels: " + labels);
        } else {
            System.out.println(" • labels: (none detected – provide labelled data)");
        }

    System.out.printf(Locale.ROOT, " • longest axis: %.4f%n", dataset.longestAxis());
    System.out.printf(Locale.ROOT, " • span area: %.4f%n", dataset.area());
        double distance = dataset.closestInterClassDistance();
        if (distance > 0) {
            System.out.printf(Locale.ROOT, " • nearest class gap: %.4f%n", distance);
        } else {
            System.out.println(" • nearest class gap: n/a");
        }
    }

    private static void printValidationReport(DatasetValidator.ValidationReport report) {
        System.out.println();
        Util.section("quality checks");
        System.out.printf(Locale.ROOT, " • duplicate samples: %d%n", report.duplicateCount());
        if (!report.zeroVarianceAxes().isEmpty()) {
            String axes = report.zeroVarianceAxes().stream()
                    .map(axis -> "Axis " + (axis + 1))
                    .collect(Collectors.joining(", "));
            System.out.println(" • flat axes: " + axes);
        } else {
            System.out.println(" • flat axes: none");
        }

    for (int axis = 0; axis < report.dimensions(); axis++) {
        System.out.printf(Locale.ROOT,
                    "   axis %d -> min %.4f | max %.4f | mean %.4f | std %.4f | outliers %d%n",
            axis + 1,
            report.mins()[axis],
            report.maxs()[axis],
            report.means()[axis],
            report.stdDevs()[axis],
            report.outliersPerAxis()[axis]);
    }

        if (!report.warnings().isEmpty()) {
            System.out.println(Util.colourize("warnings:", "red"));
            for (String warning : report.warnings()) {
                System.out.println(" • " + warning);
            }
        }
    }

    private static void printNormalizationSummary(DataNormalization.Result result) {
        Dataset dataset = result.dataset();
        System.out.println();
        Util.section("normalised axes");
        for (int axis = 0; axis < dataset.dimensions(); axis++) {
            double[] transformed = dataset.axis(axis);
            double mean = Util.mean(transformed);
            double std = Util.stdDev(transformed);
            double min = Util.min(transformed);
            double max = Util.max(transformed);
            System.out.printf(Locale.ROOT,
                    "   Axis %d after normalization -> min: %.4f, max: %.4f, mean: %.4f, std: %.4f%n",
                    axis + 1, min, max, mean, std);
        }
    }

    private static DatasetGenerator.GeneratedDataset generateSyntheticDataset() {
        System.out.println();
        Util.section("synthetic presets");
        DatasetGenerator.Preset[] presets = DatasetGenerator.Preset.values();
        for (int i = 0; i < presets.length; i++) {
            System.out.printf(" %d) %s %s%n", i + 1, presets[i].name(), Util.badge(presets[i].description()));
        }
        int presetIndex = promptInt("choose preset", 1, 1, presets.length);
        DatasetGenerator.Preset preset = presets[presetIndex - 1];

        int samples = promptInt("total samples", 300, 50, 100_000);

        DatasetGenerator.NoiseLevel[] noiseLevels = DatasetGenerator.NoiseLevel.values();
        System.out.println();
        Util.section("noise level");
        for (int i = 0; i < noiseLevels.length; i++) {
            System.out.printf(" %d) %s %s%n",
                    i + 1,
                    noiseLevels[i].label(),
                    Util.badge(String.format(Locale.ROOT, "spread ×%.2f", noiseLevels[i].spreadMultiplier())));
        }
        int noiseIndex = promptInt("choose noise", DatasetGenerator.NoiseLevel.MEDIUM.ordinal() + 1, 1, noiseLevels.length);
        DatasetGenerator.NoiseLevel noiseLevel = noiseLevels[noiseIndex - 1];

        long defaultSeed = System.currentTimeMillis();
        long seed = promptLong("random seed", defaultSeed);

        DatasetGenerator.GeneratedDataset generated = DatasetGenerator.generate(preset, samples, seed, noiseLevel);

        boolean persist = promptBoolean("save dataset to data/?", true);
        if (persist) {
            String defaultName = String.format(Locale.ROOT,
                    "%s_%s_%d.txt",
                    preset.name().toLowerCase(Locale.ROOT),
                    noiseLevel.name().toLowerCase(Locale.ROOT),
                    generated.samples());
            String fileName = Util.readLine("filename [" + defaultName + "]: ");
            if (fileName.isBlank()) {
                fileName = defaultName;
            }
            try {
                Path saved = DatasetGenerator.persist(generated, Paths.get("data"), fileName);
                System.out.println(Util.colourize("Saved synthetic dataset to " + saved, "green"));
            } catch (IOException e) {
                System.out.println(Util.colourize("Failed to save dataset: " + e.getMessage(), "red"));
            }
        }

        return generated;
    }

    private static Map<String, Long> labelHistogram(Dataset dataset) {
        return dataset.samples().stream()
                .collect(Collectors.groupingBy(sample -> sample.label().toUpperCase(Locale.ROOT), LinkedHashMap::new, Collectors.counting()));
    }

    private static DataNormalization.Result promptNormalization(Dataset dataset) {
        if (dataset.dimensions() == 0) {
            return new DataNormalization.Result(dataset, DataNormalization.Strategy.NONE, new double[0], new double[0], new double[0], new double[0]);
        }
        System.out.println();
        Util.section("normalisation");
        DataNormalization.Strategy[] strategies = DataNormalization.Strategy.values();
        for (int i = 0; i < strategies.length; i++) {
            System.out.printf(" %d) %s %s%n", i + 1, strategies[i].name(), Util.badge(strategies[i].description()));
        }
        int selection = promptInt("select", 1, 1, strategies.length);
        DataNormalization.Strategy chosen = strategies[selection - 1];
        return DataNormalization.apply(dataset, chosen);
    }

    private static FeatureEngineering.Expansion promptFeatureExpansion() {
        System.out.println();
        Util.section("feature expansion");
        FeatureEngineering.Expansion[] options = FeatureEngineering.Expansion.values();
        for (int i = 0; i < options.length; i++) {
            System.out.printf(" %d) %s %s%n", i + 1, options[i].name(), Util.badge(options[i].description()));
        }
        while (true) {
            String input = Util.readLine("choose expansion [1]: ").trim();
            if (input.isEmpty()) {
                return options[0];
            }
            if (input.matches("\\d+")) {
                int index = Integer.parseInt(input);
                if (index >= 1 && index <= options.length) {
                    return options[index - 1];
                }
            }
            System.out.println("pick one of the listed numbers.");
        }
    }

    private static TrainingConfig promptTrainingConfig(Dataset dataset) {
        TrainingConfig defaults = Perceptron.defaultTrainingConfig(dataset);
        System.out.println();
        Util.section("training config");
        boolean customise = promptBoolean("fine-tune perceptron settings?", false);
        if (!customise) {
            return defaults;
        }
        System.out.println(Util.colourize("press Enter to keep the suggested value", "yellow"));
        double learningRate = promptDouble("learning rate", defaults.learningRate(), 1e-6, Double.POSITIVE_INFINITY);
        int maxEpochs = promptInt("max epochs", defaults.maxEpochs(), 1);
        boolean adaptive = promptBoolean("use adaptive learning rate?", defaults.adaptiveLearningRate());
        double decay = adaptive ? promptDouble("decay factor", defaults.decay() > 0 ? defaults.decay() : 0.05, 0.0, Double.POSITIVE_INFINITY) : defaults.decay();
        double momentum = promptDouble("momentum", defaults.momentum(), 0.0, 1.0);
        return new TrainingConfig(learningRate, maxEpochs, adaptive, decay, momentum);
    }

    private static double promptDouble(String label, double defaultValue, double minInclusive, double maxExclusive) {
        while (true) {
            String input = Util.readLine(String.format("%s [%.6f]: ", label, defaultValue)).trim();
            if (input.isEmpty()) {
                return defaultValue;
            }
            try {
                double value = Double.parseDouble(input);
                if (value < minInclusive || value >= maxExclusive) {
                    System.out.printf(Locale.ROOT, "expecting [%.6f, %.6f).%n", minInclusive, maxExclusive);
                    continue;
                }
                return value;
            } catch (NumberFormatException ex) {
                    System.out.println("not a number -> try again.");
            }
        }
    }

    private static int promptInt(String label, int defaultValue, int minInclusive, int maxInclusive) {
        while (true) {
            String input = Util.readLine(String.format("%s [%d]: ", label, defaultValue)).trim();
            if (input.isEmpty()) {
                return defaultValue;
            }
            try {
                int value = Integer.parseInt(input);
                if (value < minInclusive || value > maxInclusive) {
                    System.out.printf("expecting integer in [%d, %d].%n", minInclusive, maxInclusive);
                    continue;
                }
                return value;
            } catch (NumberFormatException ex) {
                System.out.println("not an integer -> try again.");
            }
        }
    }

    private static int promptInt(String label, int defaultValue, int minInclusive) {
        while (true) {
            String input = Util.readLine(String.format("%s [%d]: ", label, defaultValue)).trim();
            if (input.isEmpty()) {
                return defaultValue;
            }
            try {
                int value = Integer.parseInt(input);
                if (value < minInclusive) {
                    System.out.printf("expecting integer >= %d.%n", minInclusive);
                    continue;
                }
                return value;
            } catch (NumberFormatException ex) {
                System.out.println("not an integer -> try again.");
            }
        }
    }

    private static boolean promptBoolean(String label, boolean defaultValue) {
        String hint = defaultValue ? "Y/n" : "y/N";
        while (true) {
            String input = Util.readLine(String.format("%s [%s]: ", label, hint)).trim().toLowerCase(Locale.ROOT);
            if (input.isEmpty()) {
                return defaultValue;
            }
            if (input.equals("y") || input.equals("yes")) {
                return true;
            }
            if (input.equals("n") || input.equals("no")) {
                return false;
            }
            System.out.println("answer y or n.");
        }
    }

    private static long promptLong(String label, long defaultValue) {
        while (true) {
            String input = Util.readLine(String.format("%s [%d]: ", label, defaultValue)).trim();
            if (input.isEmpty()) {
                return defaultValue;
            }
            try {
                return Long.parseLong(input);
            } catch (NumberFormatException ex) {
                    System.out.println("not a valid long -> try again.");
            }
        }
    }

    /**
     * Handle model saving workflow
     */
    private static void handleModelSave(Perceptron perceptron, Dataset originalDataset, 
                                       String datasetLabel, DataNormalization.Strategy normStrategy,
                                       FeatureEngineering.Expansion expansion) {
        System.out.println();
        Util.section("save model");
        
        String defaultId = "model-" + System.currentTimeMillis();
        String modelId = Util.readLine("Model ID [" + defaultId + "]: ").trim();
        if (modelId.isEmpty()) {
            modelId = defaultId;
        }

        try {
            // Apply normalization to get the normalized dataset for saving
            DataNormalization.Result normResult = DataNormalization.apply(originalDataset, normStrategy);
            
            ModelSerializer.SaveResult result = ModelSerializer.saveModel(
                    perceptron,
                    datasetLabel,
                    originalDataset.size(),
                    originalDataset.dimensions(),
                    normResult,
                    modelId
            );

            System.out.println();
            System.out.println(Util.colourize("✅ Model saved successfully!", "green"));
            System.out.println(Util.colourize("   Model ID: " + result.modelId(), "cyan"));
            System.out.println(Util.colourize("   Path: " + result.path(), "cyan"));
            System.out.println(Util.colourize("   Accuracy: " + String.format("%.2f%%", perceptron.accuracy() * 100), "cyan"));
            System.out.println(Util.colourize("   Macro F1: " + String.format("%.4f", perceptron.macroF1()), "cyan"));
        } catch (IOException e) {
            System.out.println(Util.colourize("❌ Failed to save model: " + e.getMessage(), "red"));
        }
    }

    /**
     * Handle model loading and prediction workflow
     */
    private static void handleModelLoad() {
        System.out.println();
        Util.section("load model");

        try {
            // List available models
            List<Path> models = ModelSerializer.listModels();
            if (models.isEmpty()) {
                System.out.println(Util.colourize("No saved models found in artifacts/models/", "yellow"));
                return;
            }

            System.out.println("Available models:");
            for (int i = 0; i < models.size(); i++) {
                String filename = models.get(i).getFileName().toString();
                String modelId = filename.substring(0, filename.length() - 5); // Remove .json
                System.out.printf(" %d) %s%n", i + 1, modelId);
            }

            String input = Util.readLine("Select model number or enter model ID: ").trim();
            String modelId;

            try {
                int index = Integer.parseInt(input) - 1;
                if (index >= 0 && index < models.size()) {
                    String filename = models.get(index).getFileName().toString();
                    modelId = filename.substring(0, filename.length() - 5);
                } else {
                    modelId = input;
                }
            } catch (NumberFormatException e) {
                modelId = input;
            }

            // Load the model
            ModelSerializer.SerializedModel model = ModelSerializer.loadModel(modelId);

            System.out.println();
            System.out.println(Util.colourize("📊 Model Information:", "cyan"));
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

            // Ask if user wants to make predictions
            System.out.println();
            boolean wantPredict = promptBoolean("Make a prediction?", true);
            if (wantPredict) {
                while (true) {
                    System.out.println();
                    String featuresStr = Util.readLine(
                            "Enter " + model.dimensions() + " feature values (comma-separated) or 'back': ").trim();
                    
                    if (featuresStr.equalsIgnoreCase("back")) {
                        break;
                    }

                    try {
                        String[] parts = featuresStr.split(",");
                        if (parts.length != model.dimensions()) {
                            System.out.println(Util.colourize(
                                    "❌ Expected " + model.dimensions() + " features, got " + parts.length, "red"));
                            continue;
                        }

                        double[] features = new double[parts.length];
                        for (int i = 0; i < parts.length; i++) {
                            features[i] = Double.parseDouble(parts[i].trim());
                        }

                        String prediction = ModelSerializer.predict(model, features);
                        System.out.println(Util.colourize("🔮 Predicted class: " + prediction, "green"));

                    } catch (NumberFormatException e) {
                        System.out.println(Util.colourize("❌ Invalid number format: " + e.getMessage(), "red"));
                    } catch (Exception e) {
                        System.out.println(Util.colourize("❌ Prediction failed: " + e.getMessage(), "red"));
                    }
                }
            }

        } catch (IOException e) {
            System.out.println(Util.colourize("❌ Failed to load model: " + e.getMessage(), "red"));
        }
    }

    /**
     * Handle batch prediction workflow
     */
    private static void handleBatchPredict() {
        System.out.println();
        Util.section("batch prediction");

        try {
            // List available models
            List<Path> models = ModelSerializer.listModels();
            if (models.isEmpty()) {
                System.out.println(Util.colourize("No saved models found in artifacts/models/", "yellow"));
                return;
            }

            System.out.println("Available models:");
            for (int i = 0; i < models.size(); i++) {
                String filename = models.get(i).getFileName().toString();
                String modelId = filename.substring(0, filename.length() - 5);
                System.out.printf(" %d) %s%n", i + 1, modelId);
            }

            String input = Util.readLine("Select model number or enter model ID: ").trim();
            String modelId;

            try {
                int index = Integer.parseInt(input) - 1;
                if (index >= 0 && index < models.size()) {
                    String filename = models.get(index).getFileName().toString();
                    modelId = filename.substring(0, filename.length() - 5);
                } else {
                    modelId = input;
                }
            } catch (NumberFormatException e) {
                modelId = input;
            }

            // Get input CSV path
            String inputPath = Util.readLine("Input CSV file path: ").trim();
            if (inputPath.isEmpty()) {
                System.out.println(Util.colourize("❌ Input path required", "red"));
                return;
            }

            // Get output CSV path
            String defaultOutput = inputPath.replace(".csv", "_predictions.csv");
            String outputPath = Util.readLine("Output CSV file path [" + defaultOutput + "]: ").trim();
            if (outputPath.isEmpty()) {
                outputPath = defaultOutput;
            }

            // Load model
            ModelSerializer.SerializedModel model = ModelSerializer.loadModel(modelId);
            System.out.println();
            System.out.println(Util.colourize("📊 Using model: " + model.modelId(), "cyan"));
            System.out.println("   Dimensions: " + model.dimensions());
            System.out.println("   Labels: " + model.labels());

            // Run batch prediction
            System.out.println();
            System.out.println(Util.colourize("🔄 Processing batch predictions...", "yellow"));
            
            BatchPredictor.Result result = BatchPredictor.predict(model, 
                    Paths.get(inputPath), 
                    Paths.get(outputPath));

            System.out.println();
            System.out.println(Util.colourize("✅ Batch prediction complete!", "green"));
            System.out.println(Util.colourize("   Processed: " + result.totalRows() + " rows", "cyan"));
            System.out.println(Util.colourize("   Successful: " + result.successfulPredictions(), "cyan"));
            System.out.println(Util.colourize("   Errors: " + result.errorCount(), "cyan"));
            System.out.println(Util.colourize("   Output: " + result.outputPath(), "cyan"));

            if (result.errorCount() > 0) {
                System.out.println();
                System.out.println(Util.colourize("⚠️  Errors encountered:", "yellow"));
                result.errors().forEach(error -> 
                        System.out.println("   Row " + error.row() + ": " + error.message()));
            }

        } catch (IOException e) {
            System.out.println(Util.colourize("❌ Batch prediction failed: " + e.getMessage(), "red"));
        } catch (Exception e) {
            System.out.println(Util.colourize("❌ Error: " + e.getMessage(), "red"));
        }
    }
}
