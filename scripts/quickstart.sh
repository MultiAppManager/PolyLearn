#!/bin/bash
# PolyLearn Quick Start Script

set -e

echo "╔═══════════════════════════════════════╗"
echo "║   PolyLearn Production Setup          ║"
echo "╚═══════════════════════════════════════╝"
echo ""

# Check prerequisites
if ! command -v java &> /dev/null; then
    echo "❌ Java 17+ is required. Please install from https://adoptium.net/"
    exit 1
fi

if ! command -v gradle &> /dev/null; then
    echo "⚠️  Gradle not found. Using wrapper..."
    if [ ! -f "gradlew" ]; then
        echo "❌ Gradle wrapper not found. Please install Gradle or generate wrapper."
        exit 1
    fi
    GRADLE_CMD="./gradlew"
else
    GRADLE_CMD="gradle"
fi

# Build project
echo "📦 Building PolyLearn..."
$GRADLE_CMD build

if [ $? -ne 0 ]; then
    echo "❌ Build failed. Check errors above."
    exit 1
fi

echo "✅ Build successful!"
echo ""

# Menu
PS3="Select mode: "
options=("Interactive CLI" "REST API Server" "Batch Prediction" "Run Tests" "Docker Build" "Exit")
select opt in "${options[@]}"
do
    case $opt in
        "Interactive CLI")
            echo "🚀 Starting interactive CLI..."
            java -cp build/libs/PolyLearn.jar Main
            break
            ;;
        "REST API Server")
            echo "🌐 Starting REST API server on port 8080..."
            echo "📖 API docs: http://localhost:8080/api/docs"
            java -cp build/libs/PolyLearn.jar ApiServer
            break
            ;;
        "Batch Prediction")
            read -p "Model ID: " model_id
            read -p "Input CSV: " input_file
            read -p "Output CSV: " output_file
            echo "⚙️  Running batch prediction..."
            java -cp build/libs/PolyLearn.jar BatchPredictor "$model_id" "$input_file" "$output_file"
            break
            ;;
        "Run Tests")
            echo "🧪 Running test suite..."
            $GRADLE_CMD test
            break
            ;;
        "Docker Build")
            if ! command -v docker &> /dev/null; then
                echo "❌ Docker not found. Please install Docker first."
                exit 1
            fi
            echo "🐳 Building Docker image..."
            docker build -t polylearn:latest .
            echo "✅ Docker image built: polylearn:latest"
            echo ""
            echo "To run:"
            echo "  docker run -d -p 8080:8080 polylearn:latest"
            break
            ;;
        "Exit")
            exit 0
            ;;
        *) echo "Invalid option $REPLY";;
    esac
done
