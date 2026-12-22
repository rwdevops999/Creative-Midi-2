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
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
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

import javax.sound.midi.MidiSystem;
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

    private Button playcontinueButton;
    private Polygon playIcon;
    private HBox pauseIcon;

    private Spinner<Integer> ch1OctaveSpinner;

    private  void buildPane() {
        logger.debug("Building {}", getId());

        playIcon = new Polygon(0.0, 0.0, 11.0, 6.5, 0.0, 13.0);
        playIcon.setFill(Color.web("#222222")); // Adjust to match your button text color (e.g., Color.WHITE for dark theme)

        Rectangle bar1 = new Rectangle(3.5, 13.0);
        Rectangle bar2 = new Rectangle(3.5, 13.0);
        bar1.setFill(Color.web("#222222"));
        bar2.setFill(Color.web("#222222"));
        pauseIcon = new HBox(3.0, bar1, bar2);
        pauseIcon.setAlignment(Pos.CENTER);

        Rectangle stopIcon = new Rectangle(12.0, 12.0);
        stopIcon.setFill(Color.web("#222222")); // Match your Play/Pause icon fill color

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label staticFileLabel = new Label("MIDI");
        getChildren().add(staticFileLabel);

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select a MIDI file");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("MIDI", "*.mid")
        );

        Button fileSelectButton = new Button("Load ...");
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

                int octaveOffset = ch1OctaveSpinner.getValue();
                getEventListEditorPane().processFile(selectedFile, octaveOffset);

                play_continueButtonDisabled.set(false);
                saveButtonDisabled.set(true);
            }
        });
        getChildren().add(fileSelectButton);

        ch1OctaveSpinner = new Spinner<>(-4, 4, 0);
        ch1OctaveSpinner.setPrefWidth(80);
        ch1OctaveSpinner.setEditable(true);

        HBox transposeBox = new HBox(8, new Label("Ch 1 Octave:"), ch1OctaveSpinner);
        transposeBox.setAlignment(Pos.CENTER_LEFT);

        getChildren().add(transposeBox);

        Button fileSaveButton = new Button("Save");
        fileSaveButton.disableProperty().bind(saveButtonDisabled);
        fileSaveButton.setOnAction(e -> handleSaveFile());
        getChildren().add(fileSaveButton);

        getChildren().add(spacer);

        playcontinueButton = new Button();
        playcontinueButton.setGraphic(playIcon);
        playcontinueButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
//        playcontinueButton.textProperty().bind(dsPlayContinueText);
        playcontinueButton.disableProperty().bind(play_continueButtonDisabled);
        playcontinueButton.setFocusTraversable(false);
//        playcontinueButton.setMinWidth(Region.USE_PREF_SIZE);
        playcontinueButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        playcontinueButton.setMinSize(32, 28); // Keeps button size identical when toggling!

        midiPlayer.setOnSuccessHandler(null);
        midiPlayer.setOnInterruptHandler((Boolean) -> {
            playcontinueButton.setGraphic(playIcon);
//            dsPlayContinueText.set("▶");
            AppInfo.INSTANCE.setMidiPlaying(false);
            stopButtonDisabled.set(true);
        });

        playcontinueButton.setOnAction(e -> {
            boolean isMidiPlaying = AppInfo.INSTANCE.isMidiPlaying();
            if (! isMidiPlaying) {
                playcontinueButton.setGraphic(pauseIcon);
//                dsPlayContinueText.set("⏸");

                if (midiPlayer.isPaused()) {
                    midiPlayer.resume();
                } else {
                    if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                        DialogFactory.getInstance().renderWarningDialog("No device selected");
                        playcontinueButton.setGraphic(playIcon);
//                        dsPlayContinueText.set("▶");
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
                playcontinueButton.setGraphic(playIcon);
//                dsPlayContinueText.set("▶");
                AppInfo.INSTANCE.setMidiPlaying(false);
            }
        });

        Button stopButton = new Button();
        stopButton.disableProperty().bind(stopButtonDisabled);
        stopButton.setGraphic(stopIcon);
        stopButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        stopButton.setFocusTraversable(false);
        stopButton.setMinSize(32, 28);

        stopButton.setOnAction(e -> {
            playcontinueButton.setGraphic(playIcon);
//            dsPlayContinueText.set("▶");
            stopButtonDisabled.set(true);
            midiPlayer.stop(false, false);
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
                playcontinueButton.setGraphic(pauseIcon);
//                dsPlayContinueText.set("⏸");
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

            midiPlayer.stop(false, false);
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
