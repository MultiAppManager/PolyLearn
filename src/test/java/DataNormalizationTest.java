import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class DataNormalizationTest {

    @Test
    void zScoreNormalisationProducesZeroMeanUnitVariance() {
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {1.0, 10.0}),
                new Dataset.Sample("B", new double[] {3.0, 30.0}),
                new Dataset.Sample("B", new double[] {5.0, 50.0})
        ));

        DataNormalization.Result result = DataNormalization.apply(dataset, DataNormalization.Strategy.Z_SCORE);
        Dataset normalised = result.dataset();

        double[] axis0 = normalised.axis(0);
        double[] axis1 = normalised.axis(1);

        assertEquals(0.0, Util.round(Util.mean(axis0), 6));
        assertEquals(0.0, Util.round(Util.mean(axis1), 6));
        assertEquals(1.0, Util.round(Util.stdDev(axis0), 6));
        assertEquals(1.0, Util.round(Util.stdDev(axis1), 6));
    }

    @Test
    void minMaxScalingMapsValuesBetweenZeroAndOne() {
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {2.0, 4.0}),
                new Dataset.Sample("B", new double[] {6.0, 8.0})
        ));

        DataNormalization.Result result = DataNormalization.apply(dataset, DataNormalization.Strategy.MIN_MAX);
        Dataset normalised = result.dataset();

        for (double value : normalised.axis(0)) {
            assertTrue(value >= 0.0 && value <= 1.0);
        }
        for (double value : normalised.axis(1)) {
            assertTrue(value >= 0.0 && value <= 1.0);
        }
    }
}
