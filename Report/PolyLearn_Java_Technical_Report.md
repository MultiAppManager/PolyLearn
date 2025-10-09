# PolyLearn Java Technical Report

**Project:** PolyLearn Algorithm Atlas – Java Edition  
**Prepared for:** Java-focused system review  
**Date:** October 9, 2025

---

## 1. Executive Overview and Objectives

PolyLearn Algorithm Atlas is implemented entirely in modern Java (targeting Java 17+). The project delivers a console-based experimentation suite for perceptron classification, but the emphasis of this report is on the Java engineering decisions rather than machine-learning theory. The overall objectives are:

1. **Deliver a maintainable Java codebase** that showcases clean object-oriented decomposition, leverages modern language features (records, enhanced enums, streams), and enforces immutability where appropriate.
2. **Provide a guided CLI workflow** that demonstrates practical use of Java I/O, terminal interaction, and ANSI styling abstractions on Windows-based command shells.
3. **Ensure modular separation of concerns** so that each Java class has a single, testable responsibility—from dataset parsing and validation, to feature transformation, training, logging, and visualization.
4. **Facilitate reproducible experimentation** by wiring structured logging (JSON), deterministic random seeding, and artifact export mechanisms—all powered by Java’s standard libraries.
5. **Highlight Java-centric extensibility** by using enums, strategy patterns, and record types to allow future ML algorithms to integrate without major refactoring.

While PolyLearn executes ML tasks, this report intentionally concentrates on Java constructs, patterns, and class-level functionality supporting those tasks.

---

## 2. Java Architecture Overview

The source resides under `Rebuild/src/`, with each file representing a major module. The following subsections summarise the role and Java concepts showcased by each core class.

### 2.1 `Main.java`

- **Purpose:** Entry point and CLI controller. Uses static helper methods to orchestrate the end-to-end workflow.
- **Key Java Concepts:**
  - Streams and collectors for dataset discovery (`Files.list`, `Collectors.toList`).
  - ANSI toggle via configuration method, demonstrating user input handling (`Util.readLine`).
  - Enum-driven menus (selection of presets, noise levels, normalization strategies).
  - Guard clauses validating datasets (minimum label count) before proceeding.
- **Notable Methods:** `main`, `configureAnsiColours`, `discoverDatasets`, `generateSyntheticDataset`, `handleDatasetWorkflow`.

### 2.2 `Dataset.java`

- **Purpose:** Immutable data model representing labelled samples using nested record `Sample`.
- **Key Java Concepts:**
  - Java Record for concise DTO with validation logic in canonical constructor.
  - Immutable list creation (`List.copyOf`) to guard internal state.
  - Optional usage for safe line parsing (`parseLine`).
  - Aggregation of statistics using plain loops for performance and clarity.
- **Notable Methods:** `load`, `fromSamples`, `parseLine`, `axis`, `closestInterClassDistance`.

### 2.3 `DatasetGenerator.java`

- **Purpose:** Synthetic dataset factory with configurable noise.
- **Key Java Concepts:**
  - Enhanced enums (`Preset`, `NoiseLevel`) carrying descriptions and behaviour.
  - Static factory methods returning a record `GeneratedDataset` bundling metadata.
  - Randomised data synthesis using `java.util.Random`, label flipping, and outlier injection.
  - File persistence with `Files.write`.
- **Notable Methods:** `generate`, `persist`, `buildLinear`, `buildGaussianClusters`, `buildConcentricRings`.

### 2.4 `DatasetValidator.java`

- **Purpose:** Performs duplicate detection, summary statistics, and warning generation.
- **Key Java Concepts:**
  - Nested record `ValidationReport` to bundle results.
  - Stream reduction for duplicates; arrays for statistical accumulation.
  - IQR outlier analysis implemented with helper functions utilizing `Arrays.sort`.
- **Notable Methods:** `analyse`, `computePerAxisStats`, `collectWarnings`.

### 2.5 `DataNormalization.java`

- **Purpose:** Strategy pattern for scaling data.
- **Key Java Concepts:**
  - Enum `Strategy` with functional interfaces (lambdas) returning result records.
  - Defensive handling of zero-range axes to prevent divide-by-zero.
  - Encapsulation of normalization statistics via nested record `Result`.
- **Notable Methods:** `apply`, `normalizeMinMax`, `normalizeZScore`.

### 2.6 `FeatureEngineering.java`

- **Purpose:** Feature expansion registry.
- **Key Java Concepts:**
  - Enum constants mapping to `FeatureTransformer` functional interfaces.
  - Method references and lambda expressions transforming arrays.
  - Dynamic dimensionality calculation when expansions are applied.
- **Notable Methods:** `apply`, `expansionDimensions`, `quadratic`, `radialBasis`.

### 2.7 `Perceptron.java`

- **Purpose:** Core training loop and reporting for multi-class perceptron.
- **Key Java Concepts:**
  - Use of records for metrics (`PerClassMetrics`, `EpochSnapshot`).
  - Matrices implemented via primitive arrays for performance.
  - Control of random initialization using `SplittableRandom`.
  - Application of learning rate schedules, momentum, and best-weight preservation.
  - Rich console output using helper `Util` and formatted strings.
- **Notable Methods:** `train`, `updateWeights`, `predict`, `printReport`.

### 2.8 `LinearRegression.java`

- **Purpose:** Least-squares diagnostic for first two features.
- **Key Java Concepts:**
  - Double precision arithmetic with mean/variance helper methods.
  - Defensive checks for degenerate datasets (avoid division by zero).
  - Immutable design; values computed eagerly in constructor.
- **Notable Methods:** `LinearRegression(Dataset dataset)`, `printReport`, `segmentLength`.

### 2.9 `RunLogger.java`

- **Purpose:** JSON artifact writer.
- **Key Java Concepts:**
  - Manual JSON assembly using `StringBuilder` (no external libs).
  - Timestamping (`LocalDateTime`, `DateTimeFormatter`).
  - Optional file appends to include SVG plot path post-export.
- **Notable Methods:** `logRun`, `appendPlotPath`.

### 2.10 `PlotExporter.java`

- **Purpose:** SVG decision surface renderer.
- **Key Java Concepts:**
  - `StringBuilder` streaming pattern to minimize intermediate allocations.
  - Grid iteration using nested loops and helper methods for colour selection.
  - File writing via `Files.createDirectories` and `Files.writeString`.
- **Notable Methods:** `export`, `renderBackground`, `renderSamples`, `renderRegression`.

### 2.11 `Util.java`

- **Purpose:** Shared helpers for I/O, ANSI formatting, math utilities.
- **Key Java Concepts:**
  - Static fields controlling ANSI output.
  - Terminal input via `BufferedReader` on `System.in`.
  - Numerical helpers (`mean`, `stdDev`, `min`, `max`) reused across modules.
- **Notable Methods:** `readLine`, `section`, `colourize`, `mean`, `stdDev`.

### 2.12 `TrainingConfig.java`

- **Purpose:** Immutable configuration record for perceptron training.
- **Key Java Concepts:**
  - Java `record` with validation in canonical constructor.
  - Derived parameters (e.g., `adaptiveLearning`) expressed via methods.
- **Notable Methods:** `TrainingConfig(double learningRate, int maxEpochs, ...)`.

---

## 3. Algorithms (Java-Centric Perspective)

### 3.1 Multi-Class Perceptron Essentials

- **Implementation File:** `Perceptron.java`
- **Core Concept:** One-vs-rest perceptron implemented with primitive double arrays for efficiency.
- **Java Focus:**
  - Weight matrices as `double[][]`, initialised using deterministic random seeds.
  - Loop constructs handle epochs and sample iteration; early exit when convergence occurs.
  - Momentum tracked via additional arrays, illustrating stateful updates without external libraries.
  - Learning-rate decay executed through arithmetic operations inside the epoch loop.

### 3.2 Feature Expansion Strategies

- **Implementation File:** `FeatureEngineering.java`
- **Core Concept:** Enums map to lambda-based transformers returning new feature arrays.
- **Java Focus:** Demonstrates how to express strategy patterns concisely in Java 17, emphasising functional programming constructs inside an OO project.

### 3.3 Normalization Strategies

- **Implementation File:** `DataNormalization.java`
- **Core Concept:** Provide consistent scaling using simple arithmetic implemented with array traversal.
- **Java Focus:** Emphasises Java’s ability to deliver deterministic numerical pipelines without third-party frameworks, highlighting defensive programming (zero-range protection) and record-based result transport.

---

## 4. Functional Walkthrough (Java Interactions)

1. **Startup (`Main.main`)** – Configures ANSI mode, prints introductions, and triggers dataset discovery using Java NIO for directory traversal.
2. **Dataset Selection (`handleDatasetWorkflow`)** – Invokes `Dataset.load` to parse files via buffered reads, using regular expressions sparingly and leaning on primitive checks for speed.
3. **Validation (`DatasetValidator.analyse`)** – Utilises loops over primitive arrays to compute statistics; outputs warnings via `Util.section` formatting.
4. **Normalization & Expansion** – Strategy enums call functions on `Dataset` to produce transformed copies; new `Dataset` instances preserve immutability.
5. **Training (`Perceptron.train`)** – Manages arrays representing weights, velocities, predictions. Console reporting uses formatted strings and `Util.colourize` for readability.
6. **Logging (`RunLogger.logRun`)** – Builds JSON with explicit field order, writes to disk via `Files.writeString`, and ensures directories exist.
7. **Plotting (`PlotExporter.export`)** – Streams SVG markup line-by-line, demonstrating string manipulation and structured loops in Java.

This sequence underscores Java’s ability to coordinate file I/O, numerical computation, and console UX within a single cohesive toolkit.

---

## 5. Java Language Features Highlighted

| Feature                  | Example Usage                                                           | Benefit                                                    |
| ------------------------ | ----------------------------------------------------------------------- | ---------------------------------------------------------- |
| Records (`record`)       | `Dataset.Sample`, `TrainingConfig`, validator reports                   | Concise immutable data holders.                            |
| Enums with behaviour     | `DatasetGenerator.Preset`, `NoiseLevel`, `FeatureEngineering.Expansion` | Fluent strategy selection, built-in metadata.              |
| Streams & Collectors     | Dataset discovery, label histograms                                     | Declarative data processing with minimal boilerplate.      |
| Optional                 | `Dataset.parseLine`                                                     | Safe parsing, explicit absence handling.                   |
| NIO Files API            | `Files.list`, `Files.write`, `Files.createDirectories`                  | Modern file handling with checked exceptions.              |
| Functional Interfaces    | `FeatureTransformer`, lambda strategies                                 | Flexible transformation logic without inheritance trees.   |
| String Formatting        | `String.format`, `System.out.printf`                                    | Clean console output and logging.                          |
| Immutable Collections    | `List.copyOf`                                                           | Prevent accidental mutation, ensure thread-safety.         |
| Deterministic Randomness | `Random`, `SplittableRandom`                                            | Reproducible experiments, essential for logging and tests. |

---

## 6. Extension Points (Java Focus)

1. **Adding New Presets** – Extend `DatasetGenerator.Preset` with additional enum constants and companion builder methods; noise levels automatically apply.
2. **Integrating New Feature Maps** – Insert new enum entries in `FeatureEngineering` returning tailored lambdas; the rest of the pipeline reuses existing interfaces.
3. **Supporting Alternative Models** – Introduce new trainer classes (e.g., `LogisticRegressionTrainer`) following the pattern of `Perceptron`, then wire into `Main` menus.
4. **Enhancing Logging** – Implement additional writers in `RunLogger` (CSV, YAML) using Java’s writer classes or `java.nio.file.Files.newBufferedWriter`.
5. **Testing Hooks** – Because classes return immutable data structures, JUnit tests can easily supply fixtures and assert outcomes without side effects.

---

## 7. Recommendations for Java Developers

- **Modularisation:** Consider migrating to the Java Platform Module System (JPMS) to provide explicit module boundaries (`module-info.java`).
- **Logging Library Integration:** While `RunLogger` is bespoke, integrating `java.util.logging` or SLF4J could standardise log management.
- **Command Pattern for Menus:** Replace switch statements with command objects or method references stored in maps for greater extensibility.
- **Unit Test Coverage:** Establish a `src/test/java` structure with JUnit 5 to validate dataset parsing, normalization, and perceptron training.
- **Benchmarking:** Use Java Microbenchmark Harness (JMH) to profile hot loops (e.g., perceptron weight updates) if performance tuning becomes necessary.

---

## 8. Conclusion

PolyLearn Algorithm Atlas exemplifies how pure Java can power an end-to-end learning system without external ML libraries. Its strength lies in disciplined application of Java language features—records for immutable data, enums for behavior-rich configuration, streams for expressive data handling, and careful use of the NIO API for artifact management. The perceptron algorithm itself remains mathematically straightforward, but the real value for Java practitioners is the architecture: every class has a focused responsibility, interfaces remain flexible through function-oriented enums, and the CLI demonstrates robust input/output handling in Windows environments.

For teams interested in extending PolyLearn, the codebase provides a strong Java foundation. Additional algorithms, richer visualization, or integration with IDE tooling can be layered on with confidence thanks to the project’s clear package structure and immutability guarantees. Ultimately, PolyLearn serves both as a teaching aid for machine learning concepts and as a reference implementation for modern Java engineering practices in a console-first application.
