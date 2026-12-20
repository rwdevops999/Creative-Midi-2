bash
#!/bin/bash
# Resolve the exact directory where this script lives
APP_DIR="$(cd "$(dirname "$0")" && pwd)"
JAVA_BIN="$APP_DIR/jre-mac/bin/java"
JAR_FILE="$APP_DIR/target/CreativeMidi-1.0-SNAPSHOT-mac.jar"

if [ ! -f "$JAVA_BIN" ]; then
    echo "[ERROR] Bundled macOS Java runtime not found at: $JAVA_BIN"
    echo "Make sure you extracted the entire ZIP file first."
    read -p "Press Enter to exit..."
    exit 1
fi

chmod +x "$JAVA_BIN" 2>/dev/null
"$JAVA_BIN" -jar "$JAR_FILE" -d "$@"