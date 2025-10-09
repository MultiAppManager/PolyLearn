import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelSerializerTest {

    @TempDir
    Path tempDir;

    @Test
    void saveAndLoadModelPreservesAccuracy() throws IOException {
        // Create and train a simple model
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {0.0, 0.0}),
                new Dataset.Sample("A", new double[] {0.5, 0.2}),
                new Dataset.Sample("B", new double[] {5.0, 5.0}),
                new Dataset.Sample("B", new double[] {5.5, 5.2})
        ));

        DataNormalization.Result normResult = DataNormalization.apply(dataset, DataNormalization.Strategy.Z_SCORE);
        TrainingConfig config = new TrainingConfig(0.1, 500, false, 0.0, 0.0);
        Perceptron perceptron = new Perceptron(normResult.dataset(), config, FeatureEngineering.Expansion.NONE);

        double originalAccuracy = perceptron.accuracy();
        double originalF1 = perceptron.macroF1();

        // Override user.dir for testing
        String originalUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            // Save model
            ModelSerializer.SaveResult saveResult = ModelSerializer.saveModel(
                    perceptron,
                    "test-dataset",
                    dataset.size(),
                    dataset.dimensions(),
                    normResult,
                    "test-model"
            );

            assertTrue(Files.exists(saveResult.path()));
            assertEquals("test-model", saveResult.modelId());

            // Load model
            ModelSerializer.SerializedModel loadedModel = ModelSerializer.loadModel("test-model");

            // Verify metadata
            assertEquals("test-model", loadedModel.modelId());
            assertEquals("test-dataset", loadedModel.datasetLabel());
            assertEquals(4, loadedModel.samples());
            assertEquals(2, loadedModel.dimensions());
            assertEquals(originalAccuracy, loadedModel.accuracy(), 1e-6);
            assertEquals(originalF1, loadedModel.macroF1(), 1e-6);
            assertEquals(DataNormalization.Strategy.Z_SCORE, loadedModel.normalization());
            assertEquals(FeatureEngineering.Expansion.NONE, loadedModel.expansion());

            // Verify predictions match
            double[] testFeatures = {2.5, 2.5};
            String prediction = ModelSerializer.predict(loadedModel, testFeatures);
            assertNotNull(prediction);
            assertTrue(loadedModel.labels().contains(prediction));

        } finally {
            System.setProperty("user.dir", originalUserDir);
        }
    }

    @Test
    void batchPredictionProcessesMultipleSamples() throws IOException {
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {0.0, 0.0}),
                new Dataset.Sample("B", new double[] {5.0, 5.0})
        ));

        DataNormalization.Result normResult = DataNormalization.apply(dataset, DataNormalization.Strategy.NONE);
        TrainingConfig config = new TrainingConfig(0.1, 100, false, 0.0, 0.0);
        Perceptron perceptron = new Perceptron(normResult.dataset(), config, FeatureEngineering.Expansion.NONE);

        String originalUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            ModelSerializer.SaveResult saveResult = ModelSerializer.saveModel(
                    perceptron,
                    "batch-test",
                    dataset.size(),
                    dataset.dimensions(),
                    normResult,
                    "batch-model"
            );

            ModelSerializer.SerializedModel model = ModelSerializer.loadModel("batch-model");

            List<double[]> samples = List.of(
                    new double[] {0.5, 0.5},
                    new double[] {4.5, 4.5},
                    new double[] {1.0, 1.0}
            );

            List<String> predictions = ModelSerializer.predictBatch(model, samples);

            assertEquals(3, predictions.size());
            predictions.forEach(pred -> assertTrue(model.labels().contains(pred)));

        } finally {
            System.setProperty("user.dir", originalUserDir);
        }
    }
}
