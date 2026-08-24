#!/bin/bash

# Exit immediately if a command fails
set -exuo pipefail

PROJECT_DIR="audita-web"

# Navigate to the frontend directory
cd "$PROJECT_DIR"

# Ensure dependencies are installed (optional, comment out if not needed)
echo "Checking dependencies in $PROJECT_DIR..."
pnpm install --frozen-lockfile  --ignore-scripts

# Run the dev server in the foreground
echo "Starting frontend dev server..."
exec pnpm dev