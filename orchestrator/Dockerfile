# Orchestrator Service Container - PostgreSQL + Java Orchestrator
FROM eclipse-temurin:21-jre

# Essential environment variables
ENV TZ=UTC \
    LANGUAGE=en_US:en \
    LC_ALL=C.UTF-8 \
    LANG=C.UTF-8 \
    DEBIAN_FRONTEND=noninteractive \
    APT_KEY_DONT_WARN_ON_DANGEROUS_USAGE=1

# Build shell config for better error handling
SHELL ["/bin/bash", "-o", "pipefail", "-o", "errexit", "-o", "errtrace", "-o", "nounset", "-c"]

# Force apt to leave downloaded binaries in /var/cache/apt (speeds up Docker builds)
RUN echo 'Binary::apt::APT::Keep-Downloaded-Packages "1";' > /etc/apt/apt.conf.d/99keep-cache \
    && echo 'APT::Install-Recommends "0";' > /etc/apt/apt.conf.d/99no-intall-recommends \
    && echo 'APT::Install-Suggests "0";' > /etc/apt/apt.conf.d/99no-intall-suggests \
    && rm -f /etc/apt/apt.conf.d/docker-clean

# Install essential packages only
RUN apt-get update && apt-get install -y \
    sudo \
    procps \
    net-tools \
    curl \
    && rm -rf /var/lib/apt/lists/*

# Set up application as root

# Create app directory and copy orchestrator JAR
WORKDIR /app
COPY orchestrator/build/libs/orchestrator-all.jar ./orchestrator.jar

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
    echo '# Start orchestrator (runs all services in single JVM)' >> /app/start.sh && \
    echo 'echo "Starting MetisLoop Platform Orchestrator..."' >> /app/start.sh && \
    echo 'exec java -XX:+UseParallelGC -Xmx512m -Xms512m -Xlog:gc=info -jar orchestrator.jar' >> /app/start.sh && \
    chmod +x /app/start.sh

# Expose port for orchestrator
EXPOSE 8080

# Health check - check if orchestrator is listening
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD netstat -ln | grep :8080 || exit 1

# Start the application
CMD ["/app/start.sh"]