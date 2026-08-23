#!/bin/bash

# Exit immediately if a command fails
set -exuo pipefail

PROJECT_DIR="audita-api"

# Navigate to the project directory containing gradlew
cd "$PROJECT_DIR"

# Build the executable JAR
echo "Building Spring Boot application in $PROJECT_DIR..."
./gradlew bootJar

# Locate the generated JAR file in build/libs (excluding plain JARs)
JAR_FILE=$(ls build/libs/*.jar | grep -v 'plain' | head -n 1)

if [ -z "$JAR_FILE" ]; then
  echo "Error: No valid JAR file found in $PROJECT_DIR/build/libs/"
  exit 1
fi

# Run the app in the foreground
echo "Starting $JAR_FILE in the foreground..."
exec java -jar "$JAR_FILE"