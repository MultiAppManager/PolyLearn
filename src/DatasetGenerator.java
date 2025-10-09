import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class DatasetGenerator {
    private DatasetGenerator() {
    }

    public enum Preset {
        LINEAR_SEPARABLE("Two linearly separable classes with adjustable noise"),
        GAUSSIAN_CLUSTERS("Three Gaussian clusters at different centroids"),
        CONCENTRIC_RINGS("Nested rings that challenge linear models");

        private final String description;

        Preset(String description) {
            this.description = description;
        }

        public String description() {
            return description;
        }
    }

    public enum NoiseLevel {
        LOW("Low", 0.65, 0.0, 0.0),
        MEDIUM("Medium", 1.0, 0.02, 0.02),
        HIGH("High", 1.6, 0.06, 0.05),
        EXTREME("Extreme", 2.4, 0.12, 0.10);

        private final String label;
        private final double spreadMultiplier;
        private final double labelFlipProbability;
        private final double outlierRatio;

        NoiseLevel(String label, double spreadMultiplier, double labelFlipProbability, double outlierRatio) {
            this.label = label;
            this.spreadMultiplier = spreadMultiplier;
            this.labelFlipProbability = labelFlipProbability;
            this.outlierRatio = outlierRatio;
        }

        public String label() {
            return label;
        }

        public double spreadMultiplier() {
            return spreadMultiplier;
        }

        public double labelFlipProbability() {
            return labelFlipProbability;
        }

        public double outlierRatio() {
            return outlierRatio;
        }
    }

    public record GeneratedDataset(Dataset dataset,
                                   NoiseLevel noiseLevel,
                                   Preset preset,
                                   int samples,
                                   long seed) {
    }

    public static GeneratedDataset generate(Preset preset, int totalSamples, long seed, NoiseLevel noiseLevel) {
        if (preset == null) {
            throw new IllegalArgumentException("Preset must be provided");
        }
        if (totalSamples <= 0) {
            throw new IllegalArgumentException("Total samples must be positive");
        }
        if (noiseLevel == null) {
            throw new IllegalArgumentException("Noise level must be provided");
        }
        Random random = new Random(seed);
        return switch (preset) {
            case LINEAR_SEPARABLE -> buildLinear(random, totalSamples, seed, preset, noiseLevel);
            case GAUSSIAN_CLUSTERS -> buildGaussianClusters(random, totalSamples, seed, preset, noiseLevel);
            case CONCENTRIC_RINGS -> buildConcentricRings(random, totalSamples, seed, preset, noiseLevel);
        };
    }

    public static Path persist(GeneratedDataset generated, Path targetDirectory, String fileName) throws IOException {
        if (generated == null || generated.dataset() == null) {
            throw new IllegalArgumentException("Generated dataset must not be null");
        }
        if (targetDirectory == null) {
            throw new IllegalArgumentException("Target directory must not be null");
        }
        Files.createDirectories(targetDirectory);
    String safeName = (fileName == null || fileName.isBlank())
        ? "generated_" + generated.preset().name().toLowerCase(Locale.ROOT)
        + "_" + generated.noiseLevel().name().toLowerCase(Locale.ROOT) + ".txt"
        : fileName;
        if (!safeName.toLowerCase(Locale.ROOT).endsWith(".txt")) {
            safeName = safeName + ".txt";
        }
        Path file = targetDirectory.resolve(safeName);
        List<String> lines = new ArrayList<>();
        for (Dataset.Sample sample : generated.dataset().samples()) {
            StringBuilder builder = new StringBuilder(sample.label());
            for (double feature : sample.features()) {
                builder.append(',').append(String.format(Locale.ROOT, "%.6f", feature));
            }
            lines.add(builder.toString());
        }
        Files.write(file, lines);
        return file;
    }

    private static GeneratedDataset buildLinear(Random random, int totalSamples, long seed, Preset preset, NoiseLevel noiseLevel) {
        int outliers = computeOutliers(totalSamples, noiseLevel);
        int baseSamples = Math.max(2, totalSamples - outliers);
        int classA = baseSamples / 2;
        int classB = baseSamples - classA;
        List<Dataset.Sample> samples = new ArrayList<>(totalSamples);
        double spread = 0.9 * noiseLevel.spreadMultiplier();
        for (int i = 0; i < classA; i++) {
            double baseX = randomRange(random, -10, 10) + random.nextGaussian() * 0.4 * noiseLevel.spreadMultiplier();
            double y = baseX * 0.8 + 2 + random.nextGaussian() * spread;
            String label = maybeFlipLabel(random, "A", "B", noiseLevel);
            samples.add(new Dataset.Sample(label, new double[]{baseX, y}));
        }
        for (int i = 0; i < classB; i++) {
            double baseX = randomRange(random, -10, 10) + random.nextGaussian() * 0.4 * noiseLevel.spreadMultiplier();
            double y = baseX * 0.8 - 2 + random.nextGaussian() * spread;
            String label = maybeFlipLabel(random, "B", "A", noiseLevel);
            samples.add(new Dataset.Sample(label, new double[]{baseX, y}));
        }
        injectOutliers(random, samples, new String[]{"A", "B"}, outliers, 20 * noiseLevel.spreadMultiplier());
        Dataset dataset = Dataset.fromSamples(samples);
        return new GeneratedDataset(dataset, noiseLevel, preset, dataset.size(), seed);
    }

    private static GeneratedDataset buildGaussianClusters(Random random, int totalSamples, long seed, Preset preset, NoiseLevel noiseLevel) {
        double[][] centroids = {{-4, -4}, {0, 5}, {5, -1}};
        String[] labels = {"C1", "C2", "C3"};
        int outliers = computeOutliers(totalSamples, noiseLevel);
        int baseSamples = Math.max(labels.length, totalSamples - outliers);
        List<Dataset.Sample> samples = new ArrayList<>(totalSamples);
        for (int i = 0; i < baseSamples; i++) {
            int cluster = random.nextInt(centroids.length);
            double[] center = centroids[cluster];
            double std = 1.1 * noiseLevel.spreadMultiplier();
            double x = center[0] + random.nextGaussian() * std;
            double y = center[1] + random.nextGaussian() * std;
            String label = maybeFlipLabel(random, labels[cluster], labels, noiseLevel);
            samples.add(new Dataset.Sample(label, new double[]{x, y}));
        }
        injectOutliers(random, samples, labels, outliers, 18 * noiseLevel.spreadMultiplier());
        Dataset dataset = Dataset.fromSamples(samples);
        return new GeneratedDataset(dataset, noiseLevel, preset, dataset.size(), seed);
    }

    private static GeneratedDataset buildConcentricRings(Random random, int totalSamples, long seed, Preset preset, NoiseLevel noiseLevel) {
        int outliers = computeOutliers(totalSamples, noiseLevel);
        int baseSamples = Math.max(2, totalSamples - outliers);
        int inner = baseSamples / 2;
        int outer = baseSamples - inner;
        List<Dataset.Sample> samples = new ArrayList<>(totalSamples);
        double innerRadiusMean = 2.2;
        double outerRadiusMean = 5.0;
        double innerStd = 0.25 * noiseLevel.spreadMultiplier();
        double outerStd = 0.45 * noiseLevel.spreadMultiplier();
        for (int i = 0; i < inner; i++) {
            double radius = innerRadiusMean + random.nextGaussian() * innerStd;
            double angle = randomRange(random, 0, Math.PI * 2);
            double x = Math.cos(angle) * radius + random.nextGaussian() * 0.25 * noiseLevel.spreadMultiplier();
            double y = Math.sin(angle) * radius + random.nextGaussian() * 0.25 * noiseLevel.spreadMultiplier();
            String label = maybeFlipLabel(random, "Inner", "Outer", noiseLevel);
            samples.add(new Dataset.Sample(label, new double[]{x, y}));
        }
        for (int i = 0; i < outer; i++) {
            double radius = outerRadiusMean + random.nextGaussian() * outerStd;
            double angle = randomRange(random, 0, Math.PI * 2);
            double x = Math.cos(angle) * radius + random.nextGaussian() * 0.35 * noiseLevel.spreadMultiplier();
            double y = Math.sin(angle) * radius + random.nextGaussian() * 0.35 * noiseLevel.spreadMultiplier();
            String label = maybeFlipLabel(random, "Outer", "Inner", noiseLevel);
            samples.add(new Dataset.Sample(label, new double[]{x, y}));
        }
        injectOutliers(random, samples, new String[]{"Inner", "Outer"}, outliers, 22 * noiseLevel.spreadMultiplier());
        Dataset dataset = Dataset.fromSamples(samples);
        return new GeneratedDataset(dataset, noiseLevel, preset, dataset.size(), seed);
    }

    private static double randomRange(Random random, double min, double max) {
        return min + (max - min) * random.nextDouble();
    }

    private static int computeOutliers(int totalSamples, NoiseLevel noiseLevel) {
        int suggested = (int) Math.round(totalSamples * noiseLevel.outlierRatio());
        return Math.max(0, Math.min(totalSamples / 2, suggested));
    }

    private static void injectOutliers(Random random,
                                       List<Dataset.Sample> samples,
                                       String[] labels,
                                       int outliers,
                                       double range) {
        if (outliers <= 0 || labels.length == 0) {
            return;
        }
        for (int i = 0; i < outliers; i++) {
            String label = labels[random.nextInt(labels.length)];
            double x = randomRange(random, -range, range);
            double y = randomRange(random, -range, range);
            samples.add(new Dataset.Sample(label, new double[]{x, y}));
        }
    }

    private static String maybeFlipLabel(Random random, String current, String alternate, NoiseLevel noiseLevel) {
        if (random.nextDouble() < noiseLevel.labelFlipProbability()) {
            return alternate;
        }
        return current;
    }

    private static String maybeFlipLabel(Random random, String current, String[] labelPool, NoiseLevel noiseLevel) {
        if (labelPool.length <= 1 || random.nextDouble() >= noiseLevel.labelFlipProbability()) {
            return current;
        }
        // Pick a different label uniformly at random
        List<String> others = new ArrayList<>(Math.max(1, labelPool.length - 1));
        for (String candidate : labelPool) {
            if (!candidate.equals(current)) {
                others.add(candidate);
            }
        }
        if (others.isEmpty()) {
            return current;
        }
        return others.get(random.nextInt(others.size()));
    }
}
