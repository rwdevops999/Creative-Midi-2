@echo off
cd /d "%~dp0"
cmd /k java -jar ".\target\CreativeMidi-1.0-SNAPSHOT-win.jar" %*
