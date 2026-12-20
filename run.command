#!/bin/zsh
APP_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$APP_DIR"

JAVA_BIN="$APP_DIR/jre-mac/bin/java"
JAR_FILE="$APP_DIR/target/CreativeMidi-1.0-SNAPSHOT-mac.jar"

if [ ! -f "$JAVA_BIN" ]; then
    echo "[ERROR] Bundled macOS Java runtime not found at: $JAVA_BIN"
    read "?Press Enter to exit..."
    exit 1
fi

"$JAVA_BIN" -Dlog4j2.disableJmx=true -jar "$JAR_FILE"
