jlink --module-path "%JAVA_HOME%\jmods" ^
  --add-modules java.base,java.desktop,java.logging,java.xml,jdk.unsupported,javafx.controls,javafx.fxml,javafx.graphics,javafx.base ^
  --strip-debug ^
  --no-man-pages ^
  --no-header-files ^
  --compress=zip-6 ^
  --output jre-win
@echo off
pause
