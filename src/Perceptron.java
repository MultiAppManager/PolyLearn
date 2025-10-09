import java.security.SecureRandom;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Multi-class perceptron with configurable training hyper-parameters, feature
 * expansion, and rich evaluation metrics.
 */
public final class Perceptron {
    private static final SecureRandom RNG = new SecureRandom();

    private final Dataset dataset;
    private final TrainingConfig config;
    private final FeatureEngineering.Expansion expansion;
    private final FeatureTransformer transformer;
    private final Map<String, Integer> labelIndex;
    private final List<String> labels;
    private final double[][] featureMatrix; // transformed + bias
    private final int featureLength;

    private double[][] weights;
    private double[][] bestWeights;
    private double[][] velocity;
    private String[] predictions;
    private int epochsUsed;
    private int bestCorrect;
    private int finalCorrect;
    private double precisionPercent;
    private int[][] confusionMatrix;
    private double[] precisionByLabel;
    private double[] recallByLabel;
    private double[] f1ByLabel;
    private double macroF1;
    private double accuracy;

    public Perceptron(Dataset dataset) {
        this(dataset, defaultTrainingConfig(dataset), FeatureEngineering.Expansion.NONE);
    }

    public Perceptron(Dataset dataset, double learningRate) {
        this(dataset, new TrainingConfig(Math.max(learningRate, 1e-4), computeEpochs(dataset, learningRate), false, 0.0, 0.0), FeatureEngineering.Expansion.NONE);
    }

    public Perceptron(Dataset dataset, TrainingConfig config, FeatureEngineering.Expansion expansion) {
        if (dataset == null || !dataset.isLoaded()) {
            throw new IllegalArgumentException("Dataset must be loaded");
        }
        if (dataset.dimensions() == 0) {
            throw new IllegalArgumentException("Dataset must contain features");
        }
        this.dataset = dataset;
        this.config = validateConfig(config, dataset);
        this.expansion = expansion == null ? FeatureEngineering.Expansion.NONE : expansion;
        this.transformer = this.expansion.transformer();
        this.labels = dataset.samples().stream()
                .map(sample -> sample.label().toUpperCase(Locale.ROOT))
                .distinct()
                .collect(Collectors.toList());
        this.labelIndex = new LinkedHashMap<>();
        for (int i = 0; i < labels.size(); i++) {
            labelIndex.put(labels.get(i), i);
        }
        this.featureMatrix = buildFeatureMatrix();
        this.featureLength = featureMatrix.length == 0 ? dataset.dimensions() + 1 : featureMatrix[0].length;
        initialiseWeights();
        train();
        evaluate();
    }

    public static TrainingConfig defaultTrainingConfig(Dataset dataset) {
        double learningRate = computeDefaultLearningRate(dataset);
        int epochs = computeEpochs(dataset, learningRate);
        return TrainingConfig.defaults(learningRate, epochs);
    }

    private double[][] buildFeatureMatrix() {
        double[][] matrix = new double[dataset.size()][];
        int expectedLength = -1;
        for (int i = 0; i < dataset.size(); i++) {
            double[] transformed = transformer.transform(dataset.samples().get(i).features());
            if (expectedLength < 0) {
                expectedLength = transformed.length;
            } else if (transformed.length != expectedLength) {
                throw new IllegalStateException("Inconsistent transformed feature length at sample " + i);
            }
            double[] augmented = Arrays.copyOf(transformed, transformed.length + 1);
            augmented[transformed.length] = 1.0; // bias term
            matrix[i] = augmented;
        }
        return matrix;
    }

    private static TrainingConfig validateConfig(TrainingConfig config, Dataset dataset) {
        Objects.requireNonNull(dataset, "dataset");
        TrainingConfig effective = config == null ? defaultTrainingConfig(dataset) : config;
        if (effective.learningRate() <= 0) {
            throw new IllegalArgumentException("Learning rate must be positive");
        }
        if (effective.maxEpochs() <= 0) {
            throw new IllegalArgumentException("Max epochs must be positive");
        }
        if (effective.adaptiveLearningRate() && effective.decay() < 0) {
            throw new IllegalArgumentException("Decay must be non-negative");
        }
        if (effective.momentum() < 0 || effective.momentum() >= 1) {
            throw new IllegalArgumentException("Momentum must be in [0, 1)");
        }
        return effective;
    }

    private static double computeDefaultLearningRate(Dataset dataset) {
        double distance = dataset.closestInterClassDistance();
        double factor = Math.pow(dataset.size(), 3);
        if (distance <= 0 || factor == 0) {
            return 0.05;
        }
        return Math.max(distance / factor, 1e-4);
    }

    private static int computeEpochs(Dataset dataset, double learningRate) {
        double area = dataset.area();
        if (learningRate <= 0) {
            return 1_000;
        }
        long epochs = Math.round(Math.ceil(area / learningRate));
        return (int) Math.max(epochs, 1);
    }

    private void initialiseWeights() {
        int classes = Math.max(labels.size(), 1);
        weights = new double[classes][featureLength];
        bestWeights = new double[classes][featureLength];
        velocity = new double[classes][featureLength];
        for (int c = 0; c < classes; c++) {
            for (int d = 0; d < featureLength; d++) {
                double value = (RNG.nextDouble() - 0.5) / 10.0;
                weights[c][d] = value;
                bestWeights[c][d] = value;
                velocity[c][d] = 0.0;
            }
        }
        bestCorrect = 0;
    }

    private void train() {
        predictions = new String[dataset.size()];
        bestCorrect = 0;
        int maxEpochs = config.maxEpochs();
        for (epochsUsed = 0; epochsUsed < maxEpochs; epochsUsed++) {
            boolean converged = true;
            double learningRate = learningRateForEpoch(epochsUsed);
            for (int i = 0; i < dataset.size(); i++) {
                double[] features = featureMatrix[i];
                int actualClass = labelIndex.getOrDefault(dataset.label(i).toUpperCase(Locale.ROOT), -1);
                if (actualClass < 0) {
                    continue;
                }
                int predictedClass = predictClass(features);
                if (predictedClass != actualClass) {
                    converged = false;
                    updateWeights(actualClass, predictedClass, features, learningRate);
                }
            }
            int correct = countCorrectClassifications();
            if (correct >= bestCorrect) {
                bestCorrect = correct;
                copyWeights(weights, bestWeights);
            }
            if (converged) {
                break;
            }
        }
        copyWeights(bestWeights, weights);
    }

    private double learningRateForEpoch(int epoch) {
        if (!config.adaptiveLearningRate()) {
            return config.learningRate();
        }
        double denominator = 1.0 + config.decay() * epoch;
        return config.learningRate() / Math.max(denominator, 1e-6);
    }

    private void updateWeights(int actualClass, int predictedClass, double[] features, double learningRate) {
        double momentum = config.momentum();
        for (int axis = 0; axis < features.length; axis++) {
            double positiveStep = learningRate * features[axis];
            double negativeStep = -learningRate * features[axis];

            velocity[actualClass][axis] = momentum * velocity[actualClass][axis] + positiveStep;
            velocity[predictedClass][axis] = momentum * velocity[predictedClass][axis] + negativeStep;

            weights[actualClass][axis] += velocity[actualClass][axis];
            weights[predictedClass][axis] += velocity[predictedClass][axis];
        }
    }

    private void copyWeights(double[][] from, double[][] to) {
        for (int c = 0; c < from.length; c++) {
            System.arraycopy(from[c], 0, to[c], 0, from[c].length);
        }
    }

    private int countCorrectClassifications() {
        int correct = 0;
        for (int i = 0; i < dataset.size(); i++) {
            double[] features = featureMatrix[i];
            int predicted = predictClass(features);
            int actual = labelIndex.getOrDefault(dataset.label(i).toUpperCase(Locale.ROOT), -1);
            if (predicted == actual) {
                correct++;
            }
        }
        return correct;
    }

    private void evaluate() {
        predictions = new String[dataset.size()];
        for (int i = 0; i < dataset.size(); i++) {
            double[] features = featureMatrix[i];
            int clazz = predictClass(features);
            predictions[i] = labels.isEmpty() ? dataset.label(i) : labels.get(clazz);
        }
        computeMetrics();
    }

    private int predictClass(double[] features) {
        if (labels.isEmpty()) {
            return 0;
        }
        double bestScore = Double.NEGATIVE_INFINITY;
        int bestClass = 0;
        for (int c = 0; c < labels.size(); c++) {
            double score = 0;
            for (int axis = 0; axis < features.length; axis++) {
                score += features[axis] * weights[c][axis];
            }
            if (score > bestScore) {
                bestScore = score;
                bestClass = c;
            }
        }
        return bestClass;
    }

    private void computeMetrics() {
        int classes = labels.size();
        int samples = dataset.size();
        confusionMatrix = new int[classes][classes];
        precisionByLabel = new double[classes];
        recallByLabel = new double[classes];
        f1ByLabel = new double[classes];
        finalCorrect = 0;

        for (int i = 0; i < samples; i++) {
            int actual = labelIndex.getOrDefault(dataset.label(i).toUpperCase(Locale.ROOT), -1);
            if (actual < 0) {
                continue;
            }
            int predicted = labelIndex.getOrDefault(predictions[i].toUpperCase(Locale.ROOT), -1);
            if (predicted < 0) {
                continue;
            }
            confusionMatrix[actual][predicted]++;
            if (actual == predicted) {
                finalCorrect++;
            }
        }

        int[] rowSums = new int[classes];
        int[] colSums = new int[classes];
        for (int actual = 0; actual < classes; actual++) {
            for (int predicted = 0; predicted < classes; predicted++) {
                int value = confusionMatrix[actual][predicted];
                rowSums[actual] += value;
                colSums[predicted] += value;
            }
        }

        double macroF1Sum = 0.0;
        for (int c = 0; c < classes; c++) {
            int tp = confusionMatrix[c][c];
            int fp = colSums[c] - tp;
            int fn = rowSums[c] - tp;
            double precision = (tp + fp) == 0 ? 0.0 : (double) tp / (tp + fp);
            double recall = (tp + fn) == 0 ? 0.0 : (double) tp / (tp + fn);
            double f1 = (precision + recall) == 0 ? 0.0 : (2 * precision * recall) / (precision + recall);
            precisionByLabel[c] = precision;
            recallByLabel[c] = recall;
            f1ByLabel[c] = f1;
            macroF1Sum += f1;
        }

        accuracy = samples == 0 ? 0.0 : (double) finalCorrect / samples;
        precisionPercent = accuracy * 100.0;
        macroF1 = classes == 0 ? 0.0 : macroF1Sum / classes;
    }

    public void printReport() {
    Util.section("perceptron");
    System.out.printf(Locale.ROOT, " summary : samples %-4d | classes %-3d | expansion %s%n", dataset.size(), labels.size(), expansion.name());
    System.out.printf(Locale.ROOT, " training: lr %.6f%s | epochs %d/%d | momentum %.3f%n",
        config.learningRate(),
        config.adaptiveLearningRate() ? " (adaptive)" : "",
        epochsUsed + 1,
        config.maxEpochs(),
        config.momentum());
    if (config.adaptiveLearningRate()) {
        System.out.printf(Locale.ROOT, "          decay %.4f%n", config.decay());
    }
    System.out.printf(Locale.ROOT, " status  : accuracy %.2f%% | macro f1 %.3f | correct %d%n", precisionPercent, macroF1, finalCorrect);
    System.out.printf(Locale.ROOT, " geometry: area %.4f | nearest gap %.4f%n", dataset.area(), dataset.closestInterClassDistance());

        printWeightSummary();
        printPredictions();
        printMetrics();
    }

    private void printWeightSummary() {
        if (labels.isEmpty()) {
            return;
        }
        System.out.println();
        Util.section("weights");
        int baseFeatures = Math.max(featureLength - 1, 0);
        int limit = Math.min(baseFeatures, 4);
        for (int c = 0; c < labels.size(); c++) {
            StringBuilder builder = new StringBuilder();
            if (limit == 0) {
                builder.append("(no features)");
            }
            for (int axis = 0; axis < limit; axis++) {
                builder.append(String.format(Locale.ROOT, "f%d=%.4f", axis + 1, weights[c][axis]));
                if (axis < limit - 1) {
                    builder.append(" | ");
                }
            }
            if (baseFeatures > limit) {
                builder.append(" | ...");
            }
            double bias = weights[c][featureLength - 1];
            System.out.printf(Locale.ROOT, " %s -> %s | bias %.4f%n", labels.get(c), builder, bias);
        }
    }

    private void printPredictions() {
        if (dataset.size() == 0) {
            return;
        }
        System.out.println();
        Util.section("predictions");
        int display = Math.min(dataset.size(), 8);
        for (int i = 0; i < display; i++) {
            String actual = dataset.label(i);
            String predicted = predictions[i];
            boolean match = actual.equalsIgnoreCase(predicted);
            String marker = match ? Util.colourize("[ok]", "green") : Util.colourize("[x]", "red");
            System.out.printf(Locale.ROOT, " %2d | %-10s -> %-10s %s%n", i + 1, actual, predicted, marker);
        }
        if (dataset.size() > display) {
            System.out.printf(" ... +%d more samples%n", dataset.size() - display);
        }
        System.out.println(Util.colourize(String.format(Locale.ROOT, " accuracy %.1f%% (%d/%d)", Util.round(precisionPercent, 1), finalCorrect, dataset.size()), "yellow"));
    }

    private void printMetrics() {
        if (labels.isEmpty() || dataset.size() == 0) {
            System.out.println(Util.colourize("No labelled samples available for metrics.", "red"));
            return;
        }

        System.out.println();
        Util.section("confusion matrix");
        System.out.print(" actual/pred ");
        for (String label : labels) {
            System.out.printf("%10s", label);
        }
        System.out.println();
        for (int actual = 0; actual < labels.size(); actual++) {
            System.out.printf(" %10s", labels.get(actual));
            for (int predicted = 0; predicted < labels.size(); predicted++) {
                System.out.printf("%10d", confusionMatrix[actual][predicted]);
            }
            System.out.println();
        }

        System.out.println();
        Util.section("per-class metrics");
        for (int c = 0; c < labels.size(); c++) {
        System.out.printf(Locale.ROOT, " %s -> precision %.3f | recall %.3f | f1 %.3f%n",
                    labels.get(c), precisionByLabel[c], recallByLabel[c], f1ByLabel[c]);
        }
        System.out.printf(Locale.ROOT, " macro f1 %.3f | overall accuracy %.3f%n", macroF1, accuracy);
    }

    public double[][] weights() {
        double[][] copy = new double[weights.length][];
        for (int c = 0; c < weights.length; c++) {
            copy[c] = Arrays.copyOf(weights[c], weights[c].length);
        }
        return copy;
    }

    public String[] predictions() {
        return predictions.clone();
    }

    public int[][] confusionMatrix() {
        int[][] copy = new int[confusionMatrix.length][];
        for (int i = 0; i < confusionMatrix.length; i++) {
            copy[i] = Arrays.copyOf(confusionMatrix[i], confusionMatrix[i].length);
        }
        return copy;
    }

    public double accuracy() {
        return accuracy;
    }

    public double macroF1() {
        return macroF1;
    }

    public double[] precisionByLabel() {
        return Arrays.copyOf(precisionByLabel, precisionByLabel.length);
    }

    public double[] recallByLabel() {
        return Arrays.copyOf(recallByLabel, recallByLabel.length);
    }

    public double[] f1ByLabel() {
        return Arrays.copyOf(f1ByLabel, f1ByLabel.length);
    }

    public List<String> labels() {
        return List.copyOf(labels);
    }

    public TrainingConfig config() {
        return config;
    }

    public TrainingConfig trainingConfig() {
        return config;
    }

    public FeatureEngineering.Expansion expansion() {
        return expansion;
    }
}
