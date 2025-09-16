# Runtime environment with PostgreSQL and services
FROM debian:12-slim

# Add Amazon Corretto repository for Java 21 and PostgreSQL repository
RUN apt-get update && apt-get install -y \
    wget \
    ca-certificates \
    gnupg \
    lsb-release \
    && wget -O - https://apt.corretto.aws/corretto.key | gpg --dearmor -o /usr/share/keyrings/corretto-keyring.gpg \
    && echo "deb [signed-by=/usr/share/keyrings/corretto-keyring.gpg] https://apt.corretto.aws stable main" | tee /etc/apt/sources.list.d/corretto.list \
    && wget --quiet -O - https://www.postgresql.org/media/keys/ACCC4CF8.asc | gpg --dearmor -o /usr/share/keyrings/postgresql-keyring.gpg \
    && echo "deb [signed-by=/usr/share/keyrings/postgresql-keyring.gpg] http://apt.postgresql.org/pub/repos/apt/ $(lsb_release -cs)-pgdg main" > /etc/apt/sources.list.d/pgdg.list \
    && apt-get update

# Install Java 21, PostgreSQL 17, Python 3.11+, Chromium and required packages
RUN apt-get install -y \
    java-21-amazon-corretto-jdk \
    postgresql-17 \
    postgresql-contrib-17 \
    sudo \
    procps \
    net-tools \
    python3 \
    python3-pip \
    python3-venv \
    python3-dev \
    build-essential \
    chromium \
    xvfb \
    xauth \
    dbus-x11 \
    curl \
    unzip \
    fonts-liberation \
    libnss3 \
    libxss1 \
    libasound2 \
    libatk1.0-0 \
    libatk-bridge2.0-0 \
    libgtk-3-0 \
    libx11-xcb1 \
    libxcb1 \
    libxcomposite1 \
    libxcursor1 \
    libxdamage1 \
    libxfixes3 \
    libxi6 \
    libxtst6 \
    libpangocairo-1.0-0 \
    libpango-1.0-0 \
    libgbm1 \
    libglib2.0-0 \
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
COPY services/browseruse/app/src/main/resources/browseruse_config.json ./browseruse/resources/browseruse_config.json
COPY gateways/metis/app/src/main/resources/metis_config.json ./
COPY shared/lib/src/main/resources/service_config.json ./

# Copy browseruse Python service files
COPY services/browseruse/app/requirements.txt ./browseruse/
COPY services/browseruse/app/src/main/python/ ./browseruse/

# Create resources directory for browseruse config
RUN mkdir -p /app/browseruse/resources

# Setup Python virtual environment for browseruse service
RUN python3 -m venv /app/browseruse-venv && \
    /app/browseruse-venv/bin/pip install --upgrade pip && \
    /app/browseruse-venv/bin/pip install --no-cache-dir --prefer-binary -r /app/browseruse/requirements.txt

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
    echo '# Start browseruse Python service in background' >> /app/start.sh && \
    echo 'echo "Starting browseruse service..."' >> /app/start.sh && \
    echo 'cd /app/browseruse' >> /app/start.sh && \
    echo '# Set up virtual display and browser environment' >> /app/start.sh && \
    echo 'service dbus start' >> /app/start.sh && \
    echo 'export DISPLAY=:99' >> /app/start.sh && \
    echo 'export CHROME_BIN=/usr/bin/chromium' >> /app/start.sh && \
    echo 'export CHROMIUM_FLAGS="--no-sandbox --disable-dev-shm-usage --disable-gpu"' >> /app/start.sh && \
    echo 'Xvfb :99 -screen 0 1920x1080x24 > /dev/null 2>&1 &' >> /app/start.sh && \
    echo 'sleep 2' >> /app/start.sh && \
    echo '/app/browseruse-venv/bin/python /app/browseruse/main.py 2>&1 | tee /var/log/browseruse.log &' >> /app/start.sh && \
    echo 'BROWSERUSE_PID=$!' >> /app/start.sh && \
    echo 'echo "Browseruse service started with PID: $BROWSERUSE_PID"' >> /app/start.sh && \
    echo 'cd /app' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Wait a moment for browseruse service to initialize' >> /app/start.sh && \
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