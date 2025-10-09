import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatasetTest {

    @TempDir
    Path tempDir;

    @Test
    void loadIgnoresCommentsBlanksAndMismatchedDimensions() throws IOException {
        Path file = tempDir.resolve("sample.txt");
        Files.writeString(file, String.join(System.lineSeparator(),
                "# comment",
                "A, 1, 2",
                " ",
                "B, 3, 4, 5"));

        Dataset dataset = Dataset.load(file);

        assertTrue(dataset.isLoaded());
        assertEquals(1, dataset.size());
        assertEquals(2, dataset.dimensions());
        assertArrayEquals(new double[] {1.0, 2.0}, dataset.samples().get(0).features());
    }

    @Test
    void computesDatasetGeometryAndClassGap() {
        Dataset dataset = Dataset.fromSamples(List.of(
                new Dataset.Sample("A", new double[] {0.0, 0.0}),
                new Dataset.Sample("A", new double[] {0.0, 1.0}),
                new Dataset.Sample("B", new double[] {5.0, 5.0}),
                new Dataset.Sample("B", new double[] {6.0, 5.5})
        ));

        assertEquals(4, dataset.size());
        assertEquals(2, dataset.dimensions());
        assertTrue(dataset.area() > 0);
        assertTrue(dataset.longestAxis() > 0);
        assertTrue(dataset.closestInterClassDistance() > 0);
    }
}
