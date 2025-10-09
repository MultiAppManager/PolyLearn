# PolyLearn Algorithm Atlas

PolyLearn is a hands-on Java CLI that helps you explore simple machine-learning pipelines. In a single session you can load or generate a dataset, analyse its quality, train a perceptron classifier, check a linear regression baseline, and export visual reports for presentations.

---

## Overview

- **Goal:** give learners and practitioners a quick lab for understanding linear classification and the effect of preprocessing choices.
- **Audience:** students, data enthusiasts, instructors building demos, or engineers comparing lightweight models.
- **Core idea:** every run ends with the data story preserved as JSON logs and SVG plots, so you can revisit, share, or document your experiments.

---

## Quick Start

```bash
# Preferred: use Gradle for build + run
gradle run

# Execute the JUnit test suite
gradle test

# Manual fallback if you prefer raw javac
mkdir bin
javac -d bin src\*.java
java -cp bin Main
```

Requirements: Java 17+, ~250 MB free disk, and (optionally) a terminal with ANSI colour support for the neon theme. If you do not yet have Gradle, install it or generate the wrapper via `gradle wrapper` and then run `./gradlew` / `gradlew.bat` instead of `gradle`.

---

## Feature Checklist

| Area             | What you can do                                                                                                                                                    |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Dataset handling | Auto-discover `.txt` files in `data/`, paste custom paths, or generate synthetic sets (linear bands, Gaussian clusters, concentric rings) with reproducible seeds. |
| Data quality     | Spot duplicates, zero-variance axes, outliers, and bounding boxes before training.                                                                                 |
| Preprocessing    | Choose between **None**, **Min–Max**, or **Z-Score** scaling and apply optional **Quadratic** or **Radial Basis** feature expansion.                               |
| Modelling        | Run ordinary-least-squares linear regression and a one-vs-rest perceptron with configurable learning rate, adaptive decay, and momentum.                           |
| Reporting        | Review accuracy, macro F1, per-class metrics, confusion matrix, and weight previews. Export SVG decision plots and JSON summaries for each run.                    |

---

## Data + Model Workflow

1. **Visual mode:** pick coloured or plain output.
2. **Dataset choice:** load from disk or generate with preset/noise/sample prompts.
3. **Quality checks:** view summary stats, duplicates, gaps between classes, and warnings.
4. **Normalise & expand:** experiment with scaling and feature transforms.
5. **Train:** run linear regression diagnostics then train the perceptron.
6. **Inspect:** check predictions, matrix, metrics, and weight snippets.
7. **Export:** save SVG plot + JSON log, or rerun with adjusted hyperparameters.

---

## Algorithms in Play

- **Linear Regression (baseline):** ordinary least squares over the first two features.
- **Perceptron (classification):** one-vs-rest strategy with momentum buffers and best-weight checkpointing.
- **Feature Expansion:**
  - Quadratic polynomial terms (squares + cross-interaction).
  - Radial basis extra feature ($e^{-\gamma \|x\|^2}$, γ = 0.05).
- **Validation helpers:** 3σ outlier detection, duplicate hashing, range/mean/std checks per axis.

---

## Outputs

- **Console summary** for fast feedback.
- **`artifacts/logs/run-<timestamp>.json`** containing dataset info, preprocessing choices, hyperparameters, and metrics.
- **`artifacts/plots/<dataset>_<timestamp>.svg`** showcasing coloured decision regions, the regression line, and sample points.

Use the JSON + SVG bundle to build slide decks or store experiment audit trails.

---

## Project Structure

```
├── src/
│   ├── Main.java               # CLI entry point
│   ├── Dataset*.java           # loading, validation, normalisation, generation helpers
│   ├── FeatureEngineering.java # feature expansion strategies
│   ├── Perceptron.java         # classifier + metrics
│   ├── LinearRegression.java   # baseline fit
│   ├── PlotExporter.java       # SVG rendering
│   └── RunLogger.java          # JSON logging
├── data/                       # place datasets here (ignored by git)
├── artifacts/                  # generated logs + plots
├── build.gradle                # Gradle build + dependency management
├── docs/TECHNICAL_GUIDE.md     # extended documentation
├── Report/                     # presentation assets and screenshots
└── README.md
```

---

## Automation

- `gradle test` keeps regression checks fast and local.
- GitHub Actions workflow (`.github/workflows/ci.yml`) runs the Gradle build and test matrix on every push and pull request to enforce green builds.

---

## Learn More

Read [`docs/TECHNICAL_GUIDE.md`](docs/TECHNICAL_GUIDE.md) for a deeper explanation of architecture, training schedules, JSON schema, complexity, and future ideas.

---

## License

MIT License — see `LICENSE` for details.

---

## Screenshots

| Welcome & dataset menu                    | Synthetic dataset wizard                            |
| ----------------------------------------- | --------------------------------------------------- |
| ![CLI start screen](Report/algoatlas.png) | ![Synthetic generator flow](Report/databasegen.png) |

| Data checks & preprocessing                | Metrics & confusion matrix            |
| ------------------------------------------ | ------------------------------------- |
| ![Dataset validation](Report/datasnap.png) | ![Perceptron report](Report/algo.png) |
