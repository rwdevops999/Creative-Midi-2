package app.root.root;

import entity.monitor.ColoredItem;
import fx.display.ColoredListCell;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.Constants;
import util.Toast;
import util.app.AppInfo;
import util.eventhandlers.monitoring.MonitorExportHandler;
import util.properties.AppProperties;
import util.registry.AppEvent;
import util.registry.Registry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static util.Util.setPaneBackground;
import static util.Util.setPaneSizeAsPercentage;
import static util.communication.CommunicationType.ACTION;
import static util.communication.CommunicationType.SELECT_SONG;

import static util.properties.PropertyKeys.MONITOR_DIR;

public class MonitorPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(MonitorPane.class);

    private static final Path MONITOR_LOG_PATH = Paths.get("logs", "monitor.log");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final DateTimeFormatter SESSION_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd:HH.mm.ss.SSS");

    private RootPane parent;
    private ListView<ColoredItem> messagesView;
    private final ObservableList<ColoredItem> messages = FXCollections.observableArrayList();
    private final ObjectProperty<AppEvent> messageProperty = new SimpleObjectProperty<>();
    private final Registry registry = Registry.getInstance();

    public MonitorPane() {
        super();
        setId("MonitorPane");
    }

    public MonitorPane(RootPane owner, int width, int height) {
        this();
        this.parent = owner;

        setPaneSizeAsPercentage(this, parent, width, height);
        setPaneBackground(this);

        buildPane();
    }

    private void buildPane() {
        logger.info("building Pane {}", getId());

        messagesView = new ListView<>();
        messagesView.setCellFactory(lv -> new ColoredListCell());
        messagesView.setItems(messages);
        getChildren().add(messagesView);

        registry.register(event -> {
            if (event != null && AppEvent.AppEventType.MONITOR.equals(event.type())) {
                if (event.data() instanceof ColoredItem coloredItem) {
                    // 1. Altijd eerst naar bestand loggen (voordat eventuele clear-acties plaatsvinden)
                    logToFile(coloredItem);

                    // 2. UI-updates veilig uitvoeren op de JavaFX Application Thread
                    Platform.runLater(() -> processIncomingItem(event, coloredItem));
                }
            }
        });

        addContextMenu();

        messageProperty.addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                handleMonitorEvent(newValue);
            }
        });

        logger.info("built Pane {}", getId());
    }

    private void processIncomingItem(AppEvent event, ColoredItem coloredItem) {
        // ACTION en SELECT_SONG worden afgehandeld via handleMonitorEvent (zodat clear eerst gebeurt)
        if (!coloredItem.getType().equals(ACTION) && !coloredItem.getType().equals(SELECT_SONG)) {
            if (coloredItem.getName().startsWith("F0")) {
                System.out.println("BREAKIE");
            }
            messages.add(coloredItem);
            messagesView.scrollTo(messages.size() - 1);
        }
        messageProperty.set(event);
    }

    private void addContextMenu() {
        ContextMenu contextMenu = new ContextMenu();

        MenuItem clearMonitor = new MenuItem("Clear");
        clearMonitor.setOnAction(e -> messages.clear());

        MenuItem exportMonitor = new MenuItem("Export");
        exportMonitor.setOnAction(e -> {
            MonitorExportHandler handler = new MonitorExportHandler();
            handler.handle(List.copyOf(messages));
        });

        contextMenu.getItems().addAll(clearMonitor, exportMonitor);
        messagesView.setContextMenu(contextMenu);
    }

    private boolean sessionLogged = false;

    private void handleMonitorEvent(AppEvent event) {
        if (!(event.data() instanceof ColoredItem coloredItem)) {
            return;
        }

        switch (coloredItem.getType()) {
            case ACTION -> executeAction(coloredItem.getReadableText());
            case SELECT_SONG -> {
                handleSelectSong(coloredItem.getReadableText());
                Toast.show(
                        AppInfo.INSTANCE.getPrimaryStage(),
                        coloredItem.getReadableText(),
                        Color.ALICEBLUE,
                        Constants.APP_WIDTH * 0.8,
                        Constants.APP_HEIGHT * 0.6
                );
                messages.add(coloredItem);
            }
            default -> {
                // Reguliere berichten zijn al aan 'messages' toegevoegd in processIncomingItem
            }
        }
    }

    private void executeAction(String action) {
        if (util.Constants.MONITOR_ACTION_CLEAR.equals(action)) {
            messages.clear();
        }
    }

    private void handleSelectSong(String songName) {
        messages.clear();
        registry.post(new AppEvent(AppEvent.AppEventType.SONG, songName));
    }

    private Path getMonitorLogPath() {
        String dir = AppProperties.getInstance().getPropertyAsString(MONITOR_DIR, "./data/monitor");
        return Paths.get(dir, "received.txt");
    }

    private synchronized void logSessionStart() {
        String sessionTimestamp = LocalDateTime.now().format(SESSION_FORMATTER);
        String header = String.format("%n=== NEW SESSION (%s) ===%n", sessionTimestamp);
        writeRawLineToFile(getMonitorLogPath(), header);
        sessionLogged = true;
    }

    private synchronized void logToFile(ColoredItem item) {
        if (! sessionLogged) {
            logSessionStart();
        }

        String timestamp = LocalTime.now().format(TIME_FORMATTER);
        String line = String.format("[%s] %-14s : %s%n", timestamp, item.getType(), item.getReadableText());
        writeRawLineToFile(getMonitorLogPath(), line);
    }

    private void writeRawLineToFile(Path filepath, String content) {
        try {
            if (filepath.getParent() != null) {
                Files.createDirectories(filepath.getParent());
            }
            Files.writeString(filepath, content, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            logger.error("Exception. CAUSE: {}", e.getMessage());
        }
    }

    // ACCESSORS
    public RootPane getRootPane() {
        return parent;
    }
}
