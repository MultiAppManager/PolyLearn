@echo off
REM PolyLearn API Test Script
REM Tests all REST endpoints with sample data

echo ====================================
echo   PolyLearn REST API Test Suite
echo ====================================
echo.

REM Start the API server in background
echo [1/9] Starting API server...
start /B java -cp build\libs\PolyLearn.jar ApiServer > api-server.log 2>&1

REM Wait for server to start
timeout /t 3 /nobreak >nul

echo [2/9] Testing health endpoint...
curl -s http://localhost:8080/health
echo.

echo.
echo [3/9] Listing available models...
curl -s http://localhost:8080/api/models
echo.

echo.
echo [4/9] Training a new model...
curl -s -X POST http://localhost:8080/api/train ^
  -H "Content-Type: application/json" ^
  -d "{\"modelId\":\"test-model-1\",\"datasetPath\":\"lineClass0.txt\",\"datasetLabel\":\"Test Dataset\",\"learningRate\":0.01,\"maxEpochs\":100,\"normalization\":\"Z_SCORE\",\"expansion\":\"NONE\"}"
echo.

echo.
echo [5/9] Waiting for training to complete...
timeout /t 2 /nobreak >nul

echo [6/9] Getting model details...
curl -s http://localhost:8080/api/models/test-model-1
echo.

echo.
echo [7/9] Making a prediction...
curl -s -X POST http://localhost:8080/api/predict/test-model-1 ^
  -H "Content-Type: application/json" ^
  -d "{\"features\":[1.0, 2.0]}"
echo.

echo.
echo [8/9] API Documentation...
curl -s http://localhost:8080/api/docs
echo.

echo.
echo [9/9] Stopping API server...
taskkill /F /FI "WINDOWTITLE eq ApiServer*" >nul 2>&1
timeout /t 1 /nobreak >nul

echo.
echo ====================================
echo   All tests completed!
echo ====================================
