jlink \
  --module-path "$(/usr/libexec/java_home -v 21)/jmods" \
  --add-modules java.base,java.desktop,java.logging,java.management,java.naming,java.sql,java.xml,jdk.unsupported,javafx.controls,javafx.fxml,javafx.graphics,javafx.base \
  --strip-debug \
  --no-man-pages \
  --no-header-files \
  --compress=zip-6 \
  --output jre-mac