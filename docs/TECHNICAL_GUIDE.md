# PolyLearn Technical Guide

Use this guide when you want a deeper look at how PolyLearn works under the hood. The main README gives the elevator pitch; this document explains each component, the data flow, and how to interpret the outputs.

---

## 1. Objectives at a glance

- **Teach** the full lifecycle of a simple classification experiment.
- **Experiment** with preprocessing (normalisation, feature expansion) and perceptron settings.
- **Document** every run with reproducible logs and plots that can go straight into reports or lectures.

---

## 2. System overview

Modules cooperate as follows:

```
Datasets → Validation → Normalisation → Feature Expansion →
Linear Regression (baseline) & Perceptron (classifier) → Reporting → Artefacts
```

| Layer              | Classes                                                                | Responsibility                                                                        |
| ------------------ | ---------------------------------------------------------------------- | ------------------------------------------------------------------------------------- |
| CLI control        | `Main`                                                                 | Drives menus, user prompts, and transitions between stages.                           |
| Data utilities     | `Dataset`, `DatasetGenerator`, `DatasetValidator`, `DataNormalization` | Load `.txt` files, create synthetic data, compute stats, scale features.              |
| Feature transforms | `FeatureEngineering`, `FeatureTransformer`                             | Provide raw, quadratic, and radial-basis mappings.                                    |
| Modelling          | `LinearRegression`, `Perceptron`, `TrainingConfig`                     | Train baseline line fit and one-vs-rest perceptron with configurable hyperparameters. |
| Reporting          | `RunLogger`, `PlotExporter`, `Util`                                    | Persist JSON logs, render SVG plots, handle colours, metrics, and timing helpers.     |

---

## 3. End-to-end workflow

1. **Launch & theme:** Select neon ANSI output or plain text.
2. **Select dataset:** Pick a discovered file, paste a path, or press `G` to craft a synthetic dataset (pick preset, sample count, noise level, optional save path).
3. **Inspect snapshot:** View sample counts, dimensions, label distribution, bounding box, and nearest class gap.
4. **Run quality checks:** Duplicate counter, zero-variance axes, min/max/mean/std per axis, and 3σ outlier warnings.
5. **Prepare data:** Apply `NONE`, `MIN_MAX`, or `Z_SCORE` scaling. Normalised axes are displayed instantly.
6. **Expand features:** Choose `NONE`, `QUADRATIC`, or `RADIAL_BASIS` expansion to alter feature space.
7. **Train models:**
   - `LinearRegression` computes slope/intercept for quick comparison.
   - `Perceptron` trains with optional adaptive decay and momentum, tracking the best-performing weights.
8. **Review metrics:** accuracy, macro F1, per-class precision/recall, confusion matrix, and the first eight predictions.
9. **Export or repeat:** Save SVG decision plots and JSON logs, open the log path, or rerun with tweaks while keeping the dataset in memory.

---

## 4. Data handling details

- **Input format:** `label,feature1,feature2,...` (comments starting with `#` are ignored).
- **Statistics collected:** min, max, mean, standard deviation for each axis, plus longest axis length and bounding-box area.
- **Duplicate detection:** hash of label + rounded features ensures identical rows are counted.
- **Outlier check:** any sample beyond three standard deviations from the mean on a given axis increments the warning counter.
- **Learning-rate helper:** the narrowest gap between class centroids influences the default perceptron learning rate so tightly packed classes use smaller steps.

---

## 5. Normalisation & feature options

| Option    | What it does                            | When to use                                              |
| --------- | --------------------------------------- | -------------------------------------------------------- |
| `NONE`    | Leave data as-is.                       | Already scaled datasets or comparisons.                  |
| `MIN_MAX` | Scale each axis to `[0, 1]`.            | Bounded features, visualisation parity.                  |
| `Z_SCORE` | Centre at 0 and scale to unit variance. | Gradient-based training, RBF expansion, mixed-unit data. |

| Expansion      | Transformation                          | Purpose                                           |
| -------------- | --------------------------------------- | ------------------------------------------------- |
| `NONE`         | $\phi(x)=x$                             | Linear boundary baseline.                         |
| `QUADRATIC`    | $[x, x^2, \sum_{i<j}x_ix_j]$            | Adds curvature and interactions.                  |
| `RADIAL_BASIS` | $[x, e^{-\gamma\|x\|^2}],\;\gamma=0.05$ | Adds a global non-linear bump for ring-like data. |

---

## 6. Algorithms explained

- **Linear Regression:** ordinary least squares on the first two features. Outputs slope, intercept, means, and "segment length" (distance from mean point to regression line). Useful sanity check for roughly linear separability.
- **Perceptron:** one-vs-rest classification.
  - Random weight initialisation in \((-0.05, 0.05)\).
  - Optional momentum buffer per weight for smoother updates.
  - Adaptive learning rate (inverse-time decay) if enabled: $\eta_t = \frac{\eta_0}{1 + d\cdot t}$.
  - Best epoch snapshot: if current accuracy beats the previous best, weights are stored so oscillations cannot degrade the final model.
- **Metrics:** accuracy, macro F1, per-class precision/recall/F1, plus the confusion matrix to study misclassifications.

---

## 7. Training configuration cheatsheet

| Setting        | Default behaviour                                | Notes                                         |
| -------------- | ------------------------------------------------ | --------------------------------------------- |
| Learning rate  | Derived from nearest class gap and sample count. | Always positive; can be overridden.           |
| Max epochs     | Derived from dataset area / learning rate.       | Early stop when training converges.           |
| Adaptive decay | Off by default.                                  | Slows learning rate over time when toggled.   |
| Momentum       | 0.0 by default.                                  | Range \([0,1)\); helps with noisy boundaries. |

Run settings are echoed in the JSON log for reproducibility.

---

## 8. Outputs and file formats

1. **Console report:** accessible summary of everything that happened.
2. **JSON log** (`artifacts/logs/run-<timestamp>.json`):
   - Run metadata (dataset label, source, synthetic flag, sizes).
   - Validation, normalisation, training, regression, and perceptron sections.
   - Optional `plotPath` once an SVG is exported.
3. **SVG plot** (`artifacts/plots/<dataset>_<timestamp>.svg`):
   - 80×80 decision grid tinted by predicted class.
   - Dashed regression line.
   - Circles for real samples with legend and metadata header.

Each run can be recreated by replaying the JSON settings and random seed stored in the log.

---

## 9. Synthetic dataset presets

| Preset              | Description                                                           | Labels           |
| ------------------- | --------------------------------------------------------------------- | ---------------- |
| `LINEAR_SEPARABLE`  | Two sloped bands separated by margin; great for baseline demos.       | `A`, `B`         |
| `GAUSSIAN_CLUSTERS` | Three Gaussian blobs at different centroids.                          | `C1`, `C2`, `C3` |
| `CONCENTRIC_RINGS`  | Inner and outer circles; highlights the need for non-linear features. | `Inner`, `Outer` |

Noise levels (Low, Medium, High, Extreme) control spread, label flips, and injected outliers. Data can be saved back to `data/` with six-decimal precision.

---

## 10. Performance snapshot

| Stage                | Time                                  | Space               |
| -------------------- | ------------------------------------- | ------------------- |
| Loading & validation | $O(n\cdot d)$                         | $O(n\cdot d)$       |
| Normalisation        | $O(n\cdot d)$                         | $O(n\cdot d)$       |
| Quadratic expansion  | $O(d^2)$ per sample                   | $O(d^2)$ per sample |
| Perceptron training  | $O(E\cdot n\cdot d'\cdot K)$          | $O(K\cdot d')$      |
| SVG rendering        | $O(G^2\cdot d'\cdot K)$ (with $G=80$) | $O(1)$ (stream)     |

Where $n$ = samples, $d$ = raw dimensions, $d'$ = expanded dimensions, $K$ = classes, $E$ = epochs.

---

## 11. Limitations & ideas for future work

- Visuals focus on the first two features; higher-dimensional data relies on numeric summaries.
- No hold-out validation or cross-validation; consider splitting data externally for generalisation checks.
- Radial-basis feature uses fixed $\gamma = 0.05$; exposing this would support finer control.
- No built-in regularisation; weight decay or averaged perceptrons could stabilise noisy datasets.
- Only three synthetic presets ship by default; more patterns (moons, checkerboards) are obvious extensions.

---

## 12. Screenshot gallery

| Branding                              | Decision boundary illustration                   |
| ------------------------------------- | ------------------------------------------------ |
| ![PolyLearn logo](../Report/logo.png) | ![Example plot export](../Report/Perceptron.png) |

| Dataset picker                                           | Synthetic generator                            |
| -------------------------------------------------------- | ---------------------------------------------- |
| ![CLI welcome and dataset list](../Report/algoatlas.png) | ![Generator wizard](../Report/databasegen.png) |

| Data validation                                      | Perceptron results                                  |
| ---------------------------------------------------- | --------------------------------------------------- |
| ![Snapshot + quality checks](../Report/datasnap.png) | ![Metrics and confusion matrix](../Report/algo.png) |

---

## 13. Build, testing, and CI

- **Gradle project:** `build.gradle` configures Java 17, the application entry point, and JUnit 5 with `gradle run` / `gradle test` as the primary commands. Source sets are mapped to the existing `src/` tree so no refactor was required.
- **Automated tests:** The `src/test/java` suite covers data loading, normalisation behaviour, perceptron convergence on a separable dataset, and JSON logging of runs.
- **Continuous integration:** `.github/workflows/ci.yml` installs Temurin JDK 17, provisions Gradle 8.7, and executes `gradle build` with stack traces enabled on every push or pull request targeting `main`.

Install Gradle locally or generate the wrapper (`gradle wrapper`) to keep command parity with the CI pipeline.

---

Refer back to this guide whenever you need implementation details, tuning advice, or screenshots for documentation.
