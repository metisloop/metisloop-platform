# Runtime environment with PostgreSQL and services
FROM eclipse-temurin:21-jre

# Install PostgreSQL 17, Python 3.11+, and required packages
RUN apt-get update && apt-get install -y \
    wget \
    ca-certificates \
    gnupg \
    lsb-release \
    sudo \
    procps \
    net-tools \
    python3 \
    python3-pip \
    python3-venv \
    python3-dev \
    build-essential \
    chromium \
    chromium-driver \
    xvfb \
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

# Create app directory and copy orchestrator JAR
WORKDIR /app
COPY orchestrator/build/libs/orchestrator-all.jar ./orchestrator.jar

# Copy configuration files
COPY services/persona/app/src/main/resources/persona_config.json ./
COPY services/flow/app/src/main/resources/flow_config.json ./
COPY services/model/app/src/main/resources/model_config.json ./
COPY services/scenario/app/src/main/resources/scenario_config.json ./
COPY services/browser-use/app/src/main/resources/browseruse_config.json ./browser-use/resources/browseruse_config.json
COPY gateways/metis/app/src/main/resources/metis_config.json ./
COPY shared/lib/src/main/resources/service_config.json ./

# Copy browser-use Python service files
COPY services/browser-use/app/requirements.txt ./browser-use/
COPY services/browser-use/app/src/main/python/ ./browser-use/

# Create resources directory for browser-use config
RUN mkdir -p /app/browser-use/resources

# Setup Python virtual environment for browser-use service
RUN python3 -m venv /app/browser-use-venv && \
    /app/browser-use-venv/bin/pip install --upgrade pip && \
    /app/browser-use-venv/bin/pip install --no-cache-dir --prefer-binary -r /app/browser-use/requirements.txt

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
    echo 'sleep 5' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Set database connection environment variables' >> /app/start.sh && \
    echo 'export JDBC_URL="jdbc:postgresql://localhost:5432/metisloop"' >> /app/start.sh && \
    echo 'export JDBC_USER="metisloop"' >> /app/start.sh && \
    echo 'export JDBC_PASSWORD="metisloop"' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start browser-use Python service in background' >> /app/start.sh && \
    echo 'echo "Starting browser-use service..."' >> /app/start.sh && \
    echo 'cd /app/browser-use' >> /app/start.sh && \
    echo '/app/browser-use-venv/bin/python main.py 2>&1 | tee /var/log/browser-use.log &' >> /app/start.sh && \
    echo 'BROWSER_USE_PID=$!' >> /app/start.sh && \
    echo 'echo "Browser-use service started with PID: $BROWSER_USE_PID"' >> /app/start.sh && \
    echo 'cd /app' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Wait a moment for browser-use service to initialize' >> /app/start.sh && \
    echo 'sleep 3' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start orchestrator (runs all services in single JVM)' >> /app/start.sh && \
    echo 'echo "Starting MetisLoop Platform Orchestrator..."' >> /app/start.sh && \
    echo 'exec java -XX:+UseParallelGC -Xmx512m -Xms512m -Xlog:gc=info -jar orchestrator.jar' >> /app/start.sh && \
    chmod +x /app/start.sh

# Expose ports for services
EXPOSE 8080 8110

# Health check - check if both gRPC servers are listening
HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=3 \
    CMD (netstat -ln | grep :8080 && netstat -ln | grep :8110) || exit 1

# Start the application
CMD ["/app/start.sh"]