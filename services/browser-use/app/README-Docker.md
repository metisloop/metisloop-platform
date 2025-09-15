# Docker Setup for Browser-Use Service

This directory contains a Dockerfile for running the browser-use service as a standalone container.

## Quick Start

From the project root directory:

```bash
# Build the Docker image
docker build -f services/browser-use/app/Dockerfile -t browser-use-service .

# Run the container (production)
docker run -d \
  --name browser-use \
  -p 8090:8090 \
  -e OPENAI_API_KEY=your_openai_key \
  -e ANTHROPIC_API_KEY=your_anthropic_key \
  -e GROQ_API_KEY=your_groq_key \
  -e OPENROUTER_API_KEY=your_openrouter_key \
  browser-use-service
```

## Development Mode

For development, mount your local files so you can edit without rebuilding:

```bash
# Run with mounted .env and Python source files
docker run -d \
  --name browser-use-dev \
  -p 8090:8090 \
  -v $(pwd)/services/browser-use/app/.env:/app/.env \
  -v $(pwd)/services/browser-use/app/src/main/python:/app/src/main/python \
  browser-use-service

# Or using absolute paths
docker run -d \
  --name browser-use-dev \
  -p 8090:8090 \
  -v /Users/daniel/IdeaProjects/metisloop-platform/services/browser-use/app/.env:/app/.env \
  -v /Users/daniel/IdeaProjects/metisloop-platform/services/browser-use/app/src/main/python:/app/src/main/python \
  browser-use-service
```

Now you can:
- Edit your `.env` file and restart the container to pick up changes
- Edit Python files and restart the container (no rebuild needed)
- Generated protobuf stubs are preserved from the build stage

## Environment Variables

The service requires API keys for various AI providers:

- `OPENAI_API_KEY` - OpenAI API key
- `ANTHROPIC_API_KEY` - Anthropic API key  
- `GROQ_API_KEY` - Groq API key
- `OPENROUTER_API_KEY` - OpenRouter API key
- `BROWSER_USE_CLOUD_SYNC` - Set to "False" to disable cloud sync (default: False)
- `ANONYMIZED_TELEMETRY` - Set to "False" to disable telemetry (default: False)

## Using Environment File

You can also use an environment file:

```bash
# Create a .env file with your keys
cat > browser-use.env << EOF
OPENAI_API_KEY=your_openai_key
ANTHROPIC_API_KEY=your_anthropic_key
GROQ_API_KEY=your_groq_key
OPENROUTER_API_KEY=your_openrouter_key
BROWSER_USE_CLOUD_SYNC=False
ANONYMIZED_TELEMETRY=False
EOF

# Run with environment file
docker run -d \
  --name browser-use \
  -p 8090:8090 \
  --env-file browser-use.env \
  browser-use-service
```

## Service Details

- **Port**: 8090 (gRPC)
- **Protocol**: gRPC with reflection enabled
- **Health Check**: Built-in health check every 30 seconds
- **Browser**: Uses Chromium for web automation

## Testing the Service

You can test the service using grpcurl:

```bash
# List available services
grpcurl -plaintext localhost:8090 list

# List methods for AgentService
grpcurl -plaintext localhost:8090 list metisloop.services.browseruse.api.AgentService
```

## Development

To rebuild after code changes:

```bash
docker build -f services/browser-use/app/Dockerfile -t browser-use-service .
```

The Dockerfile uses a multi-stage build:
1. **Build stage**: Uses Gradle to generate Python gRPC stubs from protobuf definitions
2. **Runtime stage**: Creates a minimal Python 3.11 image with the service and dependencies