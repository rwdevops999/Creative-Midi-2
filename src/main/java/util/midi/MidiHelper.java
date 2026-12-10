package util.midi;

import com.sun.jdi.ByteType;
import entity.device.DeviceInfo;
import entity.midi.Midi;
import entity.midi.MidiEventInfo;
import entity.voice.Patch;
import fx.component.ChannelIndicator;
import fx.dialog.DialogFactory;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.ToggleButton;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;
import util.eventhandlers.IThreadEventHandler;
import util.midi.eventprocessors.MetaProcessor;
import util.voice.receiver.MultiChannelMidiReceiver;

import javax.sound.midi.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static util.Constants.*;
import static util.app.colors.ColorScheme.getColor;
import static util.midi.EventKeyType.*;

public class MidiHelper {
    private static final Logger logger = LoggerFactory.getLogger(MidiHelper.class);

    private DeviceInfo dev = null;

    @Getter
    private static final MidiHelper instance = new MidiHelper();

    @Getter
    private final Map<Integer, ChannelIndicator> ledMap = new HashMap<>();
    @Getter
    private final Map<Integer, BooleanProperty> listen = new HashMap<>();

    private static final MidiWriter midiWriter = MidiWriter.getInstance();
    private static final MetaProcessor metaProcessor = MetaProcessor.getInstance();

    private MidiHelper() {
        dev = AppInfo.INSTANCE.getSelectedDevice();

        ledMap.put(CHANNEL_RIGHT1, new ChannelIndicator("Ch. 1", getColor("voice", "ledRed", "on"), getColor("voice", "ledRed", "off")));
        ledMap.put(CHANNEL_LEFT, new ChannelIndicator("Ch. 2", getColor("voice", "ledGreen", "on"), getColor("voice", "ledGreen", "off")));
        ledMap.put(CHANNEL_RIGHT2, new ChannelIndicator("Ch. 3",getColor("voice", "ledBlue", "on"), getColor("voice", "ledBlue", "off")));
        ledMap.put(CHANNEL_STYLE, new ChannelIndicator("Style", getColor("voice", "ledOrange", "on"), getColor("voice", "ledOrange", "off").darker()));

        listen.put(CHANNEL_RIGHT1, new SimpleBooleanProperty(true));
        listen.put(CHANNEL_LEFT, new SimpleBooleanProperty(true));
        listen.put(CHANNEL_RIGHT2, new SimpleBooleanProperty(true));
        listen.put(CHANNEL_STYLE, new SimpleBooleanProperty(true));
    }

    public boolean sendAsMidi(DeviceInfo dev, int channel, Patch patch) {
        boolean result = true;
        List<Midi> midiList = new ArrayList<>();

        try {
            Midi midi = new Midi("Bank Select MSB", channel, ShortMessage.CONTROL_CHANGE, 0x0, patch.getMsb());
//            midiWriter.send(dev, midi);
            midiList.add(midi);

            midi = new Midi("Bank Select LSB", channel, ShortMessage.CONTROL_CHANGE, 0x20, patch.getLsb());
//            midiWriter.send(dev, midi);
            midiList.add(midi);

            midi = new Midi("Program Change", channel, ShortMessage.PROGRAM_CHANGE, patch.getPc());
//            midiWriter.send(dev, midi);
            midiList.add(midi);

            midiWriter.sendBulk(dev, midiList);
        } catch (InvalidMidiDataException | MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
            result = false;
        }

         return result;
    }

    public IThreadEventHandler successHandler = new IThreadEventHandler() {
        @Override
        public void handle(ToggleButton button) {
            if (button != null) {
                button.setSelected(false);
            }
        }
    };

    public IThreadEventHandler interruptedHandler = new IThreadEventHandler() {
        @Override
        public void handle(ToggleButton button) {
            if (button != null) {
                button.setSelected(false);
            }
        }
    };

    public boolean playMidiFile (MultiChannelMidiReceiver multiChannelMidiReceiver, ToggleButton btn, Long fromTick) {
        boolean isPlaying = false;
        if (dev == null) {
            DialogFactory.getInstance().renderWarningDialog("No device selected");
        } else {
//            MidiDevice inputDevice = AppInfo.INSTANCE.getSelectedDevice().getMidiInputDevice();
            if (dev.getMidiInputDevice() == null) {
                DialogFactory.getInstance().renderWarningDialog("Input device not ready");
            } else {
                MidiPlayer.playMidi(successHandler, interruptedHandler, multiChannelMidiReceiver, btn, fromTick);
                isPlaying = true;
            }
        }

        return isPlaying;
    }

    public boolean isMidiPlaying() {
        return MidiPlayer.isPlaying();
    }

    public void stopMidiFile (Map<Integer, ChannelIndicator> midiChannelIndicators) {
        MidiPlayer.stopMidi(midiChannelIndicators);
    }

    @Getter
    private List<MidiEventInfo> markers = new ArrayList<>();

    public List<MidiEventInfo> extractMarkers() {
        File midi = AppInfo.INSTANCE.getMidiToPlay();
        markers = new ArrayList<>();

        if (midi != null) {
            try {
                Sequence sequence = MidiSystem.getSequence(midi);

                for (Track track : sequence.getTracks()) {
                    for (int i = 0; i < track.size(); i++) {
                        MidiEvent event = track.get(i);
                        MidiMessage message = event.getMessage();
                        long tick = MBTCalculator.convertTick(event.getTick());
                        MidiEventInfo midiEventInfo = new MidiEventInfo(tick, MBTCalculator.calculateMBT(tick), 0, event);

                        if (message instanceof MetaMessage metaMessage) {
                            midiEventInfo.setRootEventKey(META);

                            boolean isProcessed = metaProcessor.processMessage(metaMessage, midiEventInfo);
                            if (isProcessed) {
//                                if (midiEventInfo.getEventEventKey().equals(META_MARKER) || midiEventInfo.getEventEventKey().equals(META_TEMPO)) {
                                if (midiEventInfo.getEventEventKey().equals(META_MARKER)) {
                                    midiEventInfo.setName(midiEventInfo.getComment());
                                    markers.add(midiEventInfo);
                                }
                            }
                        }
                    }
                }
            } catch (InvalidMidiDataException | IOException e) {
                logger.error("Exception. CAUSE {}", e.getMessage());
            }
        }

        return markers;
    }

    public List<MidiEventInfo> getMidiEventInfoList() {
        File midi = AppInfo.INSTANCE.getMidiToPlay();
        List<MidiEventInfo> events = new ArrayList<>();

        if (midi != null) {
            try {
                Sequence sequence = MidiSystem.getSequence(midi);

                for (Track track : sequence.getTracks()) {
                    for (int i = 0; i < track.size(); i++) {
                        MidiEvent event = track.get(i);
                        long tick = MBTCalculator.convertTick(event.getTick());
                        MidiEventInfo midiEventInfo = new MidiEventInfo(tick, MBTCalculator.calculateMBT(tick), 0, event);
                        events.add(midiEventInfo);
                    }
                }
            } catch (InvalidMidiDataException | IOException e) {
                logger.error("Exception. CAUSE {}", e.getMessage());
            }
        }

        return events;
    }


    public void setVolumeToMax() {
        List<Midi> bulkMidis = new ArrayList<>();

        try {
            for (int i = 0; i < 16; i++) {
                bulkMidis.add(new Midi("volume", i, 0xB0, 0x07, 0x7F));
            }

            midiWriter.sendBulk(dev, bulkMidis);
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }

    }

    public void soundOff(int channel) {
        List<Midi> bulkMidis = new ArrayList<>();

        try {
            bulkMidis.add(new Midi("pitch wheel", channel, 0xE0, 0x0, 0x40));
            bulkMidis.add(new Midi("modulation wheel", channel, 0xB0, 0x01, 0x00));
//            bulkMidis.add(new Midi("volume", channel, 0xB0, 0x07, 0x7F));
            bulkMidis.add(new Midi("panning", channel, 0xB0, 0x0A, 0x40));
            bulkMidis.add(new Midi("sustain pedal", channel, 0xB0, 0x40, 0x00));
            bulkMidis.add(new Midi("sustenuto", channel, 0xB0, 0x42, 0x00));
            bulkMidis.add(new Midi("soft pedal", channel, 0xB0, 0x43, 0x00));
            bulkMidis.add(new Midi("all controllers off", channel, 0xB0, 0x79, 0x00));
            bulkMidis.add(new Midi("all notes off", channel, 0xB0, 0x7B, 0x00));
            bulkMidis.add(new Midi("all sound off", channel, 0xB0, 0x78, 0x00));

            midiWriter.sendBulk(dev, bulkMidis);
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    private Sequencer sequencer;
    public Sequencer playSequence(DeviceInfo dev, Sequence sequence) {
        try {
            sequencer = MidiSystem.getSequencer(false);
            sequencer.open();
            sequencer.getTransmitter().setReceiver(dev.getReceiver());

            if (!sequencer.isRunning()) {
                sequencer.setSequence(sequence);
                sequencer.setTickPosition(0); // Reset to beginning
                sequencer.start();
            }
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }

        return sequencer;
    }

    public void stopSequence(DeviceInfo dev) {
        if (sequencer != null && sequencer.isRunning()) {
            sequencer.stop();
            MidiWriter.getInstance().reset(dev);
        }
    }
}
