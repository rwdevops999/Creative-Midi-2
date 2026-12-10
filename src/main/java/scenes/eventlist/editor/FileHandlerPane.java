package scenes.eventlist.editor;

import entity.midi.MidiEventInfo;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.apache.commons.io.FilenameUtils;
import org.controlsfx.control.Notifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.Util;
import util.app.AppInfo;
import util.midi.MidiFileWriter;
import util.midi.MultiMidiPlayer;
import util.properties.AppProperties;

import javax.sound.midi.Sequence;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

import static util.Util.*;
import static util.app.colors.ColorScheme.getColor;
import static util.properties.PropertyKeys.WORK_DIR;

public class FileHandlerPane extends HBox {
    private static final Logger logger = LoggerFactory.getLogger(FileHandlerPane.class);

    private MultiMidiPlayer midiPlayer = MultiMidiPlayer.getInstance();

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
    private final BooleanProperty playcontinueButtonDisabled = new SimpleBooleanProperty(true);
    private final BooleanProperty stopButtonDisabled = new SimpleBooleanProperty(true);

    private Boolean fileLoaded = false;

    private File selectedFile = null;
    private final StringProperty fileName = new SimpleStringProperty("<no file>");

    private StringProperty dsPlayContinueText = new SimpleStringProperty((AppInfo.INSTANCE.isMidiPlaying() ? "⏸" : "▶️").replaceAll("[\\uFE00-\\uFE0F]", ""));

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
                fileName.set(FilenameUtils.removeExtension(selectedFile.getName()));
                AppInfo.INSTANCE.setMidiToPlay(selectedFile);

                fileLoaded = true;

                getEventListEditorPane().processFile(selectedFile);

                playcontinueButtonDisabled.set(false);
            }
        });
        getChildren().add(fileSelectButton);

        Button fileSaveButton = new Button("Save");
        fileSaveButton.disableProperty().bind(saveButtonDisabled);
        fileSaveButton.setOnAction(e -> {
            handleSaveFile();
        });
        getChildren().add(fileSaveButton);

        getChildren().add(spacer);
        Button playcontinueButton = new Button();
        playcontinueButton.textProperty().bind(dsPlayContinueText);
        playcontinueButton.disableProperty().bind(playcontinueButtonDisabled);

        playcontinueButton.setOnAction(e -> {
            boolean isMidiPlaying = AppInfo.INSTANCE.isMidiPlaying();
            if (! isMidiPlaying) {
                dsPlayContinueText.set("⏸");

                if (midiPlayer.isPaused()) {
                    midiPlayer.resume();
                } else {
                    getEventListEditorPane().getFileEditorPane().playMidi();
                }

                stopButtonDisabled.set(false);
                AppInfo.INSTANCE.setMidiPlaying(true);
            } else {
                midiPlayer.pause();
                dsPlayContinueText.set("▶");
                AppInfo.INSTANCE.setMidiPlaying(false);
            }
/*
            isMidiPlaying = getEventListEditorPane().getFileEditorPane().playMidi(! isMidiPlaying);
            AppInfo.INSTANCE.setEventlistMidiPlaying(isMidiPlaying);
            playcontinueButton.setText((isMidiPlaying ? "⏸" : "▶️").replaceAll("[\\uFE00-\\uFE0F]", ""));
*/
/*            if (!isMidiPlaying) {
                playDisable.set(! fileLoaded);
            } */
        });

        Button stopButton = new Button("⏹");
        stopButton.disableProperty().bind(stopButtonDisabled);

        stopButton.setOnAction(e -> {
            System.out.println("LET's Stop");
            dsPlayContinueText.set("▶");
            stopButtonDisabled.set(true);
            midiPlayer.stop();
        });

        getChildren().addAll(playcontinueButton, stopButton);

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
//                midiPlayer.stop();
//                dsPlayContinueText.set("▶");
            }

            Platform.runLater(() -> {
                getEventListEditorPane().getFileInfoPane().setFileInfo(midiPlayer.getMidiFileInfo());
                getEventListEditorPane().getFileEditorPane().setEventInfo(currentSequence, currentEvents);
                playcontinueButtonDisabled.set(false);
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

//        stopMidiIfPlaying();
    }

    private void stopMidiIfPlaying() {
        if (AppInfo.INSTANCE.isMidiPlaying()) {
            playcontinueButtonDisabled.set(false);
            stopButtonDisabled.set(true);

            midiPlayer.stop();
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
                Notifications.create()
                        .title("File Saved")
                        .text("Saved the midi file to '" +  newMidiFilename + "'")
                        .hideAfter(Duration.seconds(3)) // Automatically hides after 5 seconds
                        .position(Pos.TOP_LEFT)     // Set corner position on screen
                        .showInformation();
                AppInfo.INSTANCE.setMidifileChanged(false);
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
