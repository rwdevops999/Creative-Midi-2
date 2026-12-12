package util.app;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.spi.StandardLevel;
import org.slf4j.LoggerFactory;
import util.properties.AppProperties;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import static util.properties.PropertyKeys.APP_LOG_LEVEL;

public class Logging {
    public static final Level LOG_LEVEL = Level.OFF;
    private static String currentFilterFile = null;

    public static void setup(boolean enable) {
        currentFilterFile = null;
        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        Configuration config = context.getConfiguration();

        Level targetLevel = enable ? Level.DEBUG : Level.OFF;
        config.getLoggers().values().forEach(loggerConfig -> loggerConfig.setLevel(targetLevel));
        context.getRootLogger().setLevel(targetLevel);
        context.updateLoggers();
    }

    // Wordt aangeroepen vanuit Creative.main (met standaard LOG_LEVEL)
    public static void configureFromFile(String filePath) {
        currentFilterFile = filePath;
        applyFilter(filePath, LOG_LEVEL);
    }

    // Wordt aangeroepen vanuit Initialize na loadAllProperties()
    public static void reapplyWithRootLevel(Level rootLevel) {
        if (currentFilterFile != null) {
            applyFilter(currentFilterFile, rootLevel);
        }
    }

    private static void applyFilter(String filePath, Level rootLevel) {
        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        Configuration config = context.getConfiguration();

        config.getLoggers().values().forEach(loggerConfig -> loggerConfig.setLevel(rootLevel));
        context.getRootLogger().setLevel(rootLevel);
        context.updateLoggers();

        Path path = Paths.get(filePath);
        if (!Files.exists(path)) {
            System.out.println("Geen log-filter bestand gevonden op: " + path.toAbsolutePath());
            return;
        }

        try (Stream<String> lines = Files.lines(path)) {
            lines.map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .forEach(className -> {
                        Configurator.setLevel(className, Level.DEBUG);
                    });
        } catch (IOException e) {
            System.err.println("Fout bij lezen van log-filter bestand: " + e.getMessage());
        }
    }
}