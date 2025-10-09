# PolyLearn Algorithm Atlas

Interactive Java CLI for exploring multi-class perceptron behaviour, linear regression diagnostics, and decision boundary visualisation in a single workflow.

## Contents

- [Why PolyLearn?](#why-polylearn)
- [Prerequisites](#prerequisites)
- [Quick Start](#quick-start)
- [Working with Data](#working-with-data)
- [What You Get from Each Run](#what-you-get-from-each-run)
- [Feature Highlights](#feature-highlights)
- [Sample Session](#sample-session)
- [Project Layout](#project-layout)
- [Documentation](#documentation)
- [Development Notes](#development-notes)
- [License](#license)

## Why PolyLearn?

- **Dataset-first UX:** Auto-discovers `.txt` files in `data/`, lets you paste arbitrary paths, or generate synthetic samples on the fly.
- **Full pipeline in one run:** Validation → normalisation → feature expansion → linear regression → perceptron training.
- **Insightful artefacts:** Saves JSON run logs and SVG decision plots for every experiment.
- **Tweak-friendly:** Change learning rate, momentum, feature expansions, or noise levels between runs without restarting.
- **Reproducible:** Seeds, hyperparameters, and transformations are persisted so you can replay any experiment later.

## Prerequisites

- Java 17 (or newer) on your `PATH`
- 250 MB free disk space for artefacts (plots + logs)
- Optional: A terminal that supports ANSI colours for the neon theme

## Quick Start

```bash
# compile (from repository root)
mkdir bin
javac -d bin src\*.java

# run the CLI
java -cp bin Main
```

The welcome screen guides you through colour output, dataset selection, and the end-to-end workflow.

## Working with Data

- **Format:** `label,feature1,feature2,...` (comments starting with `#` are ignored).
- **Drop files into `data/`** for automatic discovery, or paste full/relative paths when prompted.
- **Synthetic presets:** Choose between `LINEAR_SEPARABLE`, `GAUSSIAN_CLUSTERS`, or `CONCENTRIC_RINGS`, dial in sample counts and noise levels, and optionally persist the result back to `data/`.

## What You Get from Each Run

- **Console summaries:** Dataset snapshot, validation warnings, normalisation stats, linear regression fit, and perceptron metrics (accuracy, macro F1, confusion matrix, weight previews, sample predictions).
- **Artefacts:**
  - `artifacts/logs/run-<timestamp>.json` — full configuration + metric history, reproducible seeds included.
  - `artifacts/plots/<dataset>_<timestamp>.svg` — decision landscape with regression overlay and legend.
- **Re-run helpers:** Post-run menu offers SVG export, log location shortcut, or quick reconfiguration without reloading data.

## Feature Highlights

- Min–max or z-score normalisation (or none).
- Polynomial and radial-basis feature expansions.
- Adaptive learning rate and momentum support.
- One-vs-rest perceptron with best-weight tracking to prevent late-epoch regressions.
- Dark-themed SVG renderer with multi-class palette, sample overlays, and legends.
- Synthetic generator with Gaussian clusters, concentric rings, and linear presets (noise-configurable).
- Run logger stores intermediate statistics for easy regression testing.

## Sample Session

```
polylearn algorithm atlas
curate a dataset | test a separator | export the story

visual mode
 1) neon (ansi colours on)
 2) minimal (ansi colours off)
 0) Exit

datasets
 1) lineClass0.txt          15 rows
 2) lineClass1.txt          40 rows
 3) lineClass2.txt          60 rows

synthetic presets
 1) LINEAR_SEPARABLE [parallel bands]
 2) GAUSSIAN_CLUSTERS [triad blobs]
 3) CONCENTRIC_RINGS [nested circles]

perceptron
 summary : samples 040 | classes 002 | expansion QUADRATIC
 training: lr 0.000125 (adaptive) | epochs 112/250 | momentum 0.450
 status  : accuracy 97.5% | macro f1 0.973 | correct 39
```

## Project Layout

```
├── src/
│   ├── Main.java               # CLI entry point
│   ├── Dataset*.java           # Loading, validation, normalisation, generation
│   ├── FeatureEngineering.java # Expansion options and transformers
│   ├── Perceptron.java         # One-vs-rest trainer & metrics
│   ├── LinearRegression.java   # Baseline regression diagnostics
│   ├── PlotExporter.java       # SVG decision plot renderer
│   └── RunLogger.java          # JSON artefact writer
├── data/                       # Drop your .txt datasets here (ignored by git)
├── artifacts/                  # Auto-created logs/plots per run
├── docs/TECHNICAL_GUIDE.md     # Deep-dive documentation
├── Report/                     # Presentation assets
└── README.md
```

## Documentation

- **Need the deep dive?** See [`docs/TECHNICAL_GUIDE.md`](docs/TECHNICAL_GUIDE.md) for architecture diagrams, algorithms, JSON schemas, complexity analysis, and extension ideas.
- Legacy slideware lives in `Report/` for presentation assets.

## Development Notes

- Entry point: `Main.java`
- Core modules: `Dataset*`, `DataNormalization`, `FeatureEngineering`, `Perceptron`, `LinearRegression`
- Utilities: `RunLogger` (JSON), `PlotExporter` (SVG), `Util` (ANSI, stats, timestamps)

Feel free to fork, extend presets, or wire in alternative classifiers. Pull requests and issue reports are welcome.

## License

MIT License — see `LICENSE`.
