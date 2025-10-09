import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable view of a labelled point dataset loaded from a comma separated file.
 */
public final class Dataset {
    public record Sample(String label, double[] features) {
        public Sample {
            if (label == null || label.isBlank()) {
                throw new IllegalArgumentException("Label must be provided");
            }
            features = features.clone();
        }

        public int dimensions() {
            return features.length;
        }
    }

    private final List<Sample> samples;
    private final int dimensions;
    private final boolean loaded;
    private final double[] minPerAxis;
    private final double[] maxPerAxis;
    private final double area; // sum of axis ranges * 2 (mirrors legacy behaviour)
    private final double longestAxis;
    private final double closestInterClassDistance;

    private Dataset(List<Sample> samples) {
        this.samples = List.copyOf(samples);
        this.dimensions = samples.isEmpty() ? 0 : samples.get(0).dimensions();
        this.loaded = !samples.isEmpty();
        if (samples.isEmpty()) {
            this.minPerAxis = new double[0];
            this.maxPerAxis = new double[0];
            this.area = 0;
            this.longestAxis = 0;
            this.closestInterClassDistance = 0;
        } else {
            this.minPerAxis = new double[dimensions];
            this.maxPerAxis = new double[dimensions];
            for (int d = 0; d < dimensions; d++) {
                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                for (Sample sample : samples) {
                    double value = sample.features()[d];
                    if (value < min) {
                        min = value;
                    }
                    if (value > max) {
                        max = value;
                    }
                }
                minPerAxis[d] = min;
                maxPerAxis[d] = max;
            }
            double computedArea = 0;
            double computedLongest = 0;
            for (int d = 0; d < dimensions; d++) {
                double span = maxPerAxis[d] - minPerAxis[d];
                if (span > computedLongest) {
                    computedLongest = span;
                }
                computedArea += span * 2;
            }
            this.area = computedArea;
            this.longestAxis = computedLongest;
            this.closestInterClassDistance = computeClosestDistance(samples);
        }
    }

    public static Dataset load(Path file) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file);
        } catch (IOException e) {
            return new Dataset(Collections.emptyList());
        }
        List<Sample> parsed = new ArrayList<>();
        for (String rawLine : lines) {
            parseLine(rawLine).ifPresent(parsed::add);
        }
        // Ensure dimensional consistency
        if (!parsed.isEmpty()) {
            int expectedDimensions = parsed.get(0).dimensions();
            parsed.removeIf(sample -> sample.dimensions() != expectedDimensions);
        }
        return new Dataset(parsed);
    }

    public static Dataset fromSamples(List<Sample> samples) {
        if (samples == null) {
            throw new IllegalArgumentException("Samples collection must not be null");
        }
        return new Dataset(new ArrayList<>(samples));
    }

    private static Optional<Sample> parseLine(String rawLine) {
        if (rawLine == null) {
            return Optional.empty();
        }
        String trimmed = rawLine.strip();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return Optional.empty();
        }
        String[] tokens = trimmed.split(",");
        String label = null;
        List<Double> numericValues = new ArrayList<>();
        for (String token : tokens) {
            String part = token.trim();
            if (part.isEmpty()) {
                continue;
            }
            if (Util.isNumeric(part)) {
                numericValues.add(Double.parseDouble(part));
            } else if (label == null) {
                label = part;
            }
        }
        if (label == null || numericValues.size() < 2) {
            return Optional.empty();
        }
        double[] features = new double[numericValues.size()];
        for (int i = 0; i < numericValues.size(); i++) {
            features[i] = numericValues.get(i);
        }
        return Optional.of(new Sample(label, features));
    }

    private static double computeClosestDistance(List<Sample> samples) {
        Map<String, List<Sample>> byLabel = new HashMap<>();
    for (Sample sample : samples) {
        byLabel.computeIfAbsent(sample.label().toUpperCase(Locale.ROOT),
            labelKey -> new ArrayList<>(Math.max(4, labelKey.length())))
            .add(sample);
        }
        if (byLabel.size() < 2) {
            return 0;
        }
        double closest = Double.POSITIVE_INFINITY;
        List<String> labels = new ArrayList<>(byLabel.keySet());
        for (int i = 0; i < labels.size() - 1; i++) {
            for (int j = i + 1; j < labels.size(); j++) {
                List<Sample> classA = byLabel.get(labels.get(i));
                List<Sample> classB = byLabel.get(labels.get(j));
                for (Sample a : classA) {
                    for (Sample b : classB) {
                        double distance = euclidean(a.features(), b.features());
                        if (distance < closest) {
                            closest = distance;
                        }
                    }
                }
            }
        }
        return Double.isFinite(closest) ? closest : 0;
    }

    private static double euclidean(double[] a, double[] b) {
        int dims = Math.min(a.length, b.length);
        double sum = 0;
        for (int i = 0; i < dims; i++) {
            double diff = a[i] - b[i];
            sum += diff * diff;
        }
        return Math.sqrt(sum);
    }

    public boolean isLoaded() {
        return loaded;
    }

    public int size() {
        return samples.size();
    }

    public int dimensions() {
        return dimensions;
    }

    public List<Sample> samples() {
        return samples;
    }

    public String label(int index) {
        return samples.get(index).label();
    }

    public double[] axis(int axis) {
        double[] values = new double[samples.size()];
        for (int i = 0; i < samples.size(); i++) {
            values[i] = samples.get(i).features()[axis];
        }
        return values;
    }

    public double area() {
        return area;
    }

    public double longestAxis() {
        return longestAxis;
    }

    public double closestInterClassDistance() {
        return closestInterClassDistance;
    }

    public double min(int axis) {
        return minPerAxis[axis];
    }

    public double max(int axis) {
        return maxPerAxis[axis];
    }
}
