# Browser-Use Adapter

This adapter integrates a Python-based browser automation agent using the browser-use library with bidirectional gRPC communication to the MetisLoop platform.

## Python Environment Setup

The adapter uses Gradle to automatically manage a conda-based Python environment with all dependencies.

```bash
# Build and setup Python environment with dependencies
./gradlew :services:browser-use:app:build

# Or just setup the Python environment
./gradlew :services:browser-use:app:setupPythonEnv
```

## Running the Application

### Using Gradle (Recommended)

```bash
# Run main.py using the virtual environment
./gradlew :services:browser-use:app:runMain
```

### Using the venv directly

```bash
# Activate the virtual environment
cd services/browser-use
source venv/bin/activate

# Run the main application
python app/src/main/python/main.py
```

## Development Tasks

```bash
# Install/update Python dependencies
./gradlew :services:browser-use:app:installRequirements

# Run Python tests
./gradlew :services:browser-use:app:pythonTest

# Update dependencies (manual script)
./services/browser-use/updateDependencies.sh
```

## IntelliJ Configuration

To configure IntelliJ for Python development:

1. **File → Project Structure** → **Modules** → Select `browser-use.app`
2. Set **Module SDK** to: `/path/to/project/services/browser-use/venv/MacOSX/Miniconda3-py312_24.9.2-0/envs/python-3.11/bin/python`

Or click the Python interpreter widget in the status bar and add the venv interpreter.

## Architecture

The adapter communicates with the MetisLoop platform via gRPC, providing browser automation capabilities through structured step-by-step execution with screenshot capture.