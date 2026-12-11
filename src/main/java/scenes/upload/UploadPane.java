package scenes.upload;

import fx.component.ImageButton;
import fx.dialog.DialogFactory;
import fx.dialog.NameDialog;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.concurrent.Task;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import lombok.Getter;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;
import util.audio.WavValidator;
import util.keyboards.yamaha.KeyboardUtil;
import util.keyboards.yamaha.entity.Keyboard;
import util.midi.MidiSplitter;
import util.midi.MidiValidator;
import util.properties.AppProperties;
import util.properties.PropertyKeys;
import util.registry.Registry;

import java.io.File;
import java.math.BigInteger;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static util.Util.capitalize;
import static util.Util.setPaneBackground;

public class UploadPane extends GridPane {
    private static final Logger logger = LoggerFactory.getLogger(UploadPane.class);

    public UploadPane() {
        super();

        setId("UploadPane");

        int totalColumns = 10;
        double percentagePerColumn = 100.0 / totalColumns; // Dit is ~8.3333%

        for (int i = 0; i < totalColumns; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(percentagePerColumn);
            col.setHalignment(HPos.LEFT);
            getColumnConstraints().add(col);
        }

        RowConstraints rowConstraints = new RowConstraints();
        rowConstraints.setValignment(VPos.CENTER);
        getRowConstraints().add(rowConstraints);

        setPaneBackground(this);

        setVgap(10);

        setPadding(new Insets(5));

        buildPane();
    }

    private BooleanProperty styleUploadPropertyDisabled = new SimpleBooleanProperty(true);
    private BooleanProperty audioUploadPropertyDisabled = new SimpleBooleanProperty(true);

    private StringProperty styleFileProperty = new SimpleStringProperty("");
    private StringProperty audioFileProperty = new SimpleStringProperty("");

    private boolean styleSelected = false;
    private boolean audioSelected = false;

    private String selectedKeyboardStyleFile = null;
    private String selectedKeyboardAudioFile = null;

    private static final int VIEW_HEIGHT = 175;

    private List<String> styleFiles;
    private List<String> audioFiles;

    private ListView<String> stylesListView;
    @Getter
    private ProgressBar uploadProgressBar;

    private Map<String,List<String>> driveInfo = new HashMap<>();
    private String selectedDrive = "USER";
    private String selectedFolder = "SONG";

    private void setupDrivesInfo(List<String> midiList, List<String> wavList) {
        KeyboardUtil keyboardUtil = new KeyboardUtil();

        try {
            Keyboard kb = keyboardUtil.getDrives();

            // handling midi
            for (int i = 0; i < midiList.size(); i += 2) {
                String drive = midiList.get(i);
                String folder = midiList.get(i+1);

                kb.getDrives().stream().filter(d -> d.getName().equalsIgnoreCase(drive)).forEach(d -> {
                    d.getFolders().stream().filter(f -> f.getName().equalsIgnoreCase(folder)).forEach(f -> {
                        driveInfo.computeIfAbsent(d.getName(), k -> new ArrayList<>());
                        driveInfo.get(d.getName()).add(f.getName());
                    });
                });
            }

            // handling wav
            for (int i = 0; i < wavList.size(); i += 2) {
                String drive = wavList.get(i);
                String folder = wavList.get(i+1);

                kb.getDrives().stream().filter(d -> d.getName().equalsIgnoreCase(drive)).forEach(d -> {
                    d.getFolders().stream().filter(f -> f.getName().equalsIgnoreCase(folder)).forEach(f -> {
                        driveInfo.computeIfAbsent(d.getName(), k -> new ArrayList<>());
                        driveInfo.get(d.getName()).add(f.getName());
                    });
                });
            }
        } catch (Exception e) {
            System.out.println("Exception: " + e.getMessage());
        }

        System.out.println("BREAKIE");
    }

    private void setupDriveInfo() {
        String midi = AppProperties.getInstance().getPropertyAsString(PropertyKeys.KEYBOARD_MIDI, null);
        String wav = AppProperties.getInstance().getPropertyAsString(PropertyKeys.KEYBOARD_WAV, null);

        List<String> midiList = new ArrayList<>();
        if (midi != null) {
            midiList.addAll(Arrays.asList(midi.split(",")));
        }

        List<String> wavList = new ArrayList<>();
        if (wav != null) {
            wavList.addAll(Arrays.asList(wav.split(",")));
        }

        setupDrivesInfo(midiList, wavList);
    }

    private AtomicReference<String> arAudioType = new AtomicReference<>("midi");

    private void buildPane() {
        logger.debug("Building {}", getId());

        setupDriveInfo();

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select a file");

        int row = 0;

        stylesListView = new ListView<>();
        stylesListView.setMaxWidth(Double.MAX_VALUE);
        stylesListView.setMaxHeight(VIEW_HEIGHT);
        stylesListView.setPrefHeight(VIEW_HEIGHT);
        add (stylesListView, 0, row, 10, 2);
        setStyleFiles(stylesListView);

        stylesListView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
           if (newValue != null) {
               selectedKeyboardStyleFile = newValue;
           }
        });

        // style uploading
        row += 2;

        Label styleInfoLabel = new Label("Available style files");
        add (styleInfoLabel, 0, row);

        row += 1;
        Button loadStyleFileButton = new Button("Load Style ...");
        loadStyleFileButton.setOnAction(event -> {
            fileChooser.getExtensionFilters().clear();
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("STYLE", "*.sty")
            );

            if (AppInfo.INSTANCE.getWorkingDir() != null) {
                fileChooser.setInitialDirectory(new File(AppInfo.INSTANCE.getWorkingDir()));
            }
            File selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());
            styleSelected = false;
            if (selectedFile != null) {
                styleFileProperty.set(selectedFile.getAbsolutePath());
                styleSelected = true;
            } else {
                styleFileProperty.set(null);
            }
            styleUploadPropertyDisabled.set(!styleSelected);
        });
        add (loadStyleFileButton, 0, row);

        Label styleFilenameLabel = new Label();
        styleFilenameLabel.textProperty().bind(styleFileProperty);
        styleFilenameLabel.textProperty().bind(
                styleFileProperty.map(path -> path != null ? FilenameUtils.getBaseName(path) : "")
        );
        add (styleFilenameLabel, 2, row, 5, 1);

        ImageButton uploadStyleButton = new ImageButton("icons/upload-up.png", 100, 35);
        uploadStyleButton.disableProperty().bindBidirectional(styleUploadPropertyDisabled);
        add (uploadStyleButton, 8, row, 2, 1);

        uploadStyleButton.setOnAction(event -> {
            NameDialog nameDialog = new NameDialog("style", selectedKeyboardStyleFile);
            Optional<String> styleName = nameDialog.showAndWait();
            if (styleName.isPresent()) {
                if (styleFiles.contains(styleName.get())) {
                    if (DialogFactory.getInstance().renderConfirmationDialog("File exists ...", "Overwrite ?")) {
                        uploadStyleFile(selectedKeyboardStyleFile, styleFileProperty.get());
                    }
                } else {
                    uploadStyleFile(styleName.get(), styleFileProperty.get());
                }
            }
        });

        // audio uploading
        ListView<String> audioListView = new ListView<>();

        row += 1;

        Button loadAudioFileButton = new Button("Load Audio ...");
        loadAudioFileButton.setOnAction(event -> {
            if (AppInfo.INSTANCE.getWorkingDir() != null) {
                fileChooser.setInitialDirectory(new File(AppInfo.INSTANCE.getWorkingDir()));
            }

            File selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());
            audioSelected = false;
            if (selectedFile != null) {
                audioFileProperty.set(selectedFile.getAbsolutePath());
                audioSelected = true;
            } else {
                audioFileProperty.set(null);
            }
            audioUploadPropertyDisabled.set(!audioSelected);
        });
        add (loadAudioFileButton, 0, row);

        Label audioFilenameLabel = new Label();
        audioFilenameLabel.textProperty().bind(
                audioFileProperty.map(path -> path != null ? FilenameUtils.getBaseName(path) : "")
        );
        add (audioFilenameLabel, 2, row, 5, 1);

        ImageButton uploadAudioButton = new ImageButton("icons/upload-down.png", 100, 35);
        uploadAudioButton.disableProperty().bindBidirectional(audioUploadPropertyDisabled);
        add (uploadAudioButton, 8, row, 2, 1);
        uploadAudioButton.setOnAction(event -> {
            NameDialog nameDialog = new NameDialog(arAudioType.get(), selectedKeyboardAudioFile);
            Optional<String> songName = nameDialog.showAndWait();
            if (songName.isPresent()) {
                if (audioFiles.contains(songName.get())) {
                    if (DialogFactory.getInstance().renderConfirmationDialog("File exists ...", "Overwrite ?")) {
                        uploadAudioFile(selectedDrive, selectedFolder, selectedKeyboardAudioFile, audioFileProperty.get(), audioListView);
                    }
                } else {
                    uploadAudioFile(selectedDrive, selectedFolder, songName.get(), audioFileProperty.get(), audioListView);
                }
            }
        });

        // audio checkboxes
        row += 1;
        int col = 0;

        ToggleGroup group = new ToggleGroup();

        for (String drive: driveInfo.keySet()) {
            for (String folder: driveInfo.get(drive)) {
                String name = drive + "\\" + folder;
                RadioButton radioButton = new RadioButton(name);
                radioButton.setId(name);
                radioButton.setToggleGroup(group);
                radioButton.setSelected(name.equals(selectedDrive + "\\" + selectedFolder));
                radioButton.setOnAction(event -> {
                    String[] parts = ((RadioButton)event.getSource()).getId().split("\\\\");
                    selectedDrive = parts[0];
                    selectedFolder = parts[1];

                    FileChooser.ExtensionFilter filter = new FileChooser.ExtensionFilter("MIDI", "*.mid");
                    arAudioType.set("midi");
                    if (selectedFolder.equalsIgnoreCase("AUDIO")) {
                        arAudioType.set("wav");
                        filter = new FileChooser.ExtensionFilter("WAV", "*.wav");
                    }
                    fileChooser.getExtensionFilters().clear();
                    fileChooser.getExtensionFilters().add(filter);

                    updateAudioInfoLabel();
                    uploadAudioFiles(selectedDrive, selectedFolder, audioListView);
                });
                add (radioButton, col, row, 1, 1);
                col += 2;
            }
        }

        // audio list
        row += 1;

        Label audioInfoLabel = new Label("Available " + arAudioType.get() + " files");
        audioInfoLabel.setId("AudioInfoLabel");
        add (audioInfoLabel, 0, row);

        row += 1;

        audioListView.setMaxWidth(Double.MAX_VALUE);
        audioListView.setMaxHeight(Double.MAX_VALUE);
        audioListView.setPrefHeight(VIEW_HEIGHT);
        GridPane.setVgrow(audioListView, Priority.ALWAYS); // Force the GridPane to give extra space to this ListView
        add(audioListView, 0, row, 10, 3);

        uploadAudioFiles(selectedDrive, selectedFolder, audioListView);

        audioListView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                selectedKeyboardAudioFile = newValue;
            }
        });

        uploadProgressBar = new ProgressBar(0);
        uploadProgressBar.setPrefSize(300, 25);
        uploadProgressBar.setMaxSize(300, 25);
        uploadProgressBar.setVisible(false);
/*
        GridPane.setHalignment(uploadProgressBar, HPos.CENTER);
        GridPane.setValignment(uploadProgressBar, VPos.CENTER);
        add(uploadProgressBar, 0, 0, 10, 10);
*/
        logger.debug("Built {}", getId());
    }

    private void updateAudioInfoLabel() {
        Label audioInfoLabel = (Label)lookup("#AudioInfoLabel");
        audioInfoLabel.setText("Available " + arAudioType.get() + " files");
    }

    private void setStyleFiles(ListView<String> listView) {
        try {
            KeyboardUtil utils = new KeyboardUtil();
            styleFiles = utils.getStyleFiles().stream()
                    .sorted(
                            Comparator.comparing((String s) -> s.matches("^\\d+.*") ? 0 : 1) // 1. Numbered files first
                                    .thenComparing(s -> s.matches("^\\d+.*")
                                            ? new BigInteger(s.replaceAll("^(\\d+).*", "$1"))
                                            : BigInteger.ZERO)                                       // 2. Sort by leading number
                                    .thenComparing(String.CASE_INSENSITIVE_ORDER)                // 3. Sort alphabetically
                    )
                    .toList();
            listView.getItems().clear();
            listView.getItems().addAll(styleFiles);
        } catch (Exception e) {
            styleFiles = new ArrayList<>();
            listView.getItems().clear();
            listView.getItems().addAll(styleFiles);
        }
    }

    private void uploadAudioFiles(String fromDrive, String fromFolder, ListView<String> listView) {
        try {
            KeyboardUtil utils = new KeyboardUtil();
            audioFiles = utils.getFiles(fromDrive, fromFolder).stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
            listView.getItems().setAll(audioFiles);
        } catch (Exception e) {
            System.out.println("Exception");
        }
    }

/*    private void setMidiFiles(ListView<String> listView) {
        try {
            KeyboardUtil utils = new KeyboardUtil();
            midiFiles = utils.getSongFiles().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
            listView.getItems().addAll(midiFiles);
        } catch (Exception e) {
            listView.getItems().addAll(new ArrayList<>());
        }
    }
*/
    private void uploadStyleFile(String styleName, String selectedStyleFile) {
        if (AppInfo.INSTANCE.getSelectedDevice() == null) {
            DialogFactory.getInstance().renderWarningDialog("No device selected");
        } else {
            Task<Void> uploadTask = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    KeyboardUtil utils = new KeyboardUtil();

                    utils.uploadStyle(selectedStyleFile, styleName, this::updateProgress);

                    return null;
                }
            };

            uploadProgressBar.progressProperty().bind(uploadTask.progressProperty());
            uploadProgressBar.visibleProperty().bind(uploadTask.runningProperty());

            this.disableProperty().bind(uploadTask.runningProperty());

            uploadTask.setOnSucceeded(e -> {
                this.disableProperty().unbind();
                this.setDisable(false);

                Registry.getInstance().showStatus("Upload Success");

                setStyleFiles(stylesListView);
            });

            uploadTask.setOnFailed(e -> {
                this.disableProperty().unbind();
                this.setDisable(false);

                Throwable ex = uploadTask.getException();
                logger.error("Upload failed: {}", ex.getMessage());
                Registry.getInstance().showStatus("Upload failed: " + ex.getMessage());
            });

            Thread uploadThread = new Thread(uploadTask);
            uploadThread.setDaemon(true);
            uploadThread.start();
        }
    }

    private void uploadAudioFile(String drive, String folder, String audioName, String selectedAudioFile, ListView<String> view) {
        String extension;
        boolean valid = false;
        System.out.println("Uploading audio file");

        if (AppInfo.INSTANCE.getSelectedDevice() == null) {
            extension = ".xxx";
            DialogFactory.getInstance().renderWarningDialog("No device selected");
        } else {
            if (arAudioType.get().equalsIgnoreCase("WAV")) {
                extension = ".wav";
                valid = WavValidator.isValidKeyboardWav(new File(selectedAudioFile));
            } else {
                extension = ".mid";
                valid = MidiValidator.isValidMidiFile(new File(selectedAudioFile));
            }
        }

        if (! valid) {
            DialogFactory.getInstance().renderErrorDialog(capitalize(arAudioType.get()) + " is invalid");
        } else {
            Task<Void> uploadTask = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    System.out.println("UPLOADING");
                    KeyboardUtil utils = new KeyboardUtil();

                    utils.uploadFile(drive, folder, selectedAudioFile, audioName, this::updateProgress, extension);

                    return null;
                }
            };

            uploadProgressBar.progressProperty().bind(uploadTask.progressProperty());
            uploadProgressBar.visibleProperty().bind(uploadTask.runningProperty());

            this.disableProperty().bind(uploadTask.runningProperty());

            uploadTask.setOnSucceeded(e -> {
                this.disableProperty().unbind();
                this.setDisable(false);

                Registry.getInstance().showStatus("Upload Success");

                uploadAudioFiles(selectedDrive, selectedFolder, view);
            });

            uploadTask.setOnFailed(e -> {
                this.disableProperty().unbind();
                this.setDisable(false);

                Throwable ex = uploadTask.getException();
                logger.error("Upload failed: {}", ex.getMessage());
                Registry.getInstance().showStatus("Upload failed: " + ex.getMessage());
            });

            Thread uploadThread = new Thread(uploadTask);
            uploadThread.setDaemon(true);
            uploadThread.start();
        }
    };

    private void uploadMidiFile(String songName, String selectedMidiFile) {
        if (AppInfo.INSTANCE.getSelectedDevice() == null) {
            DialogFactory.getInstance().renderWarningDialog("No device selected");
        } else {
            Task<Void> uploadTask = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    KeyboardUtil utils = new KeyboardUtil();

                    utils.uploadSong(selectedMidiFile, songName, this::updateProgress);

                    return null;
                }
            };

            uploadProgressBar.progressProperty().bind(uploadTask.progressProperty());
            uploadProgressBar.visibleProperty().bind(uploadTask.runningProperty());

            this.disableProperty().bind(uploadTask.runningProperty());

            uploadTask.setOnSucceeded(e -> {
                this.disableProperty().unbind();
                this.setDisable(false);

                Registry.getInstance().showStatus("Upload Success");
                // Optioneel: ververs hier je styleFiles / midiFiles ListView
            });

            uploadTask.setOnFailed(e -> {
                this.disableProperty().unbind();
                this.setDisable(false);

                Throwable ex = uploadTask.getException();
                logger.error("Upload failed: {}", ex.getMessage());
                Registry.getInstance().showStatus("Upload failed: " + ex.getMessage());
            });

            Thread uploadThread = new Thread(uploadTask);
            uploadThread.setDaemon(true);
            uploadThread.start();
        }
    }
}
