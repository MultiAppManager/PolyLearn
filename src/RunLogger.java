import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;

public final class RunLogger {
    private static final Path LOG_DIR = Paths.get("artifacts", "logs");

    private RunLogger() {
    }

    public record RunData(String datasetLabel,
                          boolean synthetic,
                          int samples,
                          int dimensions,
                          String datasetSource,
                          DatasetValidator.ValidationReport validation,
                          DataNormalization.Result normalization,
                          FeatureEngineering.Expansion expansion,
                          TrainingConfig trainingConfig,
                          LinearRegression regression,
                          Perceptron perceptron) {
    }

    public record LogResult(Path path, String runId) {
    }

    public static LogResult logRun(RunData data) {
        String runId = Util.timestamp();
        try {
            Files.createDirectories(LOG_DIR);
            Path file = LOG_DIR.resolve(String.format(Locale.ROOT, "run-%s.json", runId));
            String payload = buildJson(runId, data);
            Files.writeString(file, payload, StandardCharsets.UTF_8);
            return new LogResult(file, runId);
        } catch (IOException ex) {
            System.out.println(Util.colourize("Failed to write run log: " + ex.getMessage(), "red"));
            return new LogResult(null, runId);
        }
    }

    public static void appendPlotPath(Path logFile, Path plotFile) {
        if (logFile == null || plotFile == null) {
            return;
        }
        try {
            String json = Files.readString(logFile, StandardCharsets.UTF_8);
            if (json.contains("\"plotPath\"")) {
                return;
            }
            int insertIndex = json.lastIndexOf('}');
            if (insertIndex < 0) {
                return;
            }
            String addition = String.format(Locale.ROOT, ",%n  \"plotPath\": \"%s\"%n}", escape(plotFile.toString()));
            String updated = json.substring(0, insertIndex) + addition;
            Files.writeString(logFile, updated, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.out.println(Util.colourize("Failed to append plot path to log: " + ex.getMessage(), "red"));
        }
    }

    private static String buildJson(String runId, RunData data) {
        StringBuilder builder = new StringBuilder();
        builder.append("{").append(System.lineSeparator());
        builder.append(String.format(Locale.ROOT, "  \"runId\": \"%s\",%n", runId));
        builder.append(String.format(Locale.ROOT, "  \"timestamp\": \"%s\",%n", runId));
        builder.append(String.format(Locale.ROOT, "  \"datasetLabel\": \"%s\",%n", escape(data.datasetLabel())));
        builder.append(String.format(Locale.ROOT, "  \"datasetSource\": \"%s\",%n", escape(data.datasetSource())));
        builder.append(String.format(Locale.ROOT, "  \"synthetic\": %s,%n", data.synthetic()));
        builder.append(String.format(Locale.ROOT, "  \"samples\": %d,%n", data.samples()));
        builder.append(String.format(Locale.ROOT, "  \"dimensions\": %d,%n", data.dimensions()));

        appendValidation(builder, data.validation());
        appendNormalization(builder, data.normalization());
        appendTraining(builder, data.trainingConfig(), data.expansion());
        appendRegression(builder, data.regression());
        appendPerceptron(builder, data.perceptron());

        builder.append("}");
        return builder.toString();
    }

    private static void appendValidation(StringBuilder builder, DatasetValidator.ValidationReport report) {
        builder.append("  \"validation\": {").append(System.lineSeparator());
        builder.append(String.format(Locale.ROOT, "    \"duplicates\": %d,%n", report.duplicateCount()));
        builder.append(String.format(Locale.ROOT, "    \"zeroVarianceAxes\": %s,%n", intListJson(report.zeroVarianceAxes())));
        builder.append(String.format(Locale.ROOT, "    \"mins\": %s,%n", doubleArrayJson(report.mins())));
        builder.append(String.format(Locale.ROOT, "    \"maxs\": %s,%n", doubleArrayJson(report.maxs())));
        builder.append(String.format(Locale.ROOT, "    \"means\": %s,%n", doubleArrayJson(report.means())));
        builder.append(String.format(Locale.ROOT, "    \"stdDevs\": %s,%n", doubleArrayJson(report.stdDevs())));
        builder.append(String.format(Locale.ROOT, "    \"outliersPerAxis\": %s,%n", intArrayJson(report.outliersPerAxis())));
        builder.append(String.format(Locale.ROOT, "    \"warnings\": %s%n", stringListJson(report.warnings())));
        builder.append("  },").append(System.lineSeparator());
    }

    private static void appendNormalization(StringBuilder builder, DataNormalization.Result result) {
        builder.append("  \"normalization\": {").append(System.lineSeparator());
        builder.append(String.format(Locale.ROOT, "    \"strategy\": \"%s\",%n", result.strategy()));
        builder.append(String.format(Locale.ROOT, "    \"means\": %s,%n", doubleArrayJson(result.means())));
        builder.append(String.format(Locale.ROOT, "    \"stdDevs\": %s,%n", doubleArrayJson(result.stdDevs())));
        builder.append(String.format(Locale.ROOT, "    \"mins\": %s,%n", doubleArrayJson(result.mins())));
        builder.append(String.format(Locale.ROOT, "    \"maxs\": %s%n", doubleArrayJson(result.maxs())));
        builder.append("  },").append(System.lineSeparator());
    }

    private static void appendTraining(StringBuilder builder, TrainingConfig config, FeatureEngineering.Expansion expansion) {
        builder.append("  \"training\": {").append(System.lineSeparator());
        builder.append(String.format(Locale.ROOT, "    \"learningRate\": %.8f,%n", config.learningRate()));
        builder.append(String.format(Locale.ROOT, "    \"maxEpochs\": %d,%n", config.maxEpochs()));
        builder.append(String.format(Locale.ROOT, "    \"adaptiveLearningRate\": %s,%n", config.adaptiveLearningRate()));
        builder.append(String.format(Locale.ROOT, "    \"decay\": %.8f,%n", config.decay()));
        builder.append(String.format(Locale.ROOT, "    \"momentum\": %.8f,%n", config.momentum()));
        builder.append(String.format(Locale.ROOT, "    \"featureExpansion\": \"%s\"%n", expansion.name()));
        builder.append("  },").append(System.lineSeparator());
    }

    private static void appendRegression(StringBuilder builder, LinearRegression regression) {
        builder.append("  \"linearRegression\": {").append(System.lineSeparator());
        builder.append(String.format(Locale.ROOT, "    \"slope\": %.8f,%n", regression.slope()));
        builder.append(String.format(Locale.ROOT, "    \"intercept\": %.8f,%n", regression.intercept()));
        builder.append(String.format(Locale.ROOT, "    \"meanX\": %.8f,%n", regression.meanX()));
        builder.append(String.format(Locale.ROOT, "    \"meanY\": %.8f,%n", regression.meanY()));
        builder.append(String.format(Locale.ROOT, "    \"segmentLength\": %.8f%n", regression.segmentLength()));
        builder.append("  },").append(System.lineSeparator());
    }

    private static void appendPerceptron(StringBuilder builder, Perceptron perceptron) {
        builder.append("  \"perceptron\": {").append(System.lineSeparator());
        builder.append(String.format(Locale.ROOT, "    \"accuracy\": %.8f,%n", perceptron.accuracy()));
        builder.append(String.format(Locale.ROOT, "    \"macroF1\": %.8f,%n", perceptron.macroF1()));
        builder.append(String.format(Locale.ROOT, "    \"labels\": %s,%n", stringListJson(perceptron.labels())));
        builder.append(String.format(Locale.ROOT, "    \"precisionByLabel\": %s,%n", doubleArrayJson(perceptron.precisionByLabel())));
        builder.append(String.format(Locale.ROOT, "    \"recallByLabel\": %s,%n", doubleArrayJson(perceptron.recallByLabel())));
        builder.append(String.format(Locale.ROOT, "    \"f1ByLabel\": %s,%n", doubleArrayJson(perceptron.f1ByLabel())));
        builder.append(String.format(Locale.ROOT, "    \"confusionMatrix\": %s%n", matrixJson(perceptron.confusionMatrix())));
        builder.append("  }").append(System.lineSeparator());
    }

    private static String doubleArrayJson(double[] values) {
        if (values == null) {
            return "[]";
        }
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            builder.append(String.format(Locale.ROOT, "%.8f", values[i]));
            if (i < values.length - 1) {
                builder.append(", ");
            }
        }
        builder.append(']');
        return builder.toString();
    }

    private static String matrixJson(int[][] matrix) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < matrix.length; i++) {
            builder.append(Arrays.toString(matrix[i]));
            if (i < matrix.length - 1) {
                builder.append(", ");
            }
        }
        builder.append(']');
        return builder.toString();
    }

    private static String stringListJson(Iterable<String> values) {
        StringBuilder builder = new StringBuilder("[");
        boolean first = true;
        for (String value : values) {
            if (!first) {
                builder.append(", ");
            }
            builder.append('"').append(escape(value)).append('"');
            first = false;
        }
        builder.append(']');
        return builder.toString();
    }

    private static String intListJson(Iterable<Integer> values) {
        StringBuilder builder = new StringBuilder("[");
        boolean first = true;
        for (int value : values) {
            if (!first) {
                builder.append(", ");
            }
            builder.append(value);
            first = false;
        }
        builder.append(']');
        return builder.toString();
    }

    private static String intArrayJson(int[] values) {
        if (values == null) {
            return "[]";
        }
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            builder.append(values[i]);
            if (i < values.length - 1) {
                builder.append(", ");
            }
        }
        builder.append(']');
        return builder.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
