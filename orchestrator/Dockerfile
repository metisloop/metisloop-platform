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

# Add PostgreSQL repository
RUN apt-get update && apt-get install -y \
    wget \
    ca-certificates \
    gnupg \
    lsb-release \
    && wget --quiet -O - https://www.postgresql.org/media/keys/ACCC4CF8.asc | gpg --dearmor -o /usr/share/keyrings/postgresql-keyring.gpg \
    && echo "deb [signed-by=/usr/share/keyrings/postgresql-keyring.gpg] http://apt.postgresql.org/pub/repos/apt/ $(lsb_release -cs)-pgdg main" > /etc/apt/sources.list.d/pgdg.list \
    && apt-get update

# Install PostgreSQL 17 and essential packages only
RUN apt-get install -y \
    postgresql-17 \
    postgresql-contrib-17 \
    sudo \
    procps \
    net-tools \
    curl \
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
    echo 'sleep 5' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Set database connection environment variables' >> /app/start.sh && \
    echo 'export JDBC_URL="jdbc:postgresql://localhost:5432/metisloop"' >> /app/start.sh && \
    echo 'export JDBC_USER="metisloop"' >> /app/start.sh && \
    echo 'export JDBC_PASSWORD="metisloop"' >> /app/start.sh && \
    echo '' >> /app/start.sh && \
    echo '# Start orchestrator (runs all services in single JVM)' >> /app/start.sh && \
    echo 'echo "Starting MetisLoop Platform Orchestrator..."' >> /app/start.sh && \
    echo 'exec java -XX:+UseParallelGC -Xmx512m -Xms512m -Xlog:gc=info -jar orchestrator.jar' >> /app/start.sh && \
    chmod +x /app/start.sh

# Expose ports for PostgreSQL and orchestrator
EXPOSE 5432 8080

# Health check - check if both PostgreSQL and orchestrator are listening
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD (netstat -ln | grep :5432 && netstat -ln | grep :8080) || exit 1

# Start the application
CMD ["/app/start.sh"]