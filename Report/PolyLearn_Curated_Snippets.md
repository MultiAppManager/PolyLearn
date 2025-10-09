# PolyLearn Java Snippet Collection

A curated set of core Java functions illustrating the architecture and language features of PolyLearn Algorithm Atlas. Each entry includes the file path, method name, focused code excerpt, and key talking points for your report or presentation.

---

## 1. Dataset Discovery with Java NIO

- **File:** `Rebuild/src/Main.java`
- **Method:** `discoverDatasets`

```java
private static List<Path> discoverDatasets() {
    Path dataDir = Paths.get("data");
    if (!Files.isDirectory(dataDir)) {
        return List.of();
    }
    try (Stream<Path> stream = Files.list(dataDir)) {
        return stream
                .filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".txt"))
                .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                .collect(Collectors.toList());
    } catch (IOException e) {
        return List.of();
    }
}
```

**Why it matters:** Demonstrates Java NIO, streams, method references, and exception-safe resource handling via try-with-resources.

---

## 2. Fault-Tolerant CSV Parsing

- **File:** `Rebuild/src/Dataset.java`
- **Method:** `parseLine`

```java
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
```

**Why it matters:** Highlights defensive programming, use of `Optional`, inner record immutability, and manual parsing for performance.

---

## 3. Synthetic Dataset Factory with Noise Controls

- **File:** `Rebuild/src/DatasetGenerator.java`
- **Method:** `generate`

```java
public static GeneratedDataset generate(Preset preset,
                                        int totalSamples,
                                        long seed,
                                        NoiseLevel noiseLevel) {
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
```

**Why it matters:** Uses enhanced enums with behaviour, switch expressions (Java 17), rigorous validation, and reproducible randomness.

---

## 4. Strategy Enum for Normalisation

- **File:** `Rebuild/src/DataNormalization.java`
- **Snippet:** Enum declaration

```java
public enum Strategy {
    NONE("No scaling", dataset -> new Result(dataset,
            Strategy.NONE, new double[dataset.dimensions()], new double[dataset.dimensions()],
            new double[dataset.dimensions()], new double[dataset.dimensions()])),
    MIN_MAX("Min-Max", DataNormalization::normalizeMinMax),
    Z_SCORE("Z-Score", DataNormalization::normalizeZScore);

    private final String description;
    private final Function<Dataset, Result> transformer;

    Strategy(String description, Function<Dataset, Result> transformer) {
        this.description = description;
        this.transformer = transformer;
    }

    public Result apply(Dataset dataset) {
        return transformer.apply(dataset);
    }

    public String description() {
        return description;
    }
}
```

**Why it matters:** Showcases enums with attached behaviour, lambda expressions, and nested records to carry transformation metadata.

---

## 5. Feature Expansion Registry

- **File:** `Rebuild/src/FeatureEngineering.java`
- **Snippet:** Enum constants using lambdas

```java
public enum Expansion {
    NONE("Linear features", FeatureEngineering::identity, dataset -> dataset.dimensions()),
    QUADRATIC("Quadratic polynomial",
            FeatureEngineering::quadratic,
            dataset -> dataset.dimensions() + dataset.dimensions() + 1),
    RADIAL_BASIS("Radial basis",
            FeatureEngineering::radialBasis,
            dataset -> dataset.dimensions() + 1);

    private final String label;
    private final FeatureTransformer transformer;
    private final IntUnaryOperator dimensionSupplier;

    Expansion(String label, FeatureTransformer transformer, IntUnaryOperator dimensionSupplier) {
        this.label = label;
        this.transformer = transformer;
        this.dimensionSupplier = dimensionSupplier;
    }

    public double[] apply(double[] features) {
        return transformer.transform(features);
    }

    public int expandedDimensions(int originalDimensions) {
        return dimensionSupplier.applyAsInt(originalDimensions);
    }

    public String label() {
        return label;
    }
}
```

**Why it matters:** Demonstrates functional interfaces, method references, and dynamic dimension management through Java’s standard library.

---

## 6. Perceptron Weight Update with Momentum

- **File:** `Rebuild/src/Perceptron.java`
- **Method:** `updateWeights`

```java
private void updateWeights(int actualClass,
                           int predictedClass,
                           double[] features,
                           double learningRate,
                           double momentum) {
    for (int j = 0; j < weights[0].length; j++) {
        double deltaActual = learningRate * features[j];
        double deltaPredicted = -learningRate * features[j];

        velocities[actualClass][j] = momentum * velocities[actualClass][j] + deltaActual;
        velocities[predictedClass][j] = momentum * velocities[predictedClass][j] + deltaPredicted;

        weights[actualClass][j] += velocities[actualClass][j];
        weights[predictedClass][j] += velocities[predictedClass][j];
    }
}
```

**Why it matters:** Pure Java array math implementing momentum; tight loop optimised without third-party libraries.

---

## 7. Structured JSON Logging

- **File:** `Rebuild/src/RunLogger.java`
- **Method:** `logRun`

```java
public static LogResult logRun(RunData data) {
    String runId = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .format(LocalDateTime.now());
    Path logsDir = Path.of("artifacts", "logs");
    try {
        Files.createDirectories(logsDir);
        Path logFile = logsDir.resolve("run-" + runId + ".json");
        Files.writeString(logFile, buildJson(data, runId));
        return new LogResult(runId, logFile);
    } catch (IOException e) {
        System.out.println(Util.colourize("Failed to write log: " + e.getMessage(), "red"));
        return new LogResult(runId, null);
    }
}
```

**Why it matters:** Highlights Java time API usage, directory management, exception handling, and manual JSON composition using `StringBuilder` (see `buildJson`).

---

### How to Use These Snippets

- Copy the excerpts directly into your report with the provided context.
- Reference the “Why it matters” notes to emphasise Java concepts such as streams, enums with behaviour, records, primitive array optimisation, and standard library I/O.
- Pair each snippet with a diagram or explanation of its role in the PolyLearn workflow for maximum clarity.
