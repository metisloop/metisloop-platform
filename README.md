# metisloop-platform

## Docker Deployment

### Building and Running with Docker

To build and run the complete Metisloop platform using Docker:

1. **Build the application JARs:**
   ```bash
   ./gradlew shadowJar
   ```

2. **Build the Docker image:**
   ```bash
   docker build -t metisloop-platform .
   ```

3. **Run the container:**
   ```bash
   docker run -p 8080:8080 -e GROQ_API_KEY=xxx  OPENAI_API_KEY=sk-xxx metisloop-platform
   ```

4. **Access the services:**
   - Metis Gateway: `http://localhost:8080`
   - The Persona service runs internally on port 8085 and is accessible through the gateway

### Docker Container Details

The Docker container includes:
- PostgreSQL database server with `metisloop` database
- Persona Service (internal, port 8085)  
- Metis Gateway (external, port 8080)
- Automatic service orchestration and health checks

The container is optimized for Cloud Run deployment but can run locally for development and testing.

## About

Metisloop Backend Platform
