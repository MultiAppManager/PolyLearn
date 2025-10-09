import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunLoggerTest {

    @TempDir
    Path tempDir;

    @Test
    void writesJsonLogWithKeyFields() throws IOException {
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {0.0, 0.0}),
                new Dataset.Sample("A", new double[] {0.1, 0.2}),
                new Dataset.Sample("B", new double[] {5.0, 5.0}),
                new Dataset.Sample("B", new double[] {5.1, 5.2})
        ));

        DatasetValidator.ValidationReport validation = DatasetValidator.analyse(dataset);
        DataNormalization.Result normalization = DataNormalization.apply(dataset, DataNormalization.Strategy.NONE);
        TrainingConfig trainingConfig = new TrainingConfig(0.1, 200, false, 0.0, 0.0);
        LinearRegression regression = new LinearRegression(dataset);
        Perceptron perceptron = new Perceptron(dataset, trainingConfig, FeatureEngineering.Expansion.NONE);

        RunLogger.RunData runData = new RunLogger.RunData(
                "test-dataset",
                false,
                dataset.size(),
                dataset.dimensions(),
                "memory",
                validation,
                normalization,
                FeatureEngineering.Expansion.NONE,
                trainingConfig,
                regression,
                perceptron
        );

        String originalUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());
        try {
            RunLogger.LogResult result = RunLogger.logRun(runData);
            assertNotNull(result.path());
            assertTrue(Files.exists(result.path()));

            String json = Files.readString(result.path(), StandardCharsets.UTF_8);
            assertTrue(json.contains("\"datasetLabel\": \"test-dataset\""));
            assertTrue(json.contains("\"perceptron\""));
        } finally {
            System.setProperty("user.dir", originalUserDir);
        }
    }
}
