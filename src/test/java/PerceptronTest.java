import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class PerceptronTest {

    @Test
    void learnsPerfectSeparationOnSimpleDataset() {
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {0.0, 0.0}),
                new Dataset.Sample("A", new double[] {0.5, 0.2}),
                new Dataset.Sample("A", new double[] {0.1, 0.9}),
                new Dataset.Sample("B", new double[] {5.0, 5.0}),
                new Dataset.Sample("B", new double[] {5.5, 5.2}),
                new Dataset.Sample("B", new double[] {6.0, 5.8})
        ));

        TrainingConfig config = new TrainingConfig(0.1, 500, false, 0.0, 0.0);
        Perceptron perceptron = new Perceptron(dataset, config, FeatureEngineering.Expansion.NONE);

        assertEquals(1.0, perceptron.accuracy(), 1e-6);
        assertEquals(1.0, perceptron.macroF1(), 1e-6);
    }
}
