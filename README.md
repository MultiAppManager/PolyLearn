# PolyLearn Algorithm Atlas: Modern Multi-Class Perceptron Workbench (Java)

**What is it?**
PolyLearn is a modern, fully-instrumented command-line tool for exploring multi-class perceptron learning, feature engineering, linear regression diagnostics, and data visualization. It provides a guided workflow for experimenting with labelled datasets, synthetic data generation, and advanced metrics, all with a clean, minimal UI designed for Windows terminals.

**Why are we using it?**
PolyLearn is designed for hands-on experimentation with classic and modern machine learning concepts. It enables rapid prototyping, diagnostics, and visualization of classification boundaries, making it ideal for education, research, and report generation. The tool emphasizes reproducibility, transparency, and extensibility, with every run logged and visualized for analysis.

**Project Overview**
PolyLearn integrates:

- Multi-class perceptron training with adaptive learning and momentum
- Feature expansion (linear, quadratic, radial basis)
- Data validation and normalization
- Linear regression diagnostics
- SVG decision surface plotting
- Structured JSON logging

All legacy assignment references and base version code have been removed; this is a rebuilt, standalone workbench.

---

## Contents

- [Project Goals](#project-goals)
- [Key Features](#key-features)
- [Algorithms](#algorithms)
  - [Multi-class Perceptron](#multi-class-perceptron)
  - [Feature Expansion](#feature-expansion)
  - [Normalisation Strategies](#normalisation-strategies)
  - [Linear Regression Companion](#linear-regression-companion)
- [Workspace Tour](#workspace-tour)
- [Quick Start](#quick-start)
- [Interactive Workflow](#interactive-workflow)
- [Outputs & Artifacts](#outputs--artifacts)
- [Development Notes](#development-notes)
- [Troubleshooting](#troubleshooting)
- [License](#license)

---

## Project Goals

- Provide a modern, extensible CLI for multi-class perceptron exploration
- Support arbitrary labelled datasets, optional normalization, and custom feature transforms
- Deliver instant diagnostics: regression summary, perceptron metrics, confusion matrix, and sample predictions
- Persist every run as structured JSON and emit SVG decision plots for reports

## Key Features

- **Guided CLI** – dataset discovery, synthetic generators, optional hyper-parameter tuning, and streamlined menus
- **Synthetic generator** – configurable presets with adjustable noise levels, outliers, and reproducible seeds
- **Multi-class perceptron** – one-vs-rest style weight matrices, adaptive learning rate, and momentum
- **Feature engineering** – plug-in transformations (linear, quadratic, radial basis)
- **Data tooling** – duplicate detection, per-axis statistics, zero-variance warnings, configurable normalization (min-max or z-score)
- **Artifacts** – SVG decision plots with regression overlay and JSON logs (metrics, config, validation, normalization, confusion matrix)
- **Modern UI** – ANSI-aware sections, badges, and minimal prompts for Windows terminals

## Algorithms

### Multi-class Perceptron

**What is it?**
An online, supervised learning algorithm that maintains one weight vector (plus bias) per class label and updates them whenever a sample is misclassified.

**Why use it?**
It is simple, fast, and interpretable, making it perfect for teaching linear classification, prototyping decision boundaries, and understanding margin-based updates across multiple classes.

**How it works**
For an input sample with feature vector $x$, we evaluate

$$\hat{y} = \arg\max_k w_k^\top \phi(x)$$

where $\phi(x)$ is the selected feature expansion. After misclassification we update the winning and actual classes only:

$$w_{y}^{(t+1)} = w_{y}^{(t)} + \eta_t\, \phi(x), \qquad w_{\hat{y}}^{(t+1)} = w_{\hat{y}}^{(t)} - \eta_t\, \phi(x)$$

Momentum is applied with a velocity accumulator $v_k$:

$$v_k^{(t+1)} = \mu v_k^{(t)} + \Delta w_k^{(t)}, \qquad w_k^{(t+1)} = w_k^{(t)} + v_k^{(t+1)}$$

Adaptive learning rate decays as

$$\eta_t = \frac{\eta_0}{1 + \lambda t}$$

Momentum is applied with a velocity accumulator $v_k$:

$$v_k^{(t+1)} = \mu v_k^{(t)} + \Delta w_k^{(t)}, \qquad w_k^{(t+1)} = w_k^{(t)} + v_k^{(t+1)}$$

Adaptive learning rate decays as

$$\eta_t = \frac{\eta_0}{1 + \lambda t}$$

Metrics include per-class precision/recall/F1, macro F1, accuracy, and a full confusion matrix.

**What is this called?**
This variant is the _multi-class (one-vs-rest) perceptron with momentum and adaptive learning rate_, a classic linear classifier extended for multiple categories.

### Feature Expansion

**What is it?**
A collection of transformations that map the original feature space into richer representations, allowing the perceptron to capture non-linear relationships.

**Why use it?**
Expansions expose interaction terms and non-linear responses so that a linear classifier can model curved or clustered decision boundaries.

**How it works**
Pick one of:

| Expansion      | Transformation                                                        | Use-case                                    |
| -------------- | --------------------------------------------------------------------- | ------------------------------------------- |
| `NONE`         | $\phi(x) = x$                                                         | Linear boundaries                           |
| `QUADRATIC`    | Concatenate original features, squared terms, and a cross-term scalar | Captures polynomial decision surfaces       |
| `RADIAL_BASIS` | Append $\exp(-\gamma \lVert x \rVert^2)$ with $\gamma = 0.05$         | Adds non-linear response for clustered data |

**What is this called?**
These are _feature maps_ (a.k.a. basis expansions) commonly used in kernel methods and polynomial regression to increase model capacity without changing the core learning algorithm.

### Normalisation Strategies

**What is it?**
Optional scaling procedures that standardize feature ranges before training.

**Why use it?**
Normalizing stabilizes learning, prevents features with larger magnitudes from dominating updates, and accelerates convergence.

**How it works**
For each feature axis $i$ we can apply:

- **Min-Max**
  $$x'_i = \frac{x_i - \min_i}{\max_i - \min_i}$$
- **Z-Score**
  $$x'_i = \frac{x_i - \mu_i}{\sigma_i}$$
- **None** (raw features)

Statistics (means, std-devs, mins, maxes) are preserved in the log for reproducibility.

**What is this called?**
These procedures are known as _feature scaling_ (min-max normalisation and z-score standardisation).

### Linear Regression Companion

**What is it?**
An auxiliary least-squares regression that estimates a best-fit line through the first two feature axes.

**Why use it?**
It offers a quick sanity check on linear trends and provides geometric cues in the SVG plots, helping interpret separability before and after training.

**How it works**
Before perceptron training we fit a 2-D least-squares regression line

$$y = mx + c, \quad m = \frac{\sum_i (x_i - \bar{x})(y_i - \bar{y})}{\sum_i (x_i - \bar{x})^2}$$

The CLI reports slope, intercept, per-axis means, and the distance from dataset centroid to the intercept ("segment length"), giving a quick sanity check on linear separability.

**What is this called?**
This diagnostic is the classic _simple linear regression_ (ordinary least-squares) applied as an exploratory companion to classification.

## Workspace Tour

```
PolyLearn/
├─ src/
│  ├─ Main.java                # Interactive CLI
│  ├─ Dataset.java             # Immutable dataset representation & analytics
│  ├─ DatasetValidator.java    # Duplicate detection, statistics, warnings
│  ├─ DataNormalization.java   # Min-max & z-score transformers
│  ├─ FeatureEngineering.java  # Expansion registry & transformers
│  ├─ LinearRegression.java    # 2D diagnostics
│  ├─ Perceptron.java          # Multi-class learner & reporters
│  ├─ DatasetGenerator.java    # Synthetic presets (rings, moons, grids, ...)
│  ├─ RunLogger.java           # JSON artifact writer
│  ├─ PlotExporter.java        # SVG decision surface renderer
│  ├─ TrainingConfig.java      # Hyper-parameter value object
│  └─ Util.java                # ANSI helpers, math utilities, IO
└─ Code/bin/                   # Compiled classes (output target)
```

Data files (`Code/*.txt`) follow the `label,feature1,feature2,...` convention. Comment lines starting with `#` and blanks are ignored.

## Quick Start

1. **Install a JDK** (17 or newer) and ensure `javac` is on your `PATH`.
2. **Compile** the sources:

```cmd
cd /d d:\data\windows\Downloads\AI-Projects-master\Perceptron_LinearCategoriser
javac -d Code\bin src\*.java
```

3. **Launch** the interactive console:

```cmd
java -cp Code\bin Main
```

4. Follow the prompts to select or generate datasets, optionally apply normalization/feature expansion, and run training.

## Interactive Workflow

1. **Visual mode** – choose ANSI colour support (`neon` vs `minimal`).
2. **Dataset selection** – auto-discovered from `data/`, enter a path, or press `G` to generate synthetic samples (rings, checkerboards, blobs) with reproducible seeds.
3. **Validation** – duplicate counts, zero-variance axes, per-axis statistics, and textual warnings.
4. **Normalisation** – choose `NONE`, `MIN_MAX`, or `Z_SCORE`; summary stats for each axis are printed when scaling is applied.
5. **Feature expansion** – select the desired $\phi(x)$.
6. **Training config** – accept defaults or fine-tune learning rate, epochs, adaptive decay, and momentum.
7. **Reports** –
   - Linear regression summary.
   - Perceptron overview, weight highlights, prediction samples, confusion matrix, and per-class metrics.
8. **Post-run menu** – export SVG, reveal JSON log path, rerun with new settings, or return to the dataset browser.

## Outputs & Artifacts

| Artifact       | Location                                    | Contents                                                                                                                                                      |
| -------------- | ------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| JSON log       | `artifacts/logs/run-<timestamp>.json`       | Dataset info, validation stats, normalisation parameters, training config, regression metrics, perceptron metrics, confusion matrix; optionally the SVG path. |
| SVG plot       | `artifacts/plots/<dataset>_<timestamp>.svg` | Decision background, regression line, labelled samples, legend, run metadata.                                                                                 |
| Console report | stdout                                      | Styled textual summary with samples, metrics, and prompts.                                                                                                    |

## Development Notes

- Java 17+, no external dependencies.
- ANSI styling can be toggled off at startup for terminals without colour support.
- Synthetic presets and transformation defaults live in `DatasetGenerator` and `FeatureEngineering` respectively; add new options by extending their enums.
- Datasets must contain at least two distinct labels; unlabeled rows are rejected to keep the workflow strictly supervised.

### Running from an IDE

Set the working directory to the project root so the CLI can discover `Code/` and write `artifacts/`.

### Extending the Project

- Implement new `FeatureEngineering.Expansion` entries with a `FeatureTransformer` lambda
- Add additional normalization strategies to `DataNormalization.Strategy`
- Augment `RunLogger` to emit other artifacts (CSV, Markdown, etc.)

## Troubleshooting

- **`'javac' is not recognized`** – install a JDK and append `bin/` to the system `PATH`.
- **No datasets listed** – place `.txt` files inside `Rebuild/data/` or supply an absolute path.
- **Plot export fails** – ensure the dataset has at least two numeric features; the SVG renderer needs 2D coordinates.
- **Poor convergence** – try `Z_SCORE` normalisation, enable adaptive learning, reduce momentum, or increase epochs.

## Deep Algorithmic Analysis

### Overview of Components

This system implements a **supervised multi-class classification pipeline** with the following key stages:

1. **Data ingestion** → Parse CSV-like files into immutable `Dataset` objects
2. **Validation** → Statistical analysis, duplicate detection, outlier identification
3. **Normalisation** → Optional feature scaling (min-max or z-score)
4. **Feature expansion** → Transform input space for non-linear boundaries
5. **Training** → Multi-class perceptron with adaptive learning and momentum
6. **Evaluation** → Compute metrics (accuracy, precision, recall, F1, confusion matrix)
7. **Visualisation** → SVG decision surface plots with regression overlay
8. **Logging** → JSON artifacts for reproducibility

---

### 1. Dataset Loading & Representation

#### Input Format

Files follow the pattern: `label,feature1,feature2,...,featureN`

Example:

```
A,2.3,4.5
B,1.2,3.8
A,2.1,4.9
```

#### Parsing Logic (`Dataset.parseLine`)

For each line:

- Strip whitespace and skip empty lines or lines starting with `#`
- Split by comma
- First non-numeric token becomes the label
- All numeric tokens become features
- Reject rows with missing labels or fewer than 2 features

#### Internal Structure

- **Sample record**: `(label: String, features: double[])`
- **Dataset metrics** (computed once at construction):
  - Per-axis min/max/mean for bounding box calculations
  - Closest inter-class distance: $d_{\text{closest}} = \min_{i \in C_a, j \in C_b} \|x_i - x_j\|$ for distinct classes $C_a, C_b$
  - Area estimate: $\sum_{k=1}^{d} 2(\max_k - \min_k)$ (legacy heuristic for perceptron learning rate scaling)

---

### 2. Data Validation (`DatasetValidator`)

#### Metrics Computed

**Per-axis statistics:**
$$\mu_k = \frac{1}{n}\sum_{i=1}^{n} x_{i,k}, \quad \sigma_k = \sqrt{\frac{1}{n}\sum_{i=1}^{n}(x_{i,k} - \mu_k)^2}$$

**Outlier detection** (IQR method):

- Compute Q1 (25th percentile) and Q3 (75th percentile)
- IQR = Q3 - Q1
- Flag samples outside $[Q1 - 1.5 \times \text{IQR}, Q3 + 1.5 \times \text{IQR}]$

**Duplicate detection:**

- Hash each feature vector, count collisions

**Zero-variance axes:**

- Flag axes where $\sigma_k < 10^{-9}$

#### Warnings Generated

- "Contains duplicate samples" if duplicates > 0
- "Axis X has zero variance" if $\sigma_k \approx 0$
- "Small dataset (< 10 samples)" for $n < 10$
- "High outlier ratio (> 10%)" if outlier percentage exceeds threshold

---

### 3. Normalisation Strategies

#### Min-Max Scaling (`MIN_MAX`)

Maps each feature to $[0, 1]$:
$$x'_{i,k} = \frac{x_{i,k} - \min_k}{\max_k - \min_k}$$

- **Use case**: When features have different units/ranges
- **Preserves**: Relative distances within each axis
- **Limitation**: Sensitive to outliers (one extreme value can compress the rest)

#### Z-Score Standardisation (`Z_SCORE`)

Centers and scales to mean 0, std 1:
$$x'_{i,k} = \frac{x_{i,k} - \mu_k}{\sigma_k}$$

- **Use case**: When you want features on a common scale with interpretable units
- **Advantage**: Robust to outliers (they become large z-scores but don't compress the rest)
- **Limitation**: Assumes roughly Gaussian distribution for best results

#### Implementation Notes

- Zero-range axes ($\max_k = \min_k$) are set to 0 to avoid division by zero
- Original statistics are preserved in the `Result` record for inverse transforms or logging

---

### 4. Feature Engineering

#### Base Features (`NONE`)

$$\phi(x) = x$$
No transformation; perceptron learns linear decision boundaries.

#### Quadratic Polynomial (`QUADRATIC`)

Given $x = [x_1, x_2, \ldots, x_d]$, construct:
$$\phi(x) = [x_1, x_2, \ldots, x_d, x_1^2, x_2^2, \ldots, x_d^2, \sum_{i<j} x_i x_j]$$

**Intuition**: Allows parabolic/elliptical boundaries. The cross-term $\sum_{i<j} x_i x_j$ captures interaction between features.

**Example** (2D):

- Input: $[x_1, x_2]$
- Output: $[x_1, x_2, x_1^2, x_2^2, x_1 x_2]$ (5 features)

#### Radial Basis Function (`RADIAL_BASIS`)

Append a Gaussian kernel centered at the origin:
$$\phi(x) = [x_1, \ldots, x_d, \exp(-\gamma \|x\|^2)]$$
where $\gamma = 0.05$ (hardcoded) and $\|x\|^2 = \sum_{k=1}^{d} x_k^2$.

**Intuition**: The RBF term decays with distance from origin, giving the perceptron a "proximity sensor" for clustered data.

**Use case**: When classes are arranged in concentric patterns or when you want a soft radial component.

---

### 5. Linear Regression Diagnostic

#### Least-Squares Fit (2D only)

Given pairs $(x_i, y_i)$ from the first two features:
$$m = \frac{\sum_{i=1}^{n}(x_i - \bar{x})(y_i - \bar{y})}{\sum_{i=1}^{n}(x_i - \bar{x})^2}, \quad c = \bar{y} - m\bar{x}$$

**Segment Length** (dataset-specific heuristic):
Distance from the dataset centroid $(\bar{x}, \bar{y})$ to the y-intercept $(0, c)$:
$$\ell = \sqrt{\bar{x}^2 + (c - \bar{y})^2}$$

This gives a rough measure of how "tilted" the regression line is relative to the data center.

#### Purpose

- Quick sanity check: if regression achieves ~100% separation, classes are likely linearly separable
- Visualised as a dashed yellow line in SVG plots

---

### 6. Multi-Class Perceptron Algorithm

#### Initialization

For $K$ classes and $d'$ features (after expansion + bias):

- Allocate weight matrix $W \in \mathbb{R}^{K \times d'}$
- Randomize each $w_{k,j} \sim \text{Uniform}(-0.05, 0.05)$
- Initialize velocity matrix $V = 0$ for momentum
- Track best weights (snapshot when training accuracy is highest)

#### Forward Pass (Prediction)

For input $\phi(x)$ (includes bias term = 1 appended):
$$\hat{y} = \arg\max_{k=1,\ldots,K} \left( \sum_{j=1}^{d'} w_{k,j} \phi(x)_j \right) = \arg\max_k \, w_k^\top \phi(x)$$

Ties are broken by earliest index.

#### Weight Update Rule

When predicted class $\hat{y} \neq$ actual class $y$:

**Standard update:**
$$w_y \leftarrow w_y + \eta_t \phi(x)$$
$$w_{\hat{y}} \leftarrow w_{\hat{y}} - \eta_t \phi(x)$$

**With momentum** ($\mu \in [0,1)$):
$$v_y^{(t+1)} = \mu v_y^{(t)} + \eta_t \phi(x), \quad w_y \leftarrow w_y + v_y^{(t+1)}$$
$$v_{\hat{y}}^{(t+1)} = \mu v_{\hat{y}}^{(t)} - \eta_t \phi(x), \quad w_{\hat{y}} \leftarrow w_{\hat{y}} + v_{\hat{y}}^{(t+1)}$$

Momentum smooths weight changes and can escape shallow local minima.

#### Learning Rate Schedule

**Fixed:**
$$\eta_t = \eta_0$$

**Adaptive (decay):**
$$\eta_t = \frac{\eta_0}{1 + \lambda t}$$
where $\lambda$ is the decay factor, $t$ is the epoch counter.

**Default heuristic:**
$$\eta_0 = \max\left(\frac{d_{\text{closest}}}{n^3}, 10^{-4}\right), \quad \text{epochs} = \max\left(\left\lceil \frac{\text{area}}{\eta_0}\right\rceil, 1\right)$$

This scales learning rate inversely with dataset complexity and sets epochs proportional to the search space.

#### Training Loop

```
for epoch = 1 to max_epochs:
    converged = true
    for each sample (x, y):
        ŷ = predict(x)
        if ŷ ≠ y:
            update weights (as above)
            converged = false
    if accuracy improved:
        save best weights
    if converged:
        break
restore best weights
```

#### Convergence Criterion

Training stops when all samples are correctly classified in a single epoch **or** `max_epochs` is reached.

---

### 7. Evaluation Metrics

#### Confusion Matrix

For $K$ classes, build a $K \times K$ matrix $C$ where $C_{ij}$ = count of samples with true label $i$ predicted as $j$.

#### Per-Class Metrics

For class $k$:

- **True Positives (TP):** $C_{kk}$
- **False Positives (FP):** $\sum_{i \neq k} C_{ik}$
- **False Negatives (FN):** $\sum_{j \neq k} C_{kj}$

$$\text{Precision}_k = \frac{\text{TP}_k}{\text{TP}_k + \text{FP}_k}, \quad \text{Recall}_k = \frac{\text{TP}_k}{\text{TP}_k + \text{FN}_k}$$

$$F1_k = \frac{2 \cdot \text{Precision}_k \cdot \text{Recall}_k}{\text{Precision}_k + \text{Recall}_k}$$

#### Aggregate Metrics

$$\text{Accuracy} = \frac{\sum_{k=1}^{K} C_{kk}}{\sum_{i,j} C_{ij}}, \quad \text{Macro F1} = \frac{1}{K}\sum_{k=1}^{K} F1_k$$

Macro F1 treats all classes equally (useful for imbalanced datasets).

---

### 8. SVG Plot Generation

#### Decision Background

- Grid the feature space into $80 \times 80$ cells
- For each cell center $(x_1, x_2)$:
  - Fill remaining features with dataset axis means (for $d > 2$)
  - Apply feature expansion $\phi([x_1, x_2, \mu_3, \ldots])$
  - Predict class $k$
  - Render a semi-transparent rectangle in class-$k$ colour

#### Overlays

- **Regression line**: Connect $(x_{\min}, y_{\text{pred}})$ to $(x_{\max}, y_{\text{pred}})$ with $y = mx + c$
- **Data points**: Circle each sample, coloured by true label
- **Legend**: List class colours plus regression line indicator

#### Colour Palette

15-colour scheme (wraps for $K > 15$):

```
#e63946, #457b9d, #2a9d8f, #f4a261, #e9c46a, #8d99ae, #06d6a0,
#118ab2, #073b4c, #8338ec, #ff006e, #fb5607, #bc6c25, #1d3557, #ef476f
```

---

### 9. JSON Logging Structure

```json
{
  "runId": "20251009-143522",
  "timestamp": "20251009-143522",
  "datasetLabel": "lineClass0.txt",
  "datasetSource": "data/lineClass0.txt",
  "synthetic": false,
  "samples": 15,
  "dimensions": 2,
  "validation": {
    "duplicates": 0,
    "zeroVarianceAxes": [],
    "mins": [0.2, 0.8],
    "maxs": [9.8, 9.5],
    "means": [5.1, 5.2],
    "stdDevs": [2.3, 2.1],
    "outliersPerAxis": [1, 0],
    "warnings": []
  },
  "normalization": {
    "strategy": "Z_SCORE",
    "means": [5.1, 5.2],
    "stdDevs": [2.3, 2.1],
    "mins": [0.2, 0.8],
    "maxs": [9.8, 9.5]
  },
  "training": {
    "learningRate": 0.00001394,
    "maxEpochs": 3068,
    "adaptiveLearningRate": false,
    "decay": 0.0,
    "momentum": 0.0,
    "featureExpansion": "QUADRATIC"
  },
  "linearRegression": {
    "slope": 0.71034,
    "intercept": 0.43293,
    "meanX": 5.1,
    "meanY": 5.2,
    "segmentLength": 5.12
  },
  "perceptron": {
    "accuracy": 1.0,
    "macroF1": 1.0,
    "labels": ["A", "B"],
    "precisionByLabel": [1.0, 1.0],
    "recallByLabel": [1.0, 1.0],
    "f1ByLabel": [1.0, 1.0],
    "confusionMatrix": [
      [7, 0],
      [0, 8]
    ]
  },
  "plotPath": "artifacts/plots/lineClass0_20251009-143522.svg"
}
```

---

### 10. Synthetic Dataset Presets

#### Available Generators (in `DatasetGenerator`)

- **TWO_BLOBS**: Gaussian clusters with controllable separation
- **CONCENTRIC_RINGS**: Inner/outer annuli (tests RBF expansion)
- **CHECKERBOARD**: Grid pattern (requires quadratic expansion)
- **MOONS**: Interlocking crescents (classic non-linear benchmark)
- **SPIRAL**: Two-arm logarithmic spiral (extremely non-linear)
- **LINEAR_SEPARABLE**: Clean linear boundary for sanity checks
- **THREE_CLUSTERS**: Equidistant blobs for multi-class testing

Each preset uses a `SecureRandom` seed for reproducibility.

---

### 11. Key Design Decisions

#### Why One-vs-Rest Perceptron?

- Scales naturally to $K > 2$ classes
- Each weight vector specialises in recognising its class
- Update rule penalises only the mistaken pair (actual vs predicted)

#### Why Track Best Weights?

Perceptron can oscillate after achieving 100% training accuracy (especially with momentum). Snapshotting the best epoch prevents regression.

#### Why Compute Closest Inter-Class Distance?

Used to scale the default learning rate: datasets with tight class boundaries need smaller steps to avoid overshooting.

#### Why Area Heuristic for Epochs?

Rough proxy for "search space size" — larger bounding boxes need more iterations to explore. In practice, early stopping (convergence check) usually kicks in first.

---

### 12. Complexity Analysis

| Operation                     | Time Complexity                 | Space Complexity          |
| ----------------------------- | ------------------------------- | ------------------------- |
| Dataset loading               | $O(n \cdot d)$                  | $O(n \cdot d)$            |
| Validation (stats)            | $O(n \cdot d)$                  | $O(d)$                    |
| Normalisation                 | $O(n \cdot d)$                  | $O(n \cdot d)$            |
| Feature expansion (quadratic) | $O(d^2)$ per sample             | $O(d^2)$ per sample       |
| Perceptron training           | $O(E \cdot n \cdot d' \cdot K)$ | $O(K \cdot d')$           |
| SVG rendering                 | $O(G^2 \cdot d' \cdot K)$       | $O(1)$ (streaming output) |

where:

- $n$ = samples
- $d$ = original dimensions
- $d'$ = expanded dimensions
- $K$ = classes
- $E$ = epochs
- $G$ = grid resolution (80)

---

### 13. Limitations & Future Work

#### Current Limitations

- **2D plot restriction**: SVG export only visualises first two features
- **Fixed RBF gamma**: $\gamma = 0.05$ is hardcoded; should be tunable
- **No cross-validation**: Trains on entire dataset; no held-out test split
- **No regularisation**: Perceptron can overfit with too many epochs on noisy data
- **Single perceptron variant**: No support for averaged perceptron or kernel trick

#### Potential Enhancements

- Add k-fold cross-validation and report generalisation metrics
- Implement L2 regularisation (weight decay)
- Support arbitrary $d$-dimensional plots via PCA projection
- Add early stopping based on validation set
- Integrate other classifiers (SVM, decision trees) for comparison
- Export trained models (serialise weights)

---

## License

MIT License – see `LICENSE` for details.
