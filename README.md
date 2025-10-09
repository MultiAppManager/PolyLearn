# PolyLearn

> **machine learning platform for linear classification**  
> From interactive training to REST API deployment in minutes ⚡

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)](https://github.com/KushalLimbasiya/PolyLearn)
[![Java](https://img.shields.io/badge/Java-17%2B-orange)](https://www.oracle.com/java/)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Docker](https://img.shields.io/badge/docker-ready-blue)](Dockerfile)

**PolyLearn** is an enterprise-grade Java platform for perceptron-based linear classification. Train models interactively, save and load them with full persistence, deploy as REST APIs, and process large datasets in batch mode—all with a clean CLI and comprehensive documentation.

Perfect for **students** learning ML fundamentals, **data scientists** prototyping models, and **engineers** building lightweight classification microservices.

---

## 📋 Table of Contents

- [Key Features](#-key-features)
- [Quick Start](#-quick-start)
- [Use Cases](#-use-cases)
- [Complete Workflow](#-complete-workflow)
- [Technical Features](#-technical-features)
- [Project Structure](#project-structure)
- [Production Features](#-production-features)
  - [REST API Server](#-rest-api-server)
  - [Model Persistence](#-model-persistence)
  - [Batch Processing](#-batch-processing)
  - [Docker Deployment](#-docker-deployment)
- [Testing & CI/CD](#-testing--cicd)
- [Screenshots](#-screenshots)
- [Contributing](#-contributing)
- [Project Stats](#-project-stats)
- [License](#-license)

---

## Overview

- **Goal:** give learners and practitioners a quick lab for understanding linear classification and the effect of preprocessing choices.
- **Audience:** students, data enthusiasts, instructors building demos, or engineers comparing lightweight models.
- **Core idea:** every run ends with the data story preserved as JSON logs and SVG plots, so you can revisit, share, or document your experiments.

---

## ✨ Key Features

- **🎯 Interactive CLI** - Train models with guided workflows, real-time feedback, and colorful visualizations
- **💾 Model Persistence** - Save/load trained models with full normalization metadata and preprocessing state
- **📦 Batch Processing** - Process thousands of samples via CSV with error tracking and confidence scores
- **🚀 REST API** - Production-ready HTTP endpoints for training, prediction, and model management
- **🐳 Docker Ready** - One-command deployment with Docker Compose
- **📊 Rich Visualization** - Export SVG decision boundaries and confusion matrices
- **🧪 Data Quality** - Automatic validation, outlier detection, and duplicate checking
- **⚙️ Feature Engineering** - Quadratic expansion and radial basis transformations
- **📝 Comprehensive Logging** - JSON audit trails for every training run
- **✅ Test Coverage** - Full JUnit test suite with CI/CD automation

---

## 🚀 Quick Start

### Prerequisites

- **Java 17+** (tested on Java 25)
- **Gradle 9+** (or use included wrapper)
- **250 MB** free disk space

### Installation

```bash
# Clone repository
git clone https://github.com/KushalLimbasiya/PolyLearn.git
cd PolyLearn

# Build project
gradle build

# Run interactive CLI
java -cp build/libs/PolyLearn.jar Main
```

### Quick Commands

```bash
# Interactive training
java -cp build/libs/PolyLearn.jar Main

# Start REST API server
java -cp build/libs/PolyLearn.jar ApiServer

# Batch prediction
java -cp build/libs/PolyLearn.jar BatchPredictor <model> <input.csv> <output.csv>

# Run tests
gradle test

# Docker deployment
docker-compose up -d
```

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

## 💡 Use Cases

| Scenario                  | Solution                                      |
| ------------------------- | --------------------------------------------- |
| **Learning ML basics**    | Interactive CLI with step-by-step guidance    |
| **Prototyping models**    | Quick training with instant visualization     |
| **Production deployment** | REST API with Docker orchestration            |
| **Batch classification**  | High-performance CSV processing               |
| **Model versioning**      | Save/load with full reproducibility           |
| **A/B testing**           | Compare normalization and feature strategies  |
| **Teaching & demos**      | Rich visualizations and comprehensive logging |

---

## 🎯 Complete Workflow

### Interactive Training Session

```
1. 🎨 Visual mode          → Choose colored or plain output
2. 📊 Dataset selection    → Load files or generate synthetic data
3. 🔍 Quality checks       → Validate, detect outliers, check duplicates
4. ⚙️  Preprocessing        → Normalize (Min-Max, Z-Score) + Feature expansion
5. 🧠 Model training       → Perceptron with momentum and adaptive learning
6. 📈 Results analysis     → Accuracy, F1, confusion matrix, weight visualization
7. 💾 Model persistence    → Save trained model with full metadata
8. 📦 Batch prediction     → Process CSV files with saved models
9. 📑 Export artifacts     → SVG plots + JSON logs for documentation
```

### Production API Workflow

```
1. 🚀 Deploy API           → docker-compose up -d
2. 📤 Upload dataset       → POST /api/train
3. 🎯 Single predictions   → POST /api/predict/{modelId}
4. 📊 Batch processing     → POST /api/predict-batch/{modelId}
5. 📋 List models          → GET /api/models
6. 💓 Health monitoring    → GET /health
```

---

## 🧠 Technical Features

### Algorithms

- **Perceptron Classifier** - One-vs-rest strategy with momentum, adaptive learning rate decay, and best-weight checkpointing
- **Linear Regression** - Ordinary least squares baseline for comparison
- **Feature Engineering** - Quadratic polynomial expansion and radial basis functions ($e^{-\gamma \|x\|^2}$)
- **Normalization** - Min-Max scaling and Z-Score standardization

### Data Quality

- **Validation** - Automatic duplicate detection, zero-variance axis checks, 3σ outlier detection
- **Synthetic Generation** - Linear bands, Gaussian clusters, concentric rings with reproducible seeds
- **Quality Reports** - Bounding boxes, class separation metrics, statistical summaries

### Outputs

- **Console** - Real-time feedback with colorful ANSI formatting
- **JSON Logs** - `artifacts/logs/run-<timestamp>.json` with complete training metadata
- **SVG Plots** - `artifacts/plots/<dataset>_<timestamp>.svg` with decision boundaries
- **Model Files** - `artifacts/models/<id>.json` with weights and normalization parameters

---

## Project Structure

```
PolyLearn/
├── src/                        # Java source code + tests
│   ├── Main.java               # Interactive CLI with integrated features
│   ├── ApiServer.java          # REST API server
│   ├── BatchPredictor.java     # Batch CSV processing
│   ├── ModelSerializer.java    # Model persistence
│   ├── Perceptron.java         # Perceptron classifier
│   ├── Dataset*.java           # Dataset handling and validation
│   ├── FeatureEngineering.java # Feature expansion strategies
│   ├── LinearRegression.java   # Baseline model
│   ├── PlotExporter.java       # SVG visualization
│   ├── RunLogger.java          # JSON logging
│   └── test/                   # JUnit test suite
├── scripts/                    # Helper scripts
│   ├── quickstart.bat          # Windows quick start
│   ├── quickstart.sh           # Linux/Mac quick start
│   ├── test-api.bat            # API testing
│   └── generate_*.py           # Dataset generators
├── data/                       # Training datasets
├── artifacts/                  # Generated outputs (models, logs, plots)
├── build/                      # Gradle build output (gitignored)
├── gradle/                     # Gradle wrapper
├── .github/                    # CI/CD workflows
├── Report/                     # Presentation materials
├── build.gradle                # Gradle configuration
├── Dockerfile                  # Docker container
├── docker-compose.yml          # Docker orchestration
└── README.md                   # This file
```

---

## 🚀 Production Features

### 🌐 REST API Server

Deploy as a microservice with comprehensive HTTP endpoints:

```bash
# Start API server (port 8080)
java -cp build/libs/PolyLearn.jar ApiServer

# Or use Docker
docker-compose up -d
```

**API Endpoints:**

- `POST /api/train` - Train new models from uploaded datasets
- `POST /api/predict/{modelId}` - Single sample prediction
- `POST /api/predict-batch/{modelId}` - Bulk CSV predictions
- `GET /api/models` - List all available models
- `GET /api/models/{modelId}` - Get model details
- `DELETE /api/models/{modelId}` - Delete a model
- `GET /health` - Service health check
- `GET /metrics` - Performance metrics

### 💾 Model Persistence

Save and load trained models with complete reproducibility:

```bash
# Interactive CLI - Post-training menu
[3] Save model → Enter model ID → Saved to artifacts/models/

# Load and predict
[4] Load model → Select from list → Interactive predictions

# Command-line usage
java -cp build/libs/PolyLearn.jar ModelSerializer load my-model
java -cp build/libs/PolyLearn.jar ModelSerializer predict my-model "1.5,2.3"
```

**Model files include:** Weights, biases, normalization parameters, feature expansion config, class labels

### 📦 Batch Processing

High-performance CSV processing with error tracking:

```bash
# Interactive CLI
[5] Batch predict → Select model → Provide CSV paths

# Command-line batch processing
java -cp build/libs/PolyLearn.jar BatchPredictor \
  --model artifacts/models/my-model.json \
  --input unlabeled_data.csv \
  --output predictions.csv \
  --confidence

# Output includes: predictions, confidence scores, error tracking
```

**Features:** Stream processing, error logging, confidence scores, progress tracking

### 🐳 Docker Deployment

Production-ready containerization:

```bash
# Quick start
docker-compose up -d

# Access API
curl http://localhost:8080/health

# Custom deployment
docker build -t polylearn:latest .
docker run -d -p 8080:8080 \
  -v $(pwd)/artifacts:/app/artifacts \
  -v $(pwd)/data:/app/data \
  polylearn:latest
```

**Includes:** Health checks, volume mounts, environment configuration, graceful shutdown

---

## 🧪 Testing & CI/CD

```bash
# Run test suite
gradle test

# View coverage reports
gradle test --info

# Continuous Integration
# GitHub Actions automatically runs tests on push/PR
```

**Test Coverage:**

- ✅ Dataset loading and validation
- ✅ Normalization strategies
- ✅ Perceptron training and prediction
- ✅ Model serialization/deserialization
- ✅ Run logging and artifact generation

---

## 🤝 Contributing

Contributions are welcome! Please feel free to submit a Pull Request. For major changes:

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

**Development Setup:**

```bash
git clone https://github.com/KushalLimbasiya/PolyLearn.git
cd PolyLearn
gradle build
gradle test
```

---

## 📊 Project Stats

- **Source Files:** 16 Java classes + 5 test classes
- **Test Coverage:** Full JUnit 5 suite with CI/CD automation
- **Build System:** Gradle with fat JAR packaging
- **Deployment:** Docker + Docker Compose ready
- **API Endpoints:** 8 REST endpoints (train, predict, batch, models, health, metrics)
- **Code Quality:** Clean architecture, SOLID principles
- **Features:** Interactive CLI, Model Persistence, Batch Processing, REST API

---

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

---

## 🙏 Acknowledgments

- Inspired by classic perceptron algorithms and modern MLOps practices
- Built with Java, Gradle, Javalin, and Docker
- Thanks to all contributors and users

---

## 📸 Screenshots

### Interactive CLI Experience

| Welcome & Dataset Menu                    | Synthetic Dataset Wizard                            |
| :---------------------------------------- | :-------------------------------------------------- |
| ![CLI start screen](Report/algoatlas.png) | ![Synthetic generator flow](Report/databasegen.png) |

### Analysis & Results

| Data Validation & Preprocessing            | Training Metrics & Confusion Matrix   |
| :----------------------------------------- | :------------------------------------ |
| ![Dataset validation](Report/datasnap.png) | ![Perceptron report](Report/algo.png) |

---

## ⭐ Star This Repository

If you find PolyLearn useful, please consider giving it a star! ⭐

It helps others discover the project and motivates continued development.

**[⭐ Star on GitHub](https://github.com/KushalLimbasiya/PolyLearn)**

---

## 📬 Contact & Support

- **Issues:** [GitHub Issues](https://github.com/KushalLimbasiya/PolyLearn/issues)
- **Discussions:** [GitHub Discussions](https://github.com/KushalLimbasiya/PolyLearn/discussions)
- **Questions:** Open an issue for help with setup, features, or deployment

---

<div align="center">

**Made with ❤️ for the ML community**

[⬆ Back to Top](#polylearn)

</div>
