package app.root.root.header;

import entity.device.DeviceInfo;
import entity.voice.KeyboardVoice;
import fx.component.LabeledSelector;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.AppNotifications;
import util.app.AppInfo;
import util.app.Distribution;
import util.properties.AppProperties;
import util.properties.PropertyKeys;
import util.registry.AppEvent;
import util.registry.Registry;
import util.voice.InstrumentProviderFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static util.AnsiColors.*;
import static util.Util.setPaneSizeAsPercentage;
import static util.properties.PropertyKeys.VOICES_DIR;

public class SelectorsPane extends HBox {
    private static final Logger logger = LoggerFactory.getLogger(SelectorsPane.class);

    public SelectorsPane() {
        super();

        setId("SelectorsPane");

        setSpacing(0);
        setAlignment(Pos.TOP_LEFT);
    }

    private HeaderPane parent;
    public SelectorsPane(HeaderPane owner, int width, int height) {
        this();

        parent = owner;

        setPaneSizeAsPercentage(this, owner, width, height);

        buildPane();
    }

    private DeviceInfo lastNotifiedDevice = null;
    private boolean isUpdatingList = false;
    private boolean isFirstLoad = true;

    private void buildPane() {
        LabeledSelector<DeviceInfo> deviceSelector = new LabeledSelector<>("Device");

        deviceSelector.prefWidthProperty().bind(this.widthProperty().divide(2));

        getChildren().add(deviceSelector);

        deviceSelector.getComboBox().getSelectionModel().selectedItemProperty().addListener((obs, oldDevice, newDevice) -> {
            if (isUpdatingList) return; // ignore during background updates of the list

            if (newDevice != null) {
                Distribution.distributeDevice(newDevice);
//                AppInfo.INSTANCE.setSelectedDevice(newDevice);

                if (lastNotifiedDevice == null || !lastNotifiedDevice.getName().equals(newDevice.getName())) {
                    AppNotifications.showNotification("Device Connected", "Device '" + newDevice.getName() + "' is connected.");
                    lastNotifiedDevice = newDevice;
                }
            } else {
                Distribution.distributeDevice(null);
//                AppInfo.INSTANCE.setSelectedDevice(null);
                lastNotifiedDevice = null;
            }
        });

        Registry.getInstance().register(event -> {
            if (event != null && AppEvent.AppEventType.DEVICE.equals(event.type())) {
                if (event.data() instanceof List<?>) {
                    @SuppressWarnings("unchecked")
                    List<DeviceInfo> deviceList = (List<DeviceInfo>) event.data();

                    Platform.runLater(() -> {
                        var comboBox = deviceSelector.getComboBox();

                        DeviceInfo currentlySelected = AppInfo.INSTANCE.getSelectedDevice();
                        String defaultDeviceName = AppProperties.getInstance().getPropertyAsString(PropertyKeys.DEVICE, null);

                        try {
                            isUpdatingList = true; // Block the listener during refresh of the list
                            comboBox.getItems().setAll(deviceList);

                            DeviceInfo deviceToSelect = null;

                            // SCENARIO A: First time -> lookup default from properties
                            if (isFirstLoad) {
                                if (defaultDeviceName != null) {
                                    deviceToSelect = deviceList.stream()
                                            .filter(d -> d.getName().equals(defaultDeviceName))
                                            .findFirst()
                                            .orElse(null);
                                }
                                isFirstLoad = false;
                            }
                            // SCENARIO B: Normal -> keep the device that was active
                            else if (currentlySelected != null) {
                                final String finalName = currentlySelected.getName();

                                deviceToSelect = deviceList.stream()
                                        .filter(d -> d.getName().equals(finalName))
                                        .findFirst()
                                        .orElse(null);

                                // Only Once Notification: The active device is disconnected (not anymore in the list)
                                if (deviceToSelect == null) {
                                    AppNotifications.showNotification("Device Disconnected (1)",
                                            "The device '" + currentlySelected.getName() + "' is disconnected.");
                                    Distribution.distributeDevice(null);
//                                    AppInfo.INSTANCE.setSelectedDevice(null);
                                }
                            }

                            // Execution of the selection in the UI
                            if (deviceToSelect != null) {
                                comboBox.getSelectionModel().select(deviceToSelect);
                                Distribution.distributeDevice(deviceToSelect);

//                                AppInfo.INSTANCE.setSelectedDevice(deviceToSelect);

                                // Notify if there became a new device active
                                if (lastNotifiedDevice == null || !lastNotifiedDevice.getName().equals(deviceToSelect.getName())) {
                                    AppNotifications.showNotification("Device Connected", "Device '" + deviceToSelect.getName() + "' is connected.");
                                    lastNotifiedDevice = deviceToSelect;
                                }
                            } else {
                                comboBox.getSelectionModel().clearSelection();
                                if (! deviceList.isEmpty()) {
                                    DeviceInfo inputDevice = deviceList.stream()
                                            .filter(d -> d.getName().equals(defaultDeviceName))
                                            .findFirst()
                                            .orElse(null);
                                    if (inputDevice != null) {
                                        comboBox.getSelectionModel().select(inputDevice);
                                        Distribution.distributeDevice(inputDevice);

//                                        AppInfo.INSTANCE.setSelectedDevice(inputDevice);
                                    }
                                }

                                lastNotifiedDevice = null;
                            }

                        } finally {
                            isUpdatingList = false; // Reactivate listener again
                        }
                    });
                }
            }
        });

        List<KeyboardVoice> voiceFiles = getVoiceFiles();

        LabeledSelector<KeyboardVoice> keyboardSelector = new LabeledSelector<>("Keyboard");
        keyboardSelector.getComboBox().setItems(FXCollections.observableArrayList(voiceFiles));
        keyboardSelector.prefWidthProperty().bind(this.widthProperty().divide(2));
        keyboardSelector.getComboBox().getSelectionModel().selectedItemProperty().addListener((obs, oldVoice, newVoice) -> {
            if (newVoice != null) {
                AppInfo.INSTANCE.setKeyboardVoice(newVoice);
                AppInfo.INSTANCE.setInstrumentProvider(InstrumentProviderFactory.getProvider(newVoice));
                Platform.runLater(() -> {
                    AppNotifications.showNotification("Keyboard Voice Selected", "'" + newVoice + "'");
                    Registry.getInstance().post(new AppEvent(AppEvent.AppEventType.VOICE, newVoice));
                });
            }
        });

        KeyboardVoice defaultVoice = getDefaultVoiceFile();
        if (defaultVoice != null) {
            keyboardSelector.getComboBox().setValue(defaultVoice);
        }
        getChildren().add(keyboardSelector);
    }

    private List<KeyboardVoice> voiceFiles = new ArrayList<>();

    private List<KeyboardVoice> getVoiceFiles() {
        voiceFiles = new ArrayList<>();
        Path folderPath = Paths.get(AppProperties.getInstance().getPropertyAsString(VOICES_DIR, "./data/voices"));

        try (Stream<Path> stream = Files.list(folderPath)) {
            stream.filter(Files::isRegularFile)
                    .forEach(path -> {
                        String filename = path.toFile().getName();
                        String filenameExtension = FilenameUtils.getExtension(filename);
                        String filenameWithoutExtension = FilenameUtils.removeExtension(filename);
                        if (AppInfo.INSTANCE.isDebugMode()) {
                            printDebugInfoOfVoice(filenameWithoutExtension, filenameExtension);
                        }
                        KeyboardVoice keyboardVoice = new KeyboardVoice(filenameWithoutExtension, filenameExtension);
                        voiceFiles.add(keyboardVoice);

                    });
        } catch (IOException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }

        return voiceFiles;
    }

    private synchronized void printDebugInfoOfVoice(String filename, String extension) {
        System.out.println("-=> Voice file: " + ANSI_RED + filename + ANSI_RESET + " Voice type: " + ANSI_BLUE + (extension.equals("ins") ? "INS" : "MS2S") + ANSI_RESET);
    }

    private KeyboardVoice getDefaultVoiceFile() {
        String keyboard = AppProperties.getInstance().getPropertyAsString(PropertyKeys.KEYBOARD, "PSR-SX600");
        String voiceType = AppProperties.getInstance().getPropertyAsString(PropertyKeys.VOICE_TYPE, "MS2S");

        return voiceFiles.stream().filter(v -> v.getName().equalsIgnoreCase(keyboard) && v.getVoiceType().name().equalsIgnoreCase(voiceType)).findFirst().orElse(null);
    }

    // ACCESSORS
    public HeaderPane getHeaderPane() {
        return this.parent;
    }
}
