@echo off
jlink --add-modules ALL-MODULE-PATH --output jre --strip-debug --no-man-pages --no-header-files
pause
