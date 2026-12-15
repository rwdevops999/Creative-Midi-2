package scenes.eventlist.editor;

import entity.midi.MidiEventInfo;
import fx.dialog.DialogFactory;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.apache.commons.io.FilenameUtils;
import org.controlsfx.control.Notifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.AppNotifications;
import util.app.AppInfo;
import util.midi.MidiFileWriter;
import util.midi.MultiMidiPlayer;

import javax.sound.midi.Sequence;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedList;
import java.util.Queue;

import static util.Util.*;

public class FileHandlerPane extends HBox {
    private static final Logger logger = LoggerFactory.getLogger(FileHandlerPane.class);

    private final MultiMidiPlayer midiPlayer = MultiMidiPlayer.getInstance();

    public FileHandlerPane() {
        super();

        setId("FileHandlerPane");

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(5);

        setFillHeight(false);

        setPadding(new Insets(0, 5, 0, 5));
    }

    private EventListEditorPane parent;
    public FileHandlerPane(EventListEditorPane owner) {
        this();

        this.parent = owner;

        setPaneBackgroundWithColor(this, Color.DARKGRAY.darker());

        buildPane();
    }

    private final BooleanProperty saveButtonDisabled = new SimpleBooleanProperty(true);
    private final BooleanProperty play_continueButtonDisabled = new SimpleBooleanProperty(true);
    private final BooleanProperty stopButtonDisabled = new SimpleBooleanProperty(true);
    private final BooleanProperty dsAllChannelsSelected = new SimpleBooleanProperty(false);

    private File selectedFile = null;
    private final StringProperty fileName = new SimpleStringProperty("<no file>");

    private final StringProperty dsPlayContinueText = new SimpleStringProperty((AppInfo.INSTANCE.isMidiPlaying() ? "⏸" : "▶️").replaceAll("[\\uFE00-\\uFE0F]", ""));

    private  void buildPane() {
        logger.debug("Building {}", getId());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label staticFileLabel = new Label("MIDI");
        getChildren().add(staticFileLabel);

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select a MIDI file");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("MIDI", "*.mid")
        );

        Button fileSelectButton = new Button("Upload ...");
        fileSelectButton.setMaxHeight(Button.USE_PREF_SIZE);
        fileSelectButton.setOnAction(e -> {
            if (AppInfo.INSTANCE.getWorkingDir() != null) {
                fileChooser.setInitialDirectory(new File(AppInfo.INSTANCE.getWorkingDir()));
            }
            selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());

            if (selectedFile != null) {
                dsAllChannelsSelected.set(false);
                midiPlayer.setMuteChannels(true);

                fileName.set(FilenameUtils.removeExtension(selectedFile.getName()));
                AppInfo.INSTANCE.setMidiToPlay(selectedFile);

                getEventListEditorPane().processFile(selectedFile);

                play_continueButtonDisabled.set(false);
            }
        });
        getChildren().add(fileSelectButton);

        Button fileSaveButton = new Button("Save");
        fileSaveButton.disableProperty().bind(saveButtonDisabled);
        fileSaveButton.setOnAction(e -> handleSaveFile());
        getChildren().add(fileSaveButton);

        getChildren().add(spacer);
        Button playcontinueButton = new Button();
        playcontinueButton.textProperty().bind(dsPlayContinueText);
        playcontinueButton.disableProperty().bind(play_continueButtonDisabled);

        midiPlayer.setOnSuccessHandler(null);
        midiPlayer.setOnInterruptHandler((Boolean) -> {
            dsPlayContinueText.set("▶");
            AppInfo.INSTANCE.setMidiPlaying(false);
            stopButtonDisabled.set(true);
        });

        playcontinueButton.setOnAction(e -> {
            boolean isMidiPlaying = AppInfo.INSTANCE.isMidiPlaying();
            if (! isMidiPlaying) {
                dsPlayContinueText.set("⏸");

                if (midiPlayer.isPaused()) {
                    midiPlayer.resume();
                } else {
                    if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                        DialogFactory.getInstance().renderWarningDialog("No device selected");
                        dsPlayContinueText.set("▶");
                        AppInfo.INSTANCE.setMidiPlaying(false);
                        stopButtonDisabled.set(true);
                        return;
                    } else {
                        getEventListEditorPane().getFileEditorPane().playMidi();
                    }
                }

                stopButtonDisabled.set(false);
                AppInfo.INSTANCE.setMidiPlaying(true);
            } else {
                midiPlayer.pause();
                dsPlayContinueText.set("▶");
                AppInfo.INSTANCE.setMidiPlaying(false);
            }
        });

        Button stopButton = new Button("⏹");
        stopButton.disableProperty().bind(stopButtonDisabled);

        stopButton.setOnAction(e -> {
            dsPlayContinueText.set("▶");
            stopButtonDisabled.set(true);
            midiPlayer.stop(false);
        });

        getChildren().addAll(playcontinueButton, stopButton);

        CheckBox allChannels = new CheckBox("All channels");
        allChannels.selectedProperty().bindBidirectional(dsAllChannelsSelected);
        allChannels.setOnAction(e -> {
            midiPlayer.setMuteChannels(! allChannels.isSelected());
            dsAllChannelsSelected.set(allChannels.isSelected());
        });

        allChannels.disableProperty().bind(play_continueButtonDisabled);
        getChildren().add(allChannels);

        checkForExistingEvents();

        logger.debug("Built {}", getId());
    }

    private void checkForExistingEvents() {
        if (midiPlayer.getMidiEvents() != null && !midiPlayer.getMidiEvents().isEmpty()) {
            currentEvents = new LinkedList<>(midiPlayer.getMidiEvents());
            currentSequence = midiPlayer.getSequenceToPlay();
            if (midiPlayer.isPlaying()) {
                dsPlayContinueText.set("⏸");
                stopButtonDisabled.set(false);
            }

            Platform.runLater(() -> {
                getEventListEditorPane().getFileInfoPane().setFileInfo(midiPlayer.getMidiFileInfo());
                getEventListEditorPane().getFileEditorPane().setEventInfo(currentSequence, currentEvents);
                play_continueButtonDisabled.set(false);
            });
        }
    }

    private LinkedList<MidiEventInfo> currentEvents = null;
    private Sequence currentSequence = null;
    public void setEventInfo(Sequence sequence, Queue<MidiEventInfo> events) {
        currentEvents = new LinkedList<>(events);
        currentSequence = sequence;

        if (! midiPlayer.isPlaying()) {
            midiPlayer.setSequenceToPlay(sequence);
            midiPlayer.setMidiEvents(currentEvents);
        }
    }

    private void stopMidiIfPlaying() {
        if (AppInfo.INSTANCE.isMidiPlaying()) {
            play_continueButtonDisabled.set(false);
            stopButtonDisabled.set(true);

            midiPlayer.stop(false);
            dsPlayContinueText.set("▶".replaceAll("[\\uFE00-\\uFE0F]", ""));
            AppInfo.INSTANCE.setMidiPlaying(false);
        }
    }

    public void updateSequence(Sequence sequence) {
        stopMidiIfPlaying();

        midiPlayer.setSequenceToPlay(sequence);
    }

    public void setFileHasChanged() {
        saveButtonDisabled.set(false);
    }

    public void handleSaveFile() {
        if (selectedFile != null) {
            String workPath = AppInfo.INSTANCE.getWorkingDir();

            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
            String timestamp = LocalDateTime.now().format(formatter);
            String newFilename = insertTimestamp(selectedFile.getName(), timestamp);

            String newMidiFilename = workPath + "/" + newFilename;

            File file = new File(newMidiFilename);
            try {
                MidiFileWriter writer = new MidiFileWriter();
                writer.writeMidi(currentSequence, file);
                AppNotifications.showNotification("File Saved", "Saved the midi file to '" +  newMidiFilename + "'");
                AppInfo.INSTANCE.setMidiFileChanged(false);
            } catch (Exception e) {
                logger.error("Exception. CAUSE {}", e.getMessage());
            }
        }
    }

    // ACCESSORS
    public EventListEditorPane getEventListEditorPane() {
        return this.parent;
    }
}
