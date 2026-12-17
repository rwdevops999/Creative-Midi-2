package app;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import app.root.root.RootPane;
import util.Theme;
import util.app.AppInfo;
import util.app.Initialize;
import util.registry.Registry;

import java.awt.*;
import java.util.Objects;

public class CreativeApp extends Application {
    private static final Logger logger = LoggerFactory.getLogger(CreativeApp.class);

    private static final AppInfo appInfo = AppInfo.INSTANCE;

    private double xOffset = 0;
    private double yOffset = 0;

    private static final String TEST = "-t";

    public static void startup(String[] args) {
        for (String arg : args) {
            if (TEST.equalsIgnoreCase(arg)) {
                appInfo.setTestMode(true);
            }
        }

        System.setProperty("apple.awt.UIElement", "false");
        System.setProperty("javafx.macosx.embedded", "false");
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        logger.info("Starting Creative Midi");

        appInfo.setPrimaryStage(primaryStage);

        primaryStage.setTitle("Creative Midi");
        primaryStage.initStyle(StageStyle.UNDECORATED);

        Image icon = new Image(getClass().getResourceAsStream("/icons/appicon.png"));
        primaryStage.getIcons().add(icon);

        // 1. Create UI FIRST (before javax.sound.midi touches AWT/CoreMIDI!)
        RootPane rootPane = new RootPane();
        Scene rootScene = new Scene(rootPane);

        String css = Objects.requireNonNull(CreativeApp.class.getResource("/style/style.css")).toExternalForm();
        rootScene.getStylesheets().add(css);
        Theme.getInstance().switchTheme(rootScene);
        AppInfo.INSTANCE.setRootScene(rootScene);

        primaryStage.setScene(rootScene);
        primaryStage.show();

        if (Taskbar.isTaskbarSupported()) {
            Taskbar taskbar = Taskbar.getTaskbar();
            if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                java.awt.Image dockIcon = Toolkit.getDefaultToolkit()
                        .getImage(getClass().getResource("/icons/appicon.png"));
                taskbar.setIconImage(dockIcon);
            }
        }

        // 2. Initialize MIDI AFTER JavaFX owns the macOS Cocoa run loop
        Platform.runLater(() -> {
            new Initialize();
            Registry.getInstance().showStatus("Creative Midi Ready");
        });

        // To move the screen around
        handleMouseEvents(primaryStage, rootPane);
    }

    private void handleMouseEvents(Stage primaryStage, RootPane rootPane) {
        rootPane.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });

        rootPane.setOnMouseDragged(event -> {
            primaryStage.setX(event.getScreenX() - xOffset);
            primaryStage.setY(event.getScreenY() - yOffset);
        });
    }
}
