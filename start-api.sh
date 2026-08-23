#!/bin/bash

# Exit immediately if a command fails
set -exuo pipefail

PROJECT_DIR="audita-api"

# Navigate to the project directory containing gradlew
cd "$PROJECT_DIR"

# Load environment variables from .env if present (does not override existing env)
if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
  echo "Loaded .env from $(pwd)/.env"
elif [[ -f ../.env ]]; then
  set -a
  # shellcheck disable=SC1091
  source ../.env
  set +a
  echo "Loaded .env from $(pwd)/../.env"
else
  echo "Warning: No .env file found — relying on existing environment variables"
fi

# Build the executable JAR
echo "Building Spring Boot application in $PROJECT_DIR..."
./gradlew :api:bootJar

# Locate the generated boot JAR in api/build/libs (the :api module produces the fat jar)
JAR_FILE=$(ls api/build/libs/*.jar | grep -v 'plain' | head -n 1)

if [ -z "$JAR_FILE" ]; then
  echo "Error: No valid JAR file found in $PROJECT_DIR/api/build/libs/"
  exit 1
fi

# Run the app in the foreground
echo "Starting $JAR_FILE in the foreground..."
exec java -jar "$JAR_FILE"