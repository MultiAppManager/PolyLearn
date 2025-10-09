@echo off
REM PolyLearn Build Helper
REM This script helps you build PolyLearn with or without Gradle

echo ========================================
echo    PolyLearn Build Helper
echo ========================================
echo.

REM Check if Gradle is installed
where gradle >nul 2>&1
if %errorlevel% equ 0 (
    echo [OK] Gradle is installed
    goto build_gradle
) else (
    echo [WARNING] Gradle not found
    goto no_gradle
)

:no_gradle
echo.
echo Gradle is not installed. Choose an option:
echo   1) Install Gradle with Chocolatey (Recommended)
echo   2) Build with javac (CLI only, no API)
echo   3) Exit
echo.
set /p choice="Enter choice (1-3): "

if "%choice%"=="1" goto install_gradle
if "%choice%"=="2" goto build_javac
if "%choice%"=="3" goto end

echo Invalid choice
goto no_gradle

:install_gradle
echo.
echo Installing Gradle with Chocolatey...
echo.
where choco >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Chocolatey not found.
    echo.
    echo Please install Chocolatey first:
    echo   https://chocolatey.org/install
    echo.
    echo Or install Gradle manually:
    echo   https://gradle.org/releases/
    pause
    goto end
)

echo Running: choco install gradle -y
choco install gradle -y

if %errorlevel% neq 0 (
    echo [ERROR] Gradle installation failed
    pause
    goto end
)

echo.
echo [SUCCESS] Gradle installed! Restart this script to build.
pause
goto end

:build_javac
echo.
echo [BUILD] Compiling with javac (CLI only)...
echo.

if not exist bin mkdir bin

javac -d bin src\*.java

if %errorlevel% neq 0 (
    echo [ERROR] Compilation failed
    pause
    goto end
)

echo.
echo [SUCCESS] Build complete!
echo.
echo To run the CLI:
echo   java -cp bin Main
echo.
echo Note: API Server and Batch Predictor require Gradle build.
pause
goto end

:build_gradle
echo.
echo [BUILD] Building with Gradle...
echo.

gradle build

if %errorlevel% neq 0 (
    echo [ERROR] Gradle build failed
    pause
    goto end
)

echo.
echo [SUCCESS] Build complete!
echo.
echo Available commands:
echo   CLI:            java -cp build\libs\PolyLearn.jar Main
echo   API Server:     java -cp build\libs\PolyLearn.jar ApiServer
echo   Batch Predict:  java -cp build\libs\PolyLearn.jar BatchPredictor
echo   Run Tests:      gradle test
echo   Docker Build:   docker build -t polylearn .
echo.
pause
goto end

:end
