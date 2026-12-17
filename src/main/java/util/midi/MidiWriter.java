package util.midi;

import entity.device.DeviceInfo;
import entity.midi.Midi;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.communication.CommunicationType;
import util.properties.AppProperties;
import util.properties.PropertyKeys;
import util.registry.CommunicationMessage;

import javax.sound.midi.*;
import java.util.ArrayList;
import java.util.List;

import static util.keyboards.yamaha.General.asHex;

public class MidiWriter {
    private static final Logger logger = LoggerFactory.getLogger(MidiWriter.class);

    @Getter
    private static final MidiWriter instance = new MidiWriter();

    private DeviceInfo dev;

    private MidiWriter() {
    }

    public void setCommunicationDevice(DeviceInfo dev) {
        this.dev = dev;
    }

    private void send(Midi midi) throws MidiUnavailableException {
        if (dev != null) {
            if (dev.getReceiver() != null) {
                dev.getReceiver().send(midi.getMessage(), -1);
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, midi.toString());
            }
        }
    }

    public void send(ShortMessage message) throws MidiUnavailableException {
        if (dev != null) {
            if (dev.getReceiver() != null) {
                dev.getReceiver().send(message, -1);
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, asHex(message.getMessage()));
            }
        }
    }

    List<Midi> midisList = new ArrayList<>();

    public void reset() {
        midisList = new ArrayList<>();

        sendAllNotesOff(dev.getReceiver());

        try {
            Midi midi;

            // Pitch Wheel
            midi = new Midi("pitch wheel", 0, 0xE0, 0x0, 0x40);
            midisList.addAll(distributeOverAllChannels(midi));

            // Modulation Wheel
            midi = new Midi("modulation wheel", 0, 0xB0, 0x01, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            // Panning
            midi = new Midi("panning", 0, 0xB0, 0x0A, 0x40);
            midisList.addAll(distributeOverAllChannels(midi));

            // Sustain Pedal
            midi = new Midi("sustain pedal", 0, 0xB0, 0x40, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            // Sustenuto
            midi = new Midi("sustenuto", 0, 0xB0, 0x42, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            // Soft Pedal
            midi = new Midi("soft pedal", 0, 0xB0, 0x43, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            // All Controllers Off
            midi = new Midi("all controllers off", 0, 0xB0, 0x79, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            // All Notes Off
            midi = new Midi("all notes off", 0, 0xB0, 0x7B, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            // All Sound Off
            midi = new Midi("all sound off", 0, 0xB0, 0x78, 0x00);
            midisList.addAll(distributeOverAllChannels(midi));

            sendBulk(midisList);
        } catch (InvalidMidiDataException | MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    private List<Midi> distributeOverAllChannels(Midi midi) throws InvalidMidiDataException {
        List<Midi> midiList = new ArrayList<>();

        // Retrieve the status (e.g. 0xB0 of 0xE0) by stripping of the old channel
        int baseStatus = midi.getStatusByte() & 0xF0;

        for (int c = 0; c < 16; c++) {
            // Calculate the exact status byte for this channel (e.g. 0xB0, 0xB1 ... t/m 0xBF)
            int statusForChannel = baseStatus | (c & 0x0F);

            // Create a complete new Midi object for this channel
            Midi channelMidi = new Midi(
                    midi.getName(),
                    c, // The channel number (0-15)
                    statusForChannel,
                    midi.getRawData()[1], // byte 1 (e.g. the controller like 0x40)
                    midi.getRawData()[2]  // byte 2 (e.g. the value like 0x00)
            );

            midiList.add(channelMidi);
        }

        return midiList;
    }

    public void testTone() {
        midisList = new ArrayList<>();

        try {
            Midi midi = new Midi("volume", 0, 0xB0, 0x07, 0x7F);
            midisList.addAll(distributeOverAllChannels(midi));

            midi = new Midi("Bank Select MSB", 0, 0xB0, 0X00, 0x00);
            midisList.add(midi);

            midi = new Midi("Bank Select LSB", 0, 0xB0, 0X20, 0x00);
            midisList.add(midi);

            midi = new Midi("Program Change", 0, 0xC0, 0X2C);
            midisList.add(midi);

            midi = new Midi("Note On", 0, 0x90, 0X3C, 0x64);
            midisList.add(midi);

            sendBulk(midisList);
            // TODO set this as property
            Thread.sleep(AppProperties.getInstance().getPropertyAsInteger(PropertyKeys.APP_TEST_TONE, 1) * 1000);
            reset();
        } catch (InvalidMidiDataException | MidiUnavailableException| InterruptedException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    public void sendBulk(List<Midi> midisList) throws MidiUnavailableException {
        for (Midi midi : midisList) {
            send(midi);
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

/*    public void sendAllNotesOff(Receiver receiver) {
        if (receiver == null) return;

        try {
            ShortMessage msg = new ShortMessage();
            for (int channel = 0; channel < 16; channel++) {
                // Yamaha keyboards prefer CC 123 (All Notes Off) alone — CC 120 causes a DSP cut bleep!
                msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, 64, 0);
                receiver.send(msg, -1);
                msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, 123, 0);
                receiver.send(msg, -1);
            }
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    } */

    public void sendAllNotesOff() {
        sendAllNotesOff(dev != null ? dev.getReceiver() : null);
    }

    public void sendAllNotesOff(Receiver receiver) {
        if (receiver == null) return;

        try {
            ShortMessage msg = new ShortMessage();
            for (int channel = 0; channel < 16; channel++) {
                msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, 0x40, 0x00); // Sustain Off
                receiver.send(msg, -1);
                msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, 0x7B, 0x00); // All Notes Off
                receiver.send(msg, -1);
                msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, 0x78, 0x00); // All Sound Off
                receiver.send(msg, -1);
            }
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }
}
