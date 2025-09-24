#!/bin/bash
set -e

echo "🏗️  Building MetisLoop Platform..."

# Build the project and create JARs
echo "📦 Running Gradle build..."
./gradlew build shadowJar

# Stop any existing containers
echo "🛑 Stopping existing containers..."
docker-compose down || true

# Build and start containers
echo "🐳 Building and starting Docker containers..."
docker-compose up --build -d

# Wait a moment for containers to start
echo "⏳ Waiting for services to start..."
sleep 5

# Show status
echo "📊 Container status:"
docker-compose ps

echo ""
echo "🎉 Services are starting up!"
echo ""
echo "📍 Service URLs:"
echo "   • Orchestrator (PostgreSQL + Services): http://localhost:8080"
echo "   • PostgreSQL Database: localhost:5432"
echo "   • Browseruse Service: http://localhost:8110"
echo ""
echo "📋 To view logs:"
echo "   • All services: docker-compose logs -f"
echo "   • Orchestrator: docker-compose logs -f orchestrator"
echo "   • Browser Agent: docker-compose logs -f browseragent"
echo ""
echo "🛑 To stop services:"
echo "   • docker-compose down"