import java.util.ArrayList;
import java.util.List;

public final class DataNormalization {
    private DataNormalization() {
    }

    public enum Strategy {
        NONE("No scaling"),
        MIN_MAX("Scale each axis to [0, 1]"),
        Z_SCORE("Standardize axes to mean 0, std 1");

        private final String description;

        Strategy(String description) {
            this.description = description;
        }

        public String description() {
            return description;
        }
    }

    public record Stats(double[] means, double[] stdDevs, double[] mins, double[] maxs) {
    }

    public record Result(Dataset dataset,
                         Strategy strategy,
                         double[] means,
                         double[] stdDevs,
                         double[] mins,
                         double[] maxs) {
        
        public Stats stats() {
            return new Stats(means, stdDevs, mins, maxs);
        }
    }

    public static Result apply(Dataset dataset, Strategy strategy) {
        if (dataset == null || !dataset.isLoaded()) {
            throw new IllegalArgumentException("Dataset must be loaded for normalization");
        }
        Strategy effective = strategy == null ? Strategy.NONE : strategy;
        return switch (effective) {
            case NONE -> new Result(dataset, Strategy.NONE, new double[0], new double[0], new double[0], new double[0]);
            case MIN_MAX -> normalizeMinMax(dataset);
            case Z_SCORE -> normalizeZScore(dataset);
        };
    }

    private static Result normalizeMinMax(Dataset dataset) {
        int dims = dataset.dimensions();
        double[] mins = new double[dims];
        double[] maxs = new double[dims];
        double[] means = new double[dims];
        double[] stds = new double[dims];
        for (int axis = 0; axis < dims; axis++) {
            double[] values = dataset.axis(axis);
            mins[axis] = Util.min(values);
            maxs[axis] = Util.max(values);
            means[axis] = Util.mean(values);
            stds[axis] = Util.stdDev(values);
        }

        List<Dataset.Sample> samples = new ArrayList<>();
        for (Dataset.Sample sample : dataset.samples()) {
            double[] features = sample.features().clone();
            for (int axis = 0; axis < dims; axis++) {
                double range = maxs[axis] - mins[axis];
                if (range == 0) {
                    features[axis] = 0;
                } else {
                    features[axis] = (features[axis] - mins[axis]) / range;
                }
            }
            samples.add(new Dataset.Sample(sample.label(), features));
        }
        Dataset normalized = Dataset.fromSamples(samples);
        return new Result(normalized, Strategy.MIN_MAX, means, stds, mins, maxs);
    }

    private static Result normalizeZScore(Dataset dataset) {
        int dims = dataset.dimensions();
        double[] means = new double[dims];
        double[] stds = new double[dims];
        double[] mins = new double[dims];
        double[] maxs = new double[dims];
        for (int axis = 0; axis < dims; axis++) {
            double[] values = dataset.axis(axis);
            means[axis] = Util.mean(values);
            stds[axis] = Util.stdDev(values);
            mins[axis] = Util.min(values);
            maxs[axis] = Util.max(values);
        }

        List<Dataset.Sample> samples = new ArrayList<>();
        for (Dataset.Sample sample : dataset.samples()) {
            double[] features = sample.features().clone();
            for (int axis = 0; axis < dims; axis++) {
                double std = stds[axis];
                if (std == 0) {
                    features[axis] = 0;
                } else {
                    features[axis] = (features[axis] - means[axis]) / std;
                }
            }
            samples.add(new Dataset.Sample(sample.label(), features));
        }
        Dataset normalized = Dataset.fromSamples(samples);
        return new Result(normalized, Strategy.Z_SCORE, means, stds, mins, maxs);
    }
}
