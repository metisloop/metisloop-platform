# Runtime environment with PostgreSQL and services
FROM eclipse-temurin:21-jre

# Install PostgreSQL 17 and required packages
RUN apt-get update && apt-get install -y \
    wget \
    ca-certificates \
    gnupg \
    lsb-release \
    sudo \
    procps \
    net-tools \
    && wget --quiet -O - https://www.postgresql.org/media/keys/ACCC4CF8.asc | gpg --dearmor -o /usr/share/keyrings/postgresql-keyring.gpg \
    && echo "deb [signed-by=/usr/share/keyrings/postgresql-keyring.gpg] http://apt.postgresql.org/pub/repos/apt/ $(lsb_release -cs)-pgdg main" > /etc/apt/sources.list.d/pgdg.list \
    && apt-get update \
    && apt-get install -y postgresql-17 postgresql-contrib-17 \
    && rm -rf /var/lib/apt/lists/*

# Set up PostgreSQL
USER postgres
RUN service postgresql start && \
    createdb metisloop && \
    psql -c "CREATE USER metisloop WITH PASSWORD 'metisloop';" && \
    psql -c "GRANT ALL PRIVILEGES ON DATABASE metisloop TO metisloop;" && \
    service postgresql stop

# Switch back to root to set up application
USER root

# Create app directory and copy pre-built JAR files
WORKDIR /app
COPY services/persona/app/build/libs/app-all.jar ./persona-service.jar
COPY services/flow/app/build/libs/app-all.jar ./flow-service.jar
COPY services/model/app/build/libs/app-all.jar ./model-service.jar
COPY services/scenario/app/build/libs/app-all.jar ./scenario-service.jar
COPY gateways/metis/app/build/libs/app-all.jar ./metis-gateway.jar

# Copy configuration files
COPY services/persona/app/src/main/resources/persona_config.json ./
COPY services/flow/app/src/main/resources/flow_config.json ./
COPY services/model/app/src/main/resources/model_config.json ./
COPY services/scenario/app/src/main/resources/scenario_config.json ./
COPY gateways/metis/app/src/main/resources/metis_config.json ./
COPY shared/lib/src/main/resources/service_config.json ./

# Create startup script
RUN echo '#!/bin/bash' > /app/start.sh && \
    echo 'set -e' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo 'echo "Starting PostgreSQL..."' >> /app/start.sh && \
    echo 'service postgresql start' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Wait for PostgreSQL to be ready' >> /app/start.sh && \
    echo 'until sudo -u postgres psql -c "\\q"; do' >> /app/start.sh && \
    echo '    echo "Waiting for PostgreSQL to be ready..."' >> /app/start.sh && \
    echo '    sleep 2' >> /app/start.sh && \
    echo 'done' >> /app/start.sh && \
    echo 'echo "PostgreSQL is ready!"' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Give PostgreSQL a moment to fully initialize' >> /app/start.sh && \
    echo 'sleep 10' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Set database connection environment variables' >> /app/start.sh && \
    echo 'export JDBC_URL="jdbc:postgresql://localhost:5432/metisloop"' >> /app/start.sh && \
    echo 'export JDBC_USER="metisloop"' >> /app/start.sh && \
    echo 'export JDBC_PASSWORD="metisloop"' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start Model service in background (first)' >> /app/start.sh && \
    echo 'echo "Starting Model service..."' >> /app/start.sh && \
    echo 'java -Xlog:gc=info -jar model-service.jar &' >> /app/start.sh && \
    echo 'MODEL_PID=$!' >> /app/start.sh && \
    echo 'sleep 10' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start Flow service in background' >> /app/start.sh && \
    echo 'echo "Starting Flow service..."' >> /app/start.sh && \
    echo 'java -Xlog:gc=info -jar flow-service.jar &' >> /app/start.sh && \
    echo 'FLOW_PID=$!' >> /app/start.sh && \
    echo 'sleep 10' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start Scenario service in background' >> /app/start.sh && \
    echo 'echo "Starting Scenario service..."' >> /app/start.sh && \
    echo 'java -Xlog:gc=info -jar scenario-service.jar &' >> /app/start.sh && \
    echo 'SCENARIO_PID=$!' >> /app/start.sh && \
    echo 'sleep 10' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start Persona service in background' >> /app/start.sh && \
    echo 'echo "Starting Persona service..."' >> /app/start.sh && \
    echo 'java -Xlog:gc=info -jar persona-service.jar &' >> /app/start.sh && \
    echo 'PERSONA_PID=$!' >> /app/start.sh && \
    echo 'sleep 10' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start Metis gateway in foreground (Cloud Run needs one foreground process)' >> /app/start.sh && \
    echo 'echo "Starting Metis gateway..."' >> /app/start.sh && \
    echo 'exec java -Xlog:gc=info -jar metis-gateway.jar' >> /app/start.sh && \
    chmod +x /app/start.sh

# Expose port 8080 for Cloud Run
EXPOSE 8080

# Health check - check if gRPC server is listening
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD netstat -ln | grep :8080 || exit 1

# Start the application
CMD ["/app/start.sh"]