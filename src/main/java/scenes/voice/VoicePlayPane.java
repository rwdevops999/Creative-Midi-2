package scenes.voice;

import entity.NameEntity;
import entity.midi.Midi;
import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import entity.voice.Patch;
import fx.component.ChannelIndicator;
import fx.component.ComboValuePane;
import fx.component.LightIndicatorButton;
import fx.dialog.DialogFactory;
import javafx.beans.property.*;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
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
import scenes.base.Base;
import scenes.base.BaseClosePane;
import util.Util;
import util.app.AppInfo;
import util.midi.*;
import util.voice.receiver.MultiChannelMidiReceiver;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static util.Util.setPaneBackground;
import static util.app.colors.ColorScheme.getColor;

public class VoicePlayPane extends HBox {
    private static final Logger logger = LoggerFactory.getLogger(VoicePlayPane.class);

    private MidiHelper midiHelper = MidiHelper.getInstance();
    private MultiMidiPlayer midiPlayer = MultiMidiPlayer.getInstance();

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

    private StringProperty dsFilename = new SimpleStringProperty("<No file loaded>");
    private File selectedFile = null;

    private BooleanProperty dsEnabled = new SimpleBooleanProperty(true);
    private BooleanProperty dsLoop = new SimpleBooleanProperty(true);
    private ObjectProperty<NameEntity> dsValue = new SimpleObjectProperty<>();

    private LightIndicatorButton playButton;
    private void buildPane() {
        logger.debug("building {}", getId());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select a MIDI file");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("MIDI", "*.mid")
        );

        playButton = new LightIndicatorButton("Play", 40, "red", null);
        setupPlayHandler(playButton);

        ComboValuePane markerSelectValuePane = new ComboValuePane(this, "🚩", dsValue, dsEnabled, new ArrayList<>(MidiUtil.extractMarkers(midiPlayer.getMidiEvents())), null, 20, 80, 2);
        dsValue.addListener((observable, oldValue, newValue) -> {
            MidiEventInfo event = (MidiEventInfo) newValue;

            if (event.getName().equalsIgnoreCase("All")) {
                dsLoop.set(false);
                dsValue.set(null);
            }

            if (midiPlayer.isPlaying()) {
                midiPlayer.stop();
                midiPlayer.playFrom(event.getTick());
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
            selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());

            if (selectedFile != null) {
                AppInfo.INSTANCE.setMidiToPlay(selectedFile);

                MidiFileInfo midiFileInfo = MidiUtil.processMidiFile(selectedFile);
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

/*    private void setupPlayHandler(LightIndicatorButton play) {
       Map<Integer, ChannelIndicator> ledMap = midiHelper.getLedMap();

        try (MultiChannelMidiReceiver multiChannelMidiReceiver = new MultiChannelMidiReceiver(ledMap)) {
            play.setOnAction((e) -> {
                MidiEventInfo marker = (MidiEventInfo) dsValue.get();
                final Long startTick;
                if (marker != null) {
                    startTick = marker.getTick();
                } else {
                    startTick = null;
                }

                if (play.isSelected()) {
                    if (AppInfo.INSTANCE.getMidiToPlay() != null) {
                        Map<Integer, Patch> patches = getVoiceResultPane().getVoiceListPane().getChannelPatches();
                        BaseClosePane closePane = ((Base)AppInfo.INSTANCE.getSpa()).getClosePane();
                        closePane.setActionHandler(event -> {
                            if (midiHelper.isMidiPlaying()) {
                                midiHelper.stopMidiFile(null);
                            }
                        });

                        for (Integer channel : patches.keySet()) {
                            Patch selectedPatch = patches.get(channel);
                            midiHelper.sendAsMidi(AppInfo.INSTANCE.getSelectedDevice(), channel, selectedPatch);
                        }

                        if (!midiHelper.playMidiFile(multiChannelMidiReceiver, play, startTick)) {
                            play.setSelected(false);
                        }
                    } else {
                        DialogFactory.getInstance().renderErrorDialog("No midi file selected to play");
                        play.setSelected(false);
                    }
                } else {
                    BaseClosePane closePane = ((Base)AppInfo.INSTANCE.getSpa()).getClosePane();
                    closePane.setActionHandler(null);
                    midiHelper.stopMidiFile(ledMap);
                }
            });
        }
    }
*/
    private void setupPlayHandler(LightIndicatorButton playBtn) {
        if (midiPlayer.isPlaying()) {
            playBtn.setSelected(true);
        }

        midiPlayer.setChannelIndicators(midiHelper.getLedMap());

        playBtn.setOnAction(e -> {
            if (midiPlayer.isPlaying()) {
                midiPlayer.stop();
            } else {
                if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                    DialogFactory.getInstance().renderErrorDialog("No device selected");
                } else {
                    if (midiPlayer.getMidiEvents() != null && ! midiPlayer.getMidiEvents().isEmpty()) {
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
                    } else {
                        DialogFactory.getInstance().renderInformationDialog("No MIDI selected");
                        playBtn.setSelected(false);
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
