package scenes.voice;

import entity.NameEntity;
import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import fx.component.ComboValuePane;
import fx.component.LightIndicatorButton;
import fx.dialog.DialogFactory;
import javafx.beans.property.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.Util;
import util.app.AppInfo;
import util.midi.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static util.Util.setPaneBackground;

public class VoicePlayPane extends HBox {
    private static final Logger logger = LoggerFactory.getLogger(VoicePlayPane.class);

    private final MidiHelper midiHelper = MidiHelper.getInstance();
    private final MultiMidiPlayer midiPlayer = MultiMidiPlayer.getInstance();

    // TODO MidiFileInfo must still be filled in

    public VoicePlayPane() {
        super();

        setId("VoicePlayPane");

        setAlignment(Pos.CENTER_LEFT);
        setSpacing(10);

        setPadding(new Insets(5));
    }

    private VoiceResultPane parent;
    public VoicePlayPane(VoiceResultPane owner, double height) {
        this();

        this.parent = owner;

        Util.setPaneHeightAsPercentage(this, owner, height);

        setPaneBackground(this);

        if (AppInfo.INSTANCE.getMidiToPlay() != null) {
            dsFilename.set(FilenameUtils.removeExtension(AppInfo.INSTANCE.getMidiToPlay().getName()));
        }

        buildPane();
    }

    private final StringProperty dsFilename = new SimpleStringProperty("<No file loaded>");

    private final BooleanProperty dsEnabled = new SimpleBooleanProperty(true);
    private final BooleanProperty dsLoop = new SimpleBooleanProperty(true);
    private final ObjectProperty<NameEntity> dsValue = new SimpleObjectProperty<>();

    private void buildPane() {
        logger.debug("building {}", getId());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select a MIDI file");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("MIDI", "*.mid")
        );

        LightIndicatorButton playButton = new LightIndicatorButton("Play", 40, "red", null);
        setupPlayHandler(playButton);

        ComboValuePane markerSelectValuePane = new ComboValuePane(this, "🚩", dsValue, dsEnabled, new ArrayList<>(MidiUtil.extractMarkers(midiPlayer.getMidiEvents())), null, 20, 80, 2);
        dsValue.addListener((observable, oldValue, newValue) -> {
            MidiEventInfo event = (MidiEventInfo) newValue;

            if (event != null) {
                if (event.getName().equalsIgnoreCase(" ")) {
                    dsLoop.set(false);
                    dsValue.set(null);
                } else {
                    dsLoop.set(true);
                }

                if (midiPlayer.isPlaying()) {
                    midiPlayer.stop(false, false);
                    midiPlayer.playFrom(event.getTick());
                }
            }
        });

        CheckBox loopCheckBox = new CheckBox("Loop");
        loopCheckBox.selectedProperty().bindBidirectional(dsLoop);
//        loopCheckBox.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Button load = new Button("Load...");
        load.setOnAction(e -> {
            if (AppInfo.INSTANCE.getWorkingDir() != null) {
                fileChooser.setInitialDirectory(new File(AppInfo.INSTANCE.getWorkingDir()));
            }
            File selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());
            if (selectedFile != null) {
                AppInfo.INSTANCE.setMidiToPlay(selectedFile);

                MidiFileInfo midiFileInfo = MidiUtil.processMidiFile(selectedFile, 0);
                midiPlayer.setMidiFileInfo(midiFileInfo);
                midiPlayer.setSequenceToPlay(MidiUtil.getSequence());
                midiPlayer.setMidiEvents(new ArrayList<>(MidiFileProcessor.getEvents()));

                getVoiceResultPane().getVoiceListPane().defineVoices();

                dsFilename.set(FilenameUtils.removeExtension(selectedFile.getName()));

                List<MidiEventInfo> markers = MidiUtil.extractMarkers(midiPlayer.getMidiEvents());

                markerSelectValuePane.updateComboValues(new ArrayList<>(markers));
                getVoiceResultPane().getVoiceListPane().defineVoices();
            }
        });

        Label fileName = new Label();
        fileName.textProperty().bindBidirectional(dsFilename);

        fileName.setMaxWidth(Double.MAX_VALUE);

        getChildren().addAll(playButton, load, fileName, spacer, markerSelectValuePane, loopCheckBox);

        logger.debug("built {}", getId());
    }

    private void setupPlayHandler(LightIndicatorButton playBtn) {
        if (midiPlayer.isPlaying()) {
            playBtn.setSelected(true);
        }

        midiPlayer.setChannelIndicators(midiHelper.getLedMap());

        midiPlayer.setOnSuccessHandler((Boolean) -> playBtn.setSelected(false));

        playBtn.setOnAction(e -> {
            if (midiPlayer.isPlaying()) {
                midiPlayer.stop(false, false);
            } else {
                if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                    DialogFactory.getInstance().renderErrorDialog("No device selected");
                    playBtn.setSelected(false);
                } else {
                    if (midiPlayer.getMidiEvents() == null || midiPlayer.getMidiEvents().isEmpty()) {
                        DialogFactory.getInstance().renderInformationDialog("No MIDI selected");
                        playBtn.setSelected(false);
                    } else {
                        if (dsValue.get() != null) {
                            MidiEventInfo event = (MidiEventInfo)dsValue.get();
                            if (dsLoop.get()) {
                                midiPlayer.loopFrom(event.getTick());
                            } else {
                                midiPlayer.playFrom(event.getTick());
                            }
                        } else {
                            midiPlayer.play();
                        }
                    }
                }
            }
        });
    }

    // ACCESSORS
    public VoiceResultPane getVoiceResultPane() {
        return parent;
    }
}
