# PolyLearn Technical Guide

This document captures the full technical walkthrough of the PolyLearn Algorithm Atlas CLI. Use it alongside the top-level `README.md`, which focuses on the quick GitHub overview.

## 1. Architecture at a Glance

- **Entry point:** `Main` orchestrates the CLI loop from dataset discovery through reporting.
- **Data layer:** `Dataset`, `DatasetValidator`, `DataNormalization`, and `DatasetGenerator` provide ingestion, quality checks, scaling, and synthetic generation.
- **Feature layer:** `FeatureEngineering` and `FeatureTransformer` supply polynomial and radial-basis expansions.
- **Learning layer:** `Perceptron` trains a one-vs-rest multi-class perceptron; `LinearRegression` offers a 2D baseline comparison.
- **Outputs:** `RunLogger` produces JSON artefacts, while `PlotExporter` renders SVG decision landscapes.
- **Utilities:** `Util` centralises formatting, ANSI handling, statistics, timestamping, and numerical helpers.

```
Dataset -> Validation -> Normalisation -> Feature Expansion -> Linear Regression & Perceptron -> Reports & Artefacts
```

## 2. CLI Workflow

1. **Launch:** The CLI opens with ANSI colour selection and a quick-start reminder of the CSV-like file format (`label,f1,f2,...`).
2. **Dataset discovery:** Files ending in `.txt` inside `data/` are listed automatically; paths outside the folder can be pasted directly.
3. **Synthetic generation:** Option `G` invokes the preset generator with prompts for distribution, sample count, noise level, and optional persistence.
4. **Profiling:** After loading, the dataset snapshot summarises sample counts, dimensionality, bounding box, and label histogram.
5. **Quality checks:** `DatasetValidator` runs duplicate detection, per-axis statistics, and 3σ outlier counts.
6. **Preparation:** Users may apply `NONE`, `MIN_MAX`, or `Z_SCORE` normalisation, inspect the transformed statistics, and select a feature expansion.
7. **Training:** Linear regression diagnostics precede perceptron training. Hyperparameters (learning rate, epochs, adaptive decay, momentum) are adjustable each run.
8. **Review:** Console sections show weight snippets, predictions, confusion matrix, and per-class metrics.
9. **Post-run actions:** Export SVG plots, open log locations, or tweak parameters and rerun without reloading the dataset.

## 3. Data Ingestion & Validation

- **Format:** Rows follow `label,feature1,feature2,...`; lines starting with `#` are ignored. The loader trims whitespace and accepts arbitrary label strings.
- **Statistics:** For each axis the validator computes min, max, mean, and standard deviation, highlighting zero-variance columns.
- **Duplicate detection:** Samples are hashed on label plus features to flag identical records, aiding data hygiene.
- **Outliers:** Values exceeding $3\sigma$ from the mean increment per-axis counters; warnings surface in both CLI and run logs.
- **Geometry helpers:** `Dataset` tracks axis spans, longest axis length, and a nearest inter-class gap, which informs default learning rates.

## 4. Normalisation Strategies

| Strategy  | Description                    | Notes                                               |
| --------- | ------------------------------ | --------------------------------------------------- |
| `NONE`    | Pass-through                   | Recommended when inputs are already scaled.         |
| `MIN_MAX` | Rescales each axis to $[0, 1]$ | Keeps original ordering; safe for bounded features. |
| `Z_SCORE` | Standardises to mean 0, std 1  | Centre and scale to support RBF/gradient updates.   |

The normaliser records original means, standard deviations, minima, and maxima so that logs capture reversible transformations.

## 5. Feature Engineering Options

| Expansion      | Transformation sketch                                              | Use case                                                            |
| -------------- | ------------------------------------------------------------------ | ------------------------------------------------------------------- |
| `NONE`         | $\phi(x) = x$                                                      | Linear boundaries and quick baselines.                              |
| `QUADRATIC`    | $\phi(x) = [x, x^2, \sum_{i<j} x_i x_j]$                           | Captures parabolic and interaction effects.                         |
| `RADIAL_BASIS` | $\phi(x) = [x, e^{-\gamma\lVert x \rVert^2}]$ with $\gamma = 0.05$ | Adds a global RBF feature to approximate circular decision regions. |

Each transformer guarantees consistent dimensionality and appends a bias term downstream during perceptron training.

## 6. Training Configuration & Perceptron Dynamics

- **Initialisation:** One-vs-rest weight matrices are sampled from $\mathcal{U}(-0.05, 0.05)$ and paired with zeroed momentum buffers.
- **Learning rate:** Defaults to `max(distanceBetweenClosestClasses / n^3, 1e-4)`. Users may override and optionally enable inverse-time decay.
- **Epoch heuristic:** $\lceil \text{dataset.area} / \eta \rceil$ ensures larger bounding boxes receive more passes while permitting early convergence.
- **Momentum:** Standard additive term with coefficient in $[0, 1)$, reducing oscillations near class boundaries.
- **Best-weight tracking:** After each epoch the highest correct-classification snapshot is cached to guard against late-epoch regressions.
- **Update rule:** For misclassified sample $x$ with learnt rate $\eta$, class $i$ is incremented by $\eta x$ while the predicted class $j$ is decremented by the same amount (with momentum adjustments).

## 7. Evaluation Metrics

- **Accuracy:** $\frac{\text{correct}}{n}$ alongside a percentage summary.
- **Macro F1:** Arithmetic mean over class-wise $F_1$ scores, offering balanced evaluation under label imbalance.
- **Per-class metrics:** Precision, recall, and $F_1$ arrays for inspection.
- **Confusion matrix:** Square matrix indexed by the discovered label order; highlighted in both CLI and JSON logs.
- **Prediction samples:** First eight predictions listed with correctness markers for quick sanity checks.

## 8. Linear Regression Companion

The 2D regression module supports:

- Closed-form slope/intercept computations for the first two axes.
- Mean-centred diagnostics (`meanX`, `meanY`) to aid interpretation.
- A derived "segment length" metric from the mean point to the regression line, used in CLI summaries and logs.

## 9. SVG Plot Generation

### Decision Landscape

- The feature plane is discretised into an $80 \times 80$ grid.
- Each cell samples $x_1, x_2$ directly and fills remaining axes with dataset means prior to feature expansion.
- The perceptron selects the most activated class; the cell is coloured with a semi-transparent class tint.

### Overlays

- **Regression line:** Rendered as a dashed segment between $x_{\min}$ and $x_{\max}$.
- **Samples:** Circles coloured by true label with a contrasting stroke.
- **Legend:** Annotates class colours and the regression style; backgrounds adopt a dark theme for contrast.

### Palette

A 15-colour palette cycles for multi-class plots:

```
#e63946, #457b9d, #2a9d8f, #f4a261, #e9c46a,
#8d99ae, #06d6a0, #118ab2, #073b4c, #8338ec,
#ff006e, #fb5607, #bc6c25, #1d3557, #ef476f
```

Artefacts are written to `artifacts/plots/<dataset>_<runId>.svg` and the log file is patched with the final path.

## 10. JSON Run Logging

Every run persists a JSON summary in `artifacts/logs/`. Schema highlights:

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

Logs are append-only; plot paths are retrofitted after successful export calls.

## 11. Synthetic Dataset Presets

`DatasetGenerator` offers three reproducible distributions, each parameterised by samples, `NoiseLevel`, and a `SecureRandom` seed:

| Preset              | Labels           | Geometry                                   | Notes                                      |
| ------------------- | ---------------- | ------------------------------------------ | ------------------------------------------ |
| `LINEAR_SEPARABLE`  | `A`, `B`         | Two parallel bands with adjustable spread  | Ideal for baseline sanity checks.          |
| `GAUSSIAN_CLUSTERS` | `C1`, `C2`, `C3` | Triangular arrangement of Gaussian blobs   | Exercises multi-class handling.            |
| `CONCENTRIC_RINGS`  | `Inner`, `Outer` | Nested circles with configurable thickness | Highlights the need for feature expansion. |

### Noise Levels

| Level     | Spread multiplier | Label flips | Outlier ratio |
| --------- | ----------------: | ----------: | ------------: |
| `LOW`     |              0.65 |        0.00 |          0.00 |
| `MEDIUM`  |              1.00 |        0.02 |          0.02 |
| `HIGH`    |              1.60 |        0.06 |          0.05 |
| `EXTREME` |              2.40 |        0.12 |          0.10 |

Persisted datasets are written with six-decimal precision to maintain readability while keeping seeds reproducible.

## 12. Configuration Reference

- **TrainingConfig**
  - `learningRate`: Double > 0
  - `maxEpochs`: Integer > 0
  - `adaptiveLearningRate`: Boolean toggle
  - `decay`: Non-negative double used when adaptive mode is enabled
  - `momentum`: $[0, 1)$ real controlling the velocity term
- **Artifical Run IDs:** `Util.timestamp()` yields `yyyyMMdd-HHmmss` unique identifiers.
- **ANSI Control:** `Util.setAnsiEnabled` toggles coloured output; windows terminals fall back gracefully.

## 13. Complexity Snapshot

| Operation                     | Time Complexity                 | Space Complexity          |
| ----------------------------- | ------------------------------- | ------------------------- |
| Dataset loading               | $O(n \cdot d)$                  | $O(n \cdot d)$            |
| Validation (statistics)       | $O(n \cdot d)$                  | $O(d)$                    |
| Normalisation                 | $O(n \cdot d)$                  | $O(n \cdot d)$            |
| Feature expansion (quadratic) | $O(d^2)$ per sample             | $O(d^2)$ per sample       |
| Perceptron training           | $O(E \cdot n \cdot d' \cdot K)$ | $O(K \cdot d')$           |
| SVG rendering                 | $O(G^2 \cdot d' \cdot K)$       | $O(1)$ (streaming output) |

Parameters: $n$ samples, $d$ raw dimensions, $d'$ expanded dimensions, $K$ classes, $E$ epochs, grid resolution $G = 80$.

## 14. Known Limitations & Future Enhancements

- Visualisation is constrained to the first two axes; higher-dimensional datasets rely on summaries only.
- Radial basis feature uses a fixed $\gamma = 0.05$; exposing it would enable finer control.
- The workflow trains on the full dataset—no hold-out validation or cross-validation is present.
- No explicit regularisation; noisy datasets may benefit from weight decay or averaged perceptrons.
- Only three synthetic presets ship by default; expanding the catalogue would broaden coverage.

## 15. Directory Layout Cheat-Sheet

```
├── Code/                 # Legacy compiled artefacts (not updated automatically)
├── src/                  # Java sources listed above
├── data/                 # User-supplied or generated datasets (ignored by git)
├── artifacts/
│   ├── logs/             # JSON run summaries (auto-created)
│   └── plots/            # SVG decision visualisations (auto-created)
├── docs/TECHNICAL_GUIDE.md
├── README.md             # GitHub-facing summary
└── Report/               # Presentation assets and imagery
```

Refer back to this guide whenever you need implementation details or extension pointers.
