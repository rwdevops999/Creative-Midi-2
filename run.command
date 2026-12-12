#!/bin/bash
# Ga naar de map waarin dit script zich bevindt
cd "$(dirname "$0")"

# Start de applicatie met de gebundelde macOS JRE
./jre/bin/java -jar ./CreativeMidi-1.0-SNAPSHOT.jar
