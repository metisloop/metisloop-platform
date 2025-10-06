# Browseruse Service Container - Chrome + Python gRPC Server
FROM debian:13-slim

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
    DEFAULT_PGID=911 \
    MIGRATIONS_DIR=/app/migrations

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

# Update package lists
RUN apt-get update && apt-get install -y \
    wget \
    ca-certificates \
    gnupg \
    lsb-release \
    && apt-get update

# Install Python 3.11+, Chromium and required packages
RUN apt-get install -y \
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
    fonts-liberation \
    fonts-unifont \
    fonts-dejavu-core \
    fonts-freefont-ttf \
    fonts-noto-core \
    fontconfig \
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

# Create app directory
WORKDIR /app

# Copy Python service files
COPY app/requirements.txt ./
COPY app/src/main/python/ ./browseruse/
COPY app/src/main/resources/browseragent_config.json ./browseruse/resources/

# Copy Alembic configuration
COPY app/alembic.ini /app/alembic.ini

# Copy database migrations directly from db module (Alembic format)
COPY db/src/main/resources/db/migration/browseragent/ /app/migrations/

# Setup Python virtual environment for browseruse service
RUN python3 -m venv /app/browseruse-venv && \
    /app/browseruse-venv/bin/pip install --upgrade pip && \
    /app/browseruse-venv/bin/pip install --no-cache-dir --prefer-binary -r /app/requirements.txt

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
    echo 'echo "Starting browseruse service..."' >> /app/start.sh && \
    echo '# Set up virtual display and browser environment with enhanced configuration' >> /app/start.sh && \
    echo 'export DISPLAY=:99' >> /app/start.sh && \
    echo 'export CHROME_BIN=/usr/bin/chromium' >> /app/start.sh && \
    echo 'export CHROMIUM_FLAGS="--no-sandbox --disable-dev-shm-usage --disable-gpu --disable-web-security --disable-features=VizDisplayCompositor --disable-extensions --no-first-run --disable-default-apps --disable-translate --disable-background-timer-throttling --disable-backgrounding-occluded-windows --disable-renderer-backgrounding --disable-field-trial-config --disable-ipc-flooding-protection"' >> /app/start.sh && \
    echo 'Xvfb :99 -screen 0 1920x1080x24 -ac +extension GLX +render -noreset > /dev/null 2>&1 &' >> /app/start.sh && \
    echo 'echo "Waiting for Xvfb to stabilize..."' >> /app/start.sh && \
    echo 'sleep 10' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Warm up browser to prevent cold start timeouts' >> /app/start.sh && \
    echo 'echo "Pre-warming browser..."' >> /app/start.sh && \
    echo 'sudo -u $BROWSERUSE_USER env DISPLAY=:99 CHROME_BIN=/usr/bin/chromium chromium --headless --no-sandbox --disable-dev-shm-usage --disable-gpu --disable-web-security --disable-features=VizDisplayCompositor --disable-extensions --no-first-run --disable-default-apps --disable-translate --disable-background-timer-throttling --disable-backgrounding-occluded-windows --disable-renderer-backgrounding --disable-field-trial-config --disable-ipc-flooding-protection --virtual-time-budget=1000 --run-all-compositor-stages-before-draw --disable-background-networking --disable-background-mode about:blank > /dev/null 2>&1 || true' >> /app/start.sh && \
    echo 'echo "Browser pre-warm completed"' >> /app/start.sh && \
    echo 'sleep 2' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Run browseruse service as non-root user with environment variables' >> /app/start.sh && \
    echo 'echo "Starting browseruse Python gRPC server..."' >> /app/start.sh && \
    echo 'sudo -u $BROWSERUSE_USER env \' >> /app/start.sh && \
    echo '  DISPLAY=:99 \' >> /app/start.sh && \
    echo '  CHROME_BIN=/usr/bin/chromium \' >> /app/start.sh && \
    echo '  CHROMIUM_FLAGS="--no-sandbox --disable-dev-shm-usage --disable-gpu --disable-web-security --disable-features=VizDisplayCompositor --disable-extensions --no-first-run --disable-default-apps --disable-translate --disable-background-timer-throttling --disable-backgrounding-occluded-windows --disable-renderer-backgrounding --disable-field-trial-config --disable-ipc-flooding-protection" \' >> /app/start.sh && \
    echo '  GROQ_API_KEY="$GROQ_API_KEY" \' >> /app/start.sh && \
    echo '  OPENAI_API_KEY="$OPENAI_API_KEY" \' >> /app/start.sh && \
    echo '  SLACK_WEBHOOK_NOTIFICATIONS="$SLACK_WEBHOOK_NOTIFICATIONS" \' >> /app/start.sh && \
    echo '  SLACK_WEBHOOK_ALERTS="$SLACK_WEBHOOK_ALERTS" \' >> /app/start.sh && \
    echo '  BROWSER_AGENT_BUCKET="$BROWSER_AGENT_BUCKET" \' >> /app/start.sh && \
    echo '  DB_HOST="$DB_HOST" \' >> /app/start.sh && \
    echo '  DB_PORT="$DB_PORT" \' >> /app/start.sh && \
    echo '  DB_NAME="$DB_NAME" \' >> /app/start.sh && \
    echo '  DB_USER="$DB_USER" \' >> /app/start.sh && \
    echo '  DB_PASSWORD="$DB_PASSWORD" \' >> /app/start.sh && \
    echo '  MIGRATIONS_DIR="$MIGRATIONS_DIR" \' >> /app/start.sh && \
    echo '  /app/browseruse-venv/bin/python /app/browseruse/main.py' >> /app/start.sh && \
    chmod +x /app/start.sh

# Expose port for browseruse gRPC service
EXPOSE 8110

# Add volume for browser data persistence
VOLUME "$DATA_DIR"

# Health check - check if gRPC server is listening
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD netstat -ln | grep :8110 || exit 1

# Start the browseruse service
CMD ["/app/start.sh"]