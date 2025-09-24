# Browseruse App

Python-based browser automation service using the browser-use library with gRPC integration.

## Gradle Python Environment Management

This module uses the Gradle Python plugin to manage a Python virtual environment and dependencies.

### Environment Setup

```bash
# Setup Python virtual environment and install dependencies
./gradlew :services:browseruse:app:setupPythonEnv

# Install/update Python dependencies from requirements.txt
./gradlew :services:browseruse:app:installRequirements
```

### Protocol Buffer Generation

```bash
# Generate Python gRPC stubs from proto files
./gradlew :services:browseruse:app:generatePythonGrpc

# Copy Protocol Buffer stubs from API and shared modules to src/main/python
./gradlew :services:browseruse:app:copyProtoPythonStubs
```

### Build Tasks

```bash
# Build Python stubs (does not setup venv - run setupPythonEnv manually if needed)
./gradlew :services:browseruse:app:build

# Clean Python build artifacts and generated stubs
./gradlew :services:browseruse:app:clean
```

### Development Tasks

```bash
# Run Python tests using the virtual environment
./gradlew :services:browseruse:app:pythonTest

# Run main.py using the virtual environment
./gradlew :services:browseruse:app:runMain
```

## Task Dependencies

The Gradle tasks have the following dependency relationships:

- `setupPythonEnv` � depends on `installRequirements`
- `installRequirements` � installs from `requirements.txt` using pip
- `generatePythonGrpc` � depends on `setupPythonEnv`
- `copyProtoPythonStubs` � depends on API proto generation + `generatePythonGrpc`
- `build` � depends on `copyProtoPythonStubs` (venv setup removed for manual control)
- `runMain` � depends on `setupPythonEnv` + `copyProtoPythonStubs`
- `pythonTest` � depends on `setupPythonEnv`

## Virtual Environment Location

The Python virtual environment is created at:
```
services/browseruse/app/venv/
```

To activate manually:
```bash
cd services/browseruse/app
source venv/bin/activate
python src/main/python/main.py
```

## Configuration

The service loads configuration from:
- **Development**: `src/main/resources/browseragent_config.json`
- **Docker**: `/app/browseruse/resources/browseragent_config.json`

## Dependencies

Core Python dependencies in `requirements.txt`:
- `browser-use==0.7.7` - Browser automation library
- `grpcio==1.74.0` - gRPC framework
- `grpcio-tools==1.74.0` - Protocol Buffer compilation tools
- `grpcio-reflection==1.74.0` - gRPC reflection support
- `protobuf==6.32.1` - Protocol Buffer runtime
- `requests>=2.32.3` - HTTP client for Slack integration
- `Pillow==11.3.0` - Image processing for screenshots

## Protocol Buffer Integration

The service uses generated Python stubs from:
- `../api/src/main/proto/metisloop/services/browseruse/api/` - Service API definitions
- `../../../shared/lib/src/main/proto/` - Shared type definitions

Generated stubs are copied to `src/main/python/` with proper `__init__.py` files for Python package structure.

## Service Architecture

- **gRPC Server**: Runs on port 8110 (configurable)
- **Agent Management**: Create, run, and stop browser automation agents
- **Asset Storage**: Screenshots saved to project root `assets/` directory
- **Slack Integration**: Startup notifications and error alerts
- **Logging**: Comprehensive logging with gRPC method interception