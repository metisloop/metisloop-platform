# Runtime environment with PostgreSQL and services
FROM debian:12-slim

# Essential environment variables for Docker browser automation
ENV TZ=UTC \
    LANGUAGE=en_US:en \
    LC_ALL=C.UTF-8 \
    LANG=C.UTF-8 \
    DEBIAN_FRONTEND=noninteractive \
    APT_KEY_DONT_WARN_ON_DANGEROUS_USAGE=1 \
    PYTHONIOENCODING=UTF-8 \
    PYTHONUNBUFFERED=1 \
    PIP_DISABLE_PIP_VERSION_CHECK=1 \
    IN_DOCKER=True

# User config for browser automation
ENV BROWSERUSE_USER="browseruse" \
    DEFAULT_PUID=911 \
    DEFAULT_PGID=911

# Paths
ENV CODE_DIR=/app \
    DATA_DIR=/data

# Build shell config for better error handling
SHELL ["/bin/bash", "-o", "pipefail", "-o", "errexit", "-o", "errtrace", "-o", "nounset", "-c"]

# Force apt to leave downloaded binaries in /var/cache/apt (massively speeds up Docker builds)
RUN echo 'Binary::apt::APT::Keep-Downloaded-Packages "1";' > /etc/apt/apt.conf.d/99keep-cache \
    && echo 'APT::Install-Recommends "0";' > /etc/apt/apt.conf.d/99no-intall-recommends \
    && echo 'APT::Install-Suggests "0";' > /etc/apt/apt.conf.d/99no-intall-suggests \
    && rm -f /etc/apt/apt.conf.d/docker-clean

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
    curl \
    unzip \
    # Enhanced font packages for better browser compatibility
    fonts-liberation \
    fonts-unifont \
    fonts-dejavu-core \
    fonts-freefont-ttf \
    fonts-noto-core \
    fontconfig \
    # Core browser dependencies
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
    # Additional dependencies for browser stability
    libdrm2 \
    libxrandr2 \
    libxkbcommon0 \
    libegl1 \
    libgl1 \
    && rm -rf /var/lib/apt/lists/*

# Create non-privileged user for browseruse and chrome
RUN echo "[*] Setting up $BROWSERUSE_USER user uid=${DEFAULT_PUID}..." \
    && groupadd --system $BROWSERUSE_USER \
    && useradd --system --create-home --gid $BROWSERUSE_USER --groups audio,video $BROWSERUSE_USER \
    && usermod -u "$DEFAULT_PUID" "$BROWSERUSE_USER" \
    && groupmod -g "$DEFAULT_PGID" "$BROWSERUSE_USER" \
    && mkdir -p /data \
    && mkdir -p /home/$BROWSERUSE_USER/.config \
    && chown -R $BROWSERUSE_USER:$BROWSERUSE_USER /home/$BROWSERUSE_USER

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

# Set up browser user directories and permissions with enhanced browser setup
RUN mkdir -p "/home/${BROWSERUSE_USER}/.config/chromium/Crash Reports/pending/" \
    && mkdir -p "$DATA_DIR/profiles/default" \
    && mkdir -p "/assets" \
    && mkdir -p "/tmp/.X11-unix" \
    && chmod 1777 "/tmp/.X11-unix" \
    && chown -R "$BROWSERUSE_USER:$BROWSERUSE_USER" "/home/${BROWSERUSE_USER}/.config" \
    && chown -R "$BROWSERUSE_USER:$BROWSERUSE_USER" "$DATA_DIR" \
    && chown -R "$BROWSERUSE_USER:$BROWSERUSE_USER" "/assets" \
    && ln -s /usr/bin/chromium /usr/bin/chromium-browser \
    && ln -s /usr/bin/chromium /app/chromium-browser \
    && chown -R "$BROWSERUSE_USER:$BROWSERUSE_USER" "/app/browseruse" \
    && chown -R "$BROWSERUSE_USER:$BROWSERUSE_USER" "/app/browseruse-venv"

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
    echo '# Set up virtual display and browser environment with enhanced configuration' >> /app/start.sh && \
    echo 'export DISPLAY=:99' >> /app/start.sh && \
    echo 'export CHROME_BIN=/usr/bin/chromium' >> /app/start.sh && \
    echo 'export CHROMIUM_FLAGS="--no-sandbox --disable-dev-shm-usage --disable-gpu --disable-web-security --disable-features=VizDisplayCompositor --disable-extensions --no-first-run --disable-default-apps --disable-translate --disable-background-timer-throttling --disable-backgrounding-occluded-windows --disable-renderer-backgrounding --disable-field-trial-config --disable-ipc-flooding-protection"' >> /app/start.sh && \
    echo 'Xvfb :99 -screen 0 1920x1080x24 -ac +extension GLX +render -noreset > /dev/null 2>&1 &' >> /app/start.sh && \
    echo 'sleep 3' >> /app/start.sh && \
    echo '# Run browseruse service as non-root user with environment variables' >> /app/start.sh && \
    echo 'sudo -u $BROWSERUSE_USER env \' >> /app/start.sh && \
    echo '  DISPLAY=:99 \' >> /app/start.sh && \
    echo '  CHROME_BIN=/usr/bin/chromium \' >> /app/start.sh && \
    echo '  CHROMIUM_FLAGS="--no-sandbox --disable-dev-shm-usage --disable-gpu --disable-web-security --disable-features=VizDisplayCompositor --disable-extensions --no-first-run --disable-default-apps --disable-translate --disable-background-timer-throttling --disable-backgrounding-occluded-windows --disable-renderer-backgrounding --disable-field-trial-config --disable-ipc-flooding-protection" \' >> /app/start.sh && \
    echo '  GROQ_API_KEY="$GROQ_API_KEY" \' >> /app/start.sh && \
    echo '  OPENAI_API_KEY="$OPENAI_API_KEY" \' >> /app/start.sh && \
    echo '  SLACK_WEBHOOK_NOTIFICATIONS="$SLACK_WEBHOOK_NOTIFICATIONS" \' >> /app/start.sh && \
    echo '  SLACK_WEBHOOK_ALERTS="$SLACK_WEBHOOK_ALERTS" \' >> /app/start.sh && \
    echo '  BROWSER_AGENT_GCS_BUCKET="$BROWSER_AGENT_GCS_BUCKET" \' >> /app/start.sh && \
    echo '  bash -c "cd /app/browseruse && /app/browseruse-venv/bin/python /app/browseruse/main.py" \' >> /app/start.sh && \
    echo '  2>&1 | tee /var/log/browseruse.log &' >> /app/start.sh && \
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
EXPOSE 8080

# Add volume for browser data persistence
VOLUME "$DATA_DIR"

# Health check - check if both gRPC servers are listening
HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=3 \
    CMD (netstat -ln | grep :8080 && netstat -ln | grep :8110) || exit 1

# Start the application
CMD ["/app/start.sh"]