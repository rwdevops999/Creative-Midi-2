#!/bin/bash
rm -rf jre-mac
jlink --add-modules ALL-MODULE-PATH --output jre-mac --strip-debug --no-man-pages --no-header-files
echo "macOS JRE successfully created in ./jre-mac"