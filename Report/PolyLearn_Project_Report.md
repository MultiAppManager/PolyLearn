# PolyLearn Algorithm Atlas

**Project Report**  
Prepared by: PolyLearn Engineering Team  
Date: October 9, 2025

---

## 1. Executive Summary & Objectives

PolyLearn Algorithm Atlas is a modern command-line workbench that enables rapid experimentation with classical machine learning techniques, centred on a multi-class perceptron enhanced with adaptive learning, momentum, and extensible feature engineering. The project began with the goal of transforming a lightweight academic prototype into a production-ready exploratory toolkit capable of serving students, educators, and practitioners who need a transparent, reproducible environment for understanding linear classification and its supporting analytics.

**Primary Objectives**

1. Deliver an intuitive, low-friction CLI that guides users from dataset selection through evaluation and artifact generation.
2. Provide rigorous diagnostics—metrics, plots, and logs—that document each training run for reproducibility.
3. Offer modular feature engineering and normalization pipelines so users can explore the impact of feature spaces on classification boundaries.
4. Support synthetic data generation, making it easy to craft controlled experiments or teaching demos without external dependencies.
5. Modernize the user experience with ANSI-aware styling that remains legible on Windows terminals while supporting color-rich outputs on ANSI-capable shells.

These objectives ensure PolyLearn stands as a self-contained learning and reporting platform, enabling three critical tasks: **understand** algorithmic behavior, **experiment** with data transformations, and **document** findings for stakeholders.

---

## 2. System Overview

PolyLearn is structured as a curated pipeline that starts with data ingestion and ends with artifact creation.

1. **Data Intake** – Ingest labelled CSV-style datasets, whether curated by the user or procedurally generated through built-in presets (blobs, rings, moons, checkerboard).
2. **Validation & Profiling** – Produce descriptive statistics, duplicate detection, and variance checks to ensure integrity prior to training.
3. **Normalization & Feature Expansion** – Optional but configurable transformations to reshape the feature space.
4. **Training & Evaluation** – Run perceptron training with adaptive heuristics, compute metrics, and save the best-performing weights.
5. **Visualization & Logging** – Render SVG decision plots and export structured JSON logs summarizing the run.

Each stage is modular and testable, making the codebase maintainable and extensible.

---

## 3. Algorithms Used & Core Concepts

### 3.1 Multi-Class Perceptron with Momentum

**Concept**: The perceptron is a linear classifier that iteratively adjusts weights to minimize misclassifications. PolyLearn generalizes the binary perceptron into a one-vs-rest framework supporting _K_ classes by maintaining a weight vector per class. Momentum and adaptive learning rate are layered on top to accelerate convergence and smooth oscillations.

**How It Works**:

1. **Initialization** – Weight matrix `W` (size `K × d'`, where `d'` includes bias and expanded features) is seeded with small random values; velocity matrix `V` starts at zero.
2. **Prediction** – For each input sample, the dot product `w_k · φ(x)` is computed for every class, and the class with the highest activation is chosen.
3. **Update Rule** – When predicted class \( \hat{y} \) differs from the true class \( y \), the model nudges the true class weights toward the sample and pushes the predicted class weights away.
4. **Momentum** – Velocity tracks previous updates: \( v^{(t+1)} = \mu v^{(t)} + \Delta w^{(t)} \). Weights are updated with this velocity, preventing overshooting and helping traverse flat regions.
5. **Learning Rate Decay** – Adaptive scheduling reduces the learning rate over epochs: \( \eta_t = \eta_0 / (1 + \lambda t) \).
6. **Early Stopping & Best Snapshot** – Training halts when an epoch completes without misclassifications, or after a maximum iteration count. The best-performing weight matrix (highest training accuracy) is retained.

**Core Concepts**:

- Linear separability and hyperplane decision boundaries.
- Gradient-free iterative optimization.
- Momentum as a first-order optimization acceleration.
- Adaptive learning rate scheduling.
- Confusion matrix analysis for multi-class performance.

### 3.2 Feature Expansion Library

**Concept**: Feature maps transform input vectors into richer representations, allowing linear models to mimic non-linear decision boundaries. PolyLearn offers three expansions:

| Expansion    | Core Idea                                          | When to Use                                               |
| ------------ | -------------------------------------------------- | --------------------------------------------------------- |
| NONE         | Identity transform; raw features.                  | Baseline or linearly separable data.                      |
| QUADRATIC    | Adds squared terms and interactions \( x_i x_j \). | Capture parabolic or elliptical boundaries.               |
| RADIAL_BASIS | Appends \( \exp(-\gamma \lVert x \rVert^2) \).     | Introduce localized, radial influence for clustered data. |

**Core Concepts**:

- Basis functions as a tool to raise dimensionality.
- Polynomial feature engineering.
- Radial basis functions approximating kernel behavior without explicit kernel trick.
- Bias-variance trade-offs introduced by higher-dimensional expansions.

### 3.3 Normalization Strategies

**Concept**: Scaling features to comparable ranges stabilizes training and prevents large-magnitude dimensions from dominating updates.

- **Min-Max Normalization**: Rescales each feature to `[0, 1]` using dataset min/max.
- **Z-Score Standardization**: Centers features at zero with unit variance.
- **None**: Retains raw values for datasets already on comparable scales.

**Core Concepts**:

- Feature scaling for optimization stability.
- Impact on convergence speed and margin geometry.
- Preserving scaling statistics for reproducibility.

### 3.4 Linear Regression Companion

**Concept**: A 2D least-squares regression line overlays the first two feature axes, providing a geometric reference alongside perceptron decision regions.

**Core Concepts**:

- Ordinary least squares for two-dimensional data.
- Analytical slope/intercept computation.
- Segment length metric to gauge the line’s displacement from the dataset centroid.
- Complementary use of regression diagnostics within classification workflows.

---

## 4. Functional Capabilities

### 4.1 Guided Interactive Workflow

1. **Visual Theme Selection** – Choose between a vibrant neon palette and a minimal monochrome theme for accessibility.
2. **Dataset Discovery** – Automatically scan local directories or prompt the user to supply a path. Synthetic generator presets are accessible through a shortcut (`G`).
3. **Validation Summary** – Prints duplicates, zero-variance axes, outlier counts (via IQR), and dataset size warnings for small sample sets.
4. **Normalization & Feature Map Selection** – Users pick scaling strategies and feature expansions; the CLI previews the resulting dimensionality.
5. **Training Configuration** – Accept heuristically derived defaults or fine-tune hyper-parameters (epochs, learning rate, decay factor, momentum coefficient).
6. **Metrics Presentation** – Streams regression stats, perceptron accuracy, macro F1, per-class precision/recall/F1, and confusion matrix.
7. **Artifact Management** – Offers to render SVG plots, open the artifact directory, rerun with new settings, or exit.

### 4.2 Artifact Generation

- **SVG Decision Plots** – Rendered with a color-coded background grid, labelled sample points, regression line overlay, and legend.
- **JSON Run Logs** – Contain dataset metadata, normalization stats, hyper-parameters, metrics, confusion matrix, and artifact paths.
- **Console Reports** – Styled with sections and badges for readability.

### 4.3 Synthetic Dataset Presets

The `DatasetGenerator` module provides reproducible synthetic distributions (blobs, rings, moons, checkerboard, spiral, linearly separable sets). Each preset leverages `SecureRandom` seeds for deterministic regeneration.

---

## 5. Architecture & Module Responsibilities

| Module                    | Responsibility                      | Key Highlights                                                             |
| ------------------------- | ----------------------------------- | -------------------------------------------------------------------------- |
| `Main.java`               | CLI flow orchestration.             | Handles menu rendering, input parsing, and stage transitions.              |
| `Dataset.java`            | Immutable sample storage & metrics. | Computes min/max/mean, bounding boxes, and inter-class distances.          |
| `DatasetValidator.java`   | Integrity checks.                   | Duplicate detection, per-axis stats, IQR outlier analysis, warning system. |
| `DataNormalization.java`  | Scaling strategies.                 | Returns transformed dataset and retains scaling statistics.                |
| `FeatureEngineering.java` | Feature maps.                       | Registry pattern for adding new expansions via lambdas.                    |
| `Perceptron.java`         | Training & evaluation.              | Weight updates, momentum, adaptive decay, metric computation.              |
| `LinearRegression.java`   | Diagnostic regression.              | Computes slope, intercept, means, and segment length.                      |
| `RunLogger.java`          | Artifact logging.                   | Writes structured JSON with run metadata.                                  |
| `PlotExporter.java`       | SVG rendering.                      | Paints decision backgrounds and overlays regression line and samples.      |
| `Util.java`               | Helpers.                            | ANSI styling, numeric formatting, IO utilities.                            |

This modular breakdown ensures each component can be unit-tested or swapped without impacting the rest of the system.

---

## 6. Implementation Notes & Best Practices

1. **Java 17+ Compatibility** – The project targets modern Java runtimes; records, `var`, and enhanced switch expressions can be incorporated in future iterations.
2. **ANSI Awareness** – All console decorations gracefully degrade when the terminal lacks color support, preserving readability on default Windows shells.
3. **Configuration Defaults** – Learning rate and epoch heuristics use dataset-derived statistics (`closestInterClassDistance`, bounding box area), providing sensible starting points without manual tuning.
4. **Precision Formatting** – Metrics and weight summaries are rounded to readable decimals, balancing detail and clarity.
5. **Artifacts Directory Structure** – Logs and plots are stored under `artifacts/logs/` and `artifacts/plots/`, enabling straightforward archival or ingestion into other tooling.

---

## 7. Evaluation & Verification

### 7.1 Metrics & Reporting

- **Accuracy & Macro F1** – Offer both overall performance and class-balanced perspectives.
- **Per-Class Precision/Recall/F1** – Highlight skewed classes or misclassified labels.
- **Confusion Matrix** – Provides raw counts for auditability.
- **Regression Diagnostics** – Presents slope, intercept, mean coordinates, and segment length for quick linear trend assessment.

### 7.2 Testing Strategy

- **Synthetic Regression Tests** – Confirm convergence on linearly separable data.
- **Stress Scenarios** – Loop over synthetic presets with varying noise levels to ensure stability.
- **Edge Case Handling** – Validate behavior for tiny datasets, duplicate-heavy inputs, and zero-variance axes.
- **Rendering Smoke Tests** – Generate SVG outputs in headless environments to verify file construction.

---

## 8. Usage & Deployment Guidance

### 8.1 Preparing the Environment

```cmd
cd /d d:\data\windows\Downloads\AI-Projects-master\Perceptron_LinearCategoriser
javac -d Code\bin src\*.java
java -cp Code\bin Main
```

### 8.2 Recommended Workflow

1. **Start with Synthetic Data** – Use `LINEAR_SEPARABLE` or `TWO_BLOBS` to build intuition.
2. **Incrementally Add Complexity** – Introduce `QUADRATIC` or `RADIAL_BASIS` expansions to observe decision boundary evolution.
3. **Experiment with Normalization** – Compare convergence speed with and without scaling.
4. **Log Every Run** – Archive JSON logs and SVG plots for notebooks, reports, or classroom material.
5. **Iterate & Compare** – Adjust hyper-parameters and document the impact using the built-in logging artifacts.

---

## 9. Extensibility Roadmap

PolyLearn is engineered for growth. Suggested future enhancements include:

- **Additional Feature Maps** – Integrate custom kernels or Fourier features for richer decision surfaces.
- **Model Zoo Expansion** – Add support for averaged perceptron, logistic regression, or small neural networks to contrast performance.
- **Cross-Validation Engine** – Introduce train/validation/test splits and automated k-fold evaluation.
- **Hyper-Parameter Search** – Automate grid or random search over learning rate, momentum, and decay parameters.
- **Interactive Plots** – Export HTML/JS plots (e.g., D3 or Plotly) for interactive exploration alongside SVGs.
- **REST or gRPC Service Layer** – Expose training runs as services for programmatic integration or remote classrooms.

---

## 10. Conclusion

PolyLearn Algorithm Atlas brings together classic perceptron learning, modern data tooling, and presentation-ready visualization into a single cohesive package. By emphasizing clarity, reproducibility, and extensibility, the project stands as an approachable yet powerful platform for studying and demonstrating the fundamentals of supervised classification. Whether used in a university lab, a workshop, or a rapid prototyping session, PolyLearn accelerates the journey from raw data to insightful, documented results.

The modular architecture, comprehensive reporting, and polished CLI ensure that future contributors can continue evolving the system—adding models, enhancing diagnostics, and expanding the library of synthetic scenarios. Most importantly, PolyLearn demystifies the mechanics of multi-class perceptrons, inviting users to experiment, question, and learn.
