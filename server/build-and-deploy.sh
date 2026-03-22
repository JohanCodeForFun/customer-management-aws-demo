#!/bin/bash

# Build and package the Spring Boot app for Elastic Beanstalk
# Usage:
#   ./build-and-deploy.sh                # build + package
#   ./build-and-deploy.sh --package-only # package using existing target JAR

set -euo pipefail

JAR_NAME="relational-data-access-complete-0.0.1-SNAPSHOT.jar"
TARGET_JAR="target/$JAR_NAME"
DEPLOY_TEMPLATE_DIR="deploy"
STAGING_DIR="$DEPLOY_TEMPLATE_DIR/staging"
OUTPUT_ZIP="$DEPLOY_TEMPLATE_DIR/deploy.zip"
PACKAGE_ONLY=false

if [[ "${1:-}" == "--package-only" ]]; then
    PACKAGE_ONLY=true
fi

if [[ "$PACKAGE_ONLY" == false ]]; then
    echo "🏗️  Building Spring Boot application..."
    ./mvnw clean package -DskipTests
else
    echo "📦 Packaging existing build artifacts..."
fi

if [[ ! -f "$TARGET_JAR" ]]; then
    echo "❌ JAR file not found: $TARGET_JAR"
    echo "   Run ./build-and-deploy.sh first, or build manually with ./mvnw clean package -DskipTests"
    exit 1
fi

if [[ ! -f "$DEPLOY_TEMPLATE_DIR/Procfile" ]]; then
    echo "❌ Missing deploy template: $DEPLOY_TEMPLATE_DIR/Procfile"
    exit 1
fi

if [[ ! -d "$DEPLOY_TEMPLATE_DIR/.ebextensions" ]]; then
    echo "❌ Missing deploy template directory: $DEPLOY_TEMPLATE_DIR/.ebextensions"
    exit 1
fi

echo "🧹 Preparing clean staging directory..."
rm -rf "$STAGING_DIR" "$OUTPUT_ZIP"
mkdir -p "$STAGING_DIR"

echo "📋 Copying deployment files..."
cp "$TARGET_JAR" "$STAGING_DIR/$JAR_NAME"
cp "$DEPLOY_TEMPLATE_DIR/Procfile" "$STAGING_DIR/"
cp -R "$DEPLOY_TEMPLATE_DIR/.ebextensions" "$STAGING_DIR/"

echo "🗜️  Creating deployment package..."
(
    cd "$STAGING_DIR"
    zip -rq "../$(basename "$OUTPUT_ZIP")" .
)

echo "✅ Deployment package ready: $OUTPUT_ZIP"
echo "🔍 Verify contents with: unzip -l $OUTPUT_ZIP"
echo "⬆️  Upload this file to Elastic Beanstalk: $OUTPUT_ZIP"
