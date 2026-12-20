@echo off
setlocal

:: Resolve the exact directory where this .bat file lives
set "APP_DIR=%~dp0"
set "JAVA_EXE=%APP_DIR%jre-win\bin\java.exe"
set "JAR_FILE=%APP_DIR%target\CreativeMidi-1.0-SNAPSHOT-win.jar"

:: 1. Verify bundled JRE exists
if not exist "%JAVA_EXE%" (
    echo [ERROR] Bundled Java runtime not found at:
    echo   "%JAVA_EXE%"
    echo.
    echo Please EXTRACT the entire ZIP file to a folder first before running!
    pause
    exit /b 1
)

:: 2. Verify JAR exists
if not exist "%JAR_FILE%" (
    echo [ERROR] Application JAR not found at:
    echo   "%JAR_FILE%"
    pause
    exit /b 1
)

:: 3. Run directly in this CMD window so console logs stay visible
"%JAVA_EXE%" -jar "%JAR_FILE%"

:: 4. Keep CMD window open after the app closes or if an error occurs
echo.
echo Application exited with code %ERRORLEVEL%.
pause
exit /b %ERRORLEVEL%


