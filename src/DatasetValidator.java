import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DatasetValidator {
    private DatasetValidator() {
    }

    public record ValidationReport(int samples,
                                   int dimensions,
                                   Map<String, Long> labelCounts,
                                   int duplicateCount,
                                   List<Integer> zeroVarianceAxes,
                                   double[] means,
                                   double[] stdDevs,
                                   double[] mins,
                                   double[] maxs,
                                   int[] outliersPerAxis,
                                   List<String> warnings) {
    }

    public static ValidationReport analyse(Dataset dataset) {
        if (dataset == null || !dataset.isLoaded()) {
            throw new IllegalArgumentException("Dataset must be loaded for validation");
        }
        int samples = dataset.size();
        int dims = dataset.dimensions();

        Map<String, Long> labelCounts = new LinkedHashMap<>();
        for (Dataset.Sample sample : dataset.samples()) {
            labelCounts.merge(sample.label().toUpperCase(Locale.ROOT), 1L, Long::sum);
        }

        int duplicateCount = countDuplicates(dataset);

        double[] means = new double[dims];
        double[] stds = new double[dims];
        double[] mins = new double[dims];
        double[] maxs = new double[dims];
        int[] outliers = new int[dims];
        List<Integer> zeroVarianceAxes = new ArrayList<>();

        for (int axis = 0; axis < dims; axis++) {
            double[] values = dataset.axis(axis);
            mins[axis] = Util.min(values);
            maxs[axis] = Util.max(values);
            means[axis] = Util.mean(values);
            stds[axis] = Util.stdDev(values);
            if (stds[axis] == 0 || maxs[axis] - mins[axis] == 0) {
                zeroVarianceAxes.add(axis);
            }
            outliers[axis] = countOutliers(values, means[axis], stds[axis]);
        }

        List<String> warnings = new ArrayList<>();
        if (duplicateCount > 0) {
            warnings.add(duplicateCount + " duplicate samples detected");
        }
        if (!zeroVarianceAxes.isEmpty()) {
            warnings.add("Zero variance axes: " + zeroVarianceAxes.stream()
                    .map(index -> Integer.toString(index + 1))
                    .reduce((a, b) -> a + ", " + b)
                    .orElse(""));
        }
        for (int axis = 0; axis < dims; axis++) {
            if (outliers[axis] > 0) {
                warnings.add("Axis " + (axis + 1) + " has " + outliers[axis] + " potential outliers");
            }
        }

        return new ValidationReport(samples, dims, labelCounts, duplicateCount, zeroVarianceAxes,
                means, stds, mins, maxs, outliers, warnings);
    }

    private static int countDuplicates(Dataset dataset) {
        Set<String> signatures = new LinkedHashSet<>();
        int duplicates = 0;
        for (Dataset.Sample sample : dataset.samples()) {
            StringBuilder builder = new StringBuilder(sample.label().toUpperCase(Locale.ROOT));
            builder.append("|");
            double[] features = sample.features();
            for (double feature : features) {
                builder.append(String.format(Locale.ROOT, "%.8f", feature)).append(",");
            }
            String signature = builder.toString();
            if (!signatures.add(signature)) {
                duplicates++;
            }
        }
        return duplicates;
    }

    private static int countOutliers(double[] values, double mean, double stdDev) {
        if (stdDev == 0) {
            return 0;
        }
        int count = 0;
        double threshold = 3 * stdDev;
        for (double value : values) {
            if (Math.abs(value - mean) > threshold) {
                count++;
            }
        }
        return count;
    }
}
