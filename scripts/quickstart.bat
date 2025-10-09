@echo off
REM PolyLearn Quick Start Script for Windows

echo ========================================
echo    PolyLearn Production Setup
echo ========================================
echo.

REM Check Java
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Java 17+ is required. Please install from https://adoptium.net/
    exit /b 1
)

REM Check Gradle
where gradle >nul 2>&1
if %errorlevel% neq 0 (
    echo [WARNING] Gradle not found. Using wrapper...
    if not exist gradlew.bat (
        echo [ERROR] Gradle wrapper not found. Please install Gradle.
        exit /b 1
    )
    set GRADLE_CMD=gradlew.bat
) else (
    set GRADLE_CMD=gradle
)

REM Build project
echo [BUILD] Building PolyLearn...
call %GRADLE_CMD% build

if %errorlevel% neq 0 (
    echo [ERROR] Build failed. Check errors above.
    exit /b 1
)

echo [SUCCESS] Build successful!
echo.

:menu
echo Select mode:
echo   1) Interactive CLI
echo   2) REST API Server
echo   3) Batch Prediction
echo   4) Run Tests
echo   5) Docker Build
echo   6) Exit
echo.
set /p choice="Enter choice (1-6): "

if "%choice%"=="1" goto cli
if "%choice%"=="2" goto api
if "%choice%"=="3" goto batch
if "%choice%"=="4" goto test
if "%choice%"=="5" goto docker
if "%choice%"=="6" goto end

echo Invalid choice. Try again.
goto menu

:cli
echo [START] Starting interactive CLI...
java -cp build\libs\PolyLearn.jar Main
goto end

:api
echo [START] Starting REST API server on port 8080...
echo [INFO] API docs: http://localhost:8080/api/docs
java -cp build\libs\PolyLearn.jar ApiServer
goto end

:batch
set /p model_id="Model ID: "
set /p input_file="Input CSV: "
set /p output_file="Output CSV: "
echo [RUN] Running batch prediction...
java -cp build\libs\PolyLearn.jar BatchPredictor "%model_id%" "%input_file%" "%output_file%"
goto end

:test
echo [TEST] Running test suite...
call %GRADLE_CMD% test
goto end

:docker
where docker >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Docker not found. Please install Docker first.
    exit /b 1
)
echo [BUILD] Building Docker image...
docker build -t polylearn:latest .
echo [SUCCESS] Docker image built: polylearn:latest
echo.
echo To run:
echo   docker run -d -p 8080:8080 polylearn:latest
goto end

:end
pause
