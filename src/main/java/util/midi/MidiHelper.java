package util.midi;

import entity.device.DeviceInfo;
import entity.midi.Midi;
import entity.voice.Patch;
import fx.component.ChannelIndicator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;

import javax.sound.midi.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static util.Constants.*;
import static util.app.colors.ColorScheme.getColor;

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
            midiList.add(midi);

            midi = new Midi("Bank Select LSB", channel, ShortMessage.CONTROL_CHANGE, 0x20, patch.getLsb());
            midiList.add(midi);

            midi = new Midi("Program Change", channel, ShortMessage.PROGRAM_CHANGE, patch.getPc());
            midiList.add(midi);

            midiWriter.sendBulk(dev, midiList);
        } catch (InvalidMidiDataException | MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
            result = false;
        }

         return result;
    }

    public void soundOff(int channel) {
        List<Midi> bulkMidis = new ArrayList<>();

        try {
            bulkMidis.add(new Midi("pitch wheel", channel, 0xE0, 0x0, 0x40));
            bulkMidis.add(new Midi("modulation wheel", channel, 0xB0, 0x01, 0x00));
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
}
