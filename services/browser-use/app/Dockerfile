# Multi-stage build for browser-use service
FROM gradle:8.5-jdk21 AS builder

# Copy the entire project structure needed for build
WORKDIR /app
COPY . .

# Build the project and generate Python stubs
RUN ./gradlew services:browser-use:app:build

# Runtime stage
FROM python:3.11-slim

# Install system dependencies needed for browser-use
RUN apt-get update && apt-get install -y \
    wget \
    gnupg \
    ca-certificates \
    chromium \
    && rm -rf /var/lib/apt/lists/*

# Set environment variables for Chromium
ENV CHROME_BIN=/usr/bin/chromium
ENV CHROME_PATH=/usr/bin/chromium

# Set working directory
WORKDIR /app

# Copy Python requirements and install dependencies
COPY services/browser-use/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Copy Python source code from the builder stage (can be overridden with volume mount)
COPY --from=builder /app/services/browser-use/app/src/main/python/ ./src/main/python/

# Create .env placeholder (will be overridden with volume mount in development)
RUN touch .env

# Set Python path to include our source directory
ENV PYTHONPATH=/app/src/main/python

# Expose the gRPC port
EXPOSE 8090

# Health check for the gRPC service
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD python -c "import grpc; import sys; \
    try: \
        channel = grpc.insecure_channel('localhost:8090'); \
        grpc.channel_ready_future(channel).result(timeout=5); \
        sys.exit(0) \
    except: \
        sys.exit(1)"

# Run the gRPC service
CMD ["python", "src/main/python/main.py"]