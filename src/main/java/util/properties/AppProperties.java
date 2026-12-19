package util.properties;

import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;

import java.io.*;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

public class AppProperties {
    private static final Logger logger = LoggerFactory.getLogger(AppProperties.class);
    private static final String EXTENSION = ".cmprops";
    private final Properties properties = new Properties();

    @Getter
    private static final AppProperties instance = new AppProperties();

    private static final Set<String> EXCLUDED_DIRS = Set.of(
            ".mvn", "target", ".git", ".idea", "jre", "jre-mac"
    );

    private AppProperties() {
    }

    public void loadAllProperties() {
        logger.info("Loading properties...");

        // 1. Scan inside the JAR (or target/classes in IntelliJ) for any .cmprops files
        loadClasspathProperties();

        // 2. Scan the project directory for any external .cmprops files
        loadExternalProperties(Paths.get(".").toAbsolutePath().normalize());

        printProperties();
    }

    private void loadClasspathProperties() {
        try {
            URI codeSourceUri = AppProperties.class
                    .getProtectionDomain()
                    .getCodeSource()
                    .getLocation()
                    .toURI();

            Path codeSourcePath = Paths.get(codeSourceUri);

            if (Files.isRegularFile(codeSourcePath) && codeSourcePath.toString().endsWith(".jar")) {
                try (FileSystem jarFs = FileSystems.newFileSystem(codeSourcePath, (ClassLoader) null)) {
                    walkAndLoad(jarFs.getPath("/"), false);
                }
            } else {
                walkAndLoad(codeSourcePath, false);
            }
        } catch (Exception e) {
            logger.error("Failed to load classpath properties: {}", e.getMessage(), e);
        }
    }

    private void loadExternalProperties(Path rootDir) {
        if (!Files.exists(rootDir) || !Files.isDirectory(rootDir)) {
            return;
        }
        try {
            walkAndLoad(rootDir, true);
        } catch (IOException e) {
            logger.error("Failed to walk directory {}: {}", rootDir, e.getMessage(), e);
        }
    }

    private void walkAndLoad(Path startDir, boolean applyExclusions) throws IOException {
        List<Path> propFiles = new ArrayList<>();

        Files.walkFileTree(startDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (applyExclusions && !dir.equals(startDir)) {
                    Path dirName = dir.getFileName();
                    if (dirName != null && EXCLUDED_DIRS.contains(dirName.toString())) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.getFileName().toString().endsWith(EXTENSION)) {
                    propFiles.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });

        Collections.sort(propFiles);

        for (Path p : propFiles) {
            if (AppInfo.INSTANCE.isDebugMode()) {
                System.out.println("Loading properties from: " + p);
            }
            try (InputStream input = Files.newInputStream(p)) {
                Properties tmp = new Properties();
                tmp.load(input);
                properties.putAll(tmp);
            } catch (IOException e) {
                logger.error("Failed to read {}: {}", p, e.getMessage());
            }
        }
    }

    public String getPropertyAsString(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    public boolean getPropertyAsBoolean(String key, boolean defaultValue) {
        String val = properties.getProperty(key);
        return val != null ? Boolean.parseBoolean(val.trim()) : defaultValue;
    }

    public Integer getPropertyAsInteger(String key, int defaultValue) {
        String val = properties.getProperty(key);
        if (val == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            logger.warn("Invalid integer for key '{}': '{}'. Using default: {}", key, val, defaultValue);
            return defaultValue;
        }
    }

    private void printProperties() {
        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println("Loaded properties:");
            properties.forEach((key, value) -> System.out.println(key + " = " + value));
        }
    }
}
