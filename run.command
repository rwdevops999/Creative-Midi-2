#!/bin/bash
cd -- "$(dirname -- "$0")" || exit

# Start de applicatie met de gebundelde macOS JRE
./jre-mac/bin/java -jar ./target/CreativeMidi-1.0-SNAPSHOT-mac.jar "$@"
