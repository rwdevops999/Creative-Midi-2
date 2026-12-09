package util.midi;

import entity.device.DeviceInfo;
import entity.midi.Midi;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.SysexToHexStringConvertor;
import util.app.AppInfo;
import util.communication.CommunicationType;
import util.registry.CommunicationMessage;
import util.sysex.SysexWriter;

import javax.sound.midi.*;
import java.util.ArrayList;
import java.util.List;

import static util.keyboards.yamaha.General.asHex;

public class MidiWriter {
    private static final Logger logger = LoggerFactory.getLogger(MidiWriter.class);

    @Getter
    private static final MidiWriter instance = new MidiWriter();

    private static final SysexWriter sysexWriter = SysexWriter.getInstance();

    private MidiWriter() {
    }

    public void send(DeviceInfo dev, Midi midi) throws MidiUnavailableException {
//        DeviceInfo dev = AppInfo.INSTANCE.getSelectedDevice();

        if (dev != null) {
//            MidiDevice midiInputDevice = dev.getMidiInputDevice();
//            if (midiInputDevice != null) {
            if (dev.getReceiver() != null) {
                dev.getReceiver().send(midi.getMessage(), -1);
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, midi.toString());
            }
        }
    }

    public void send(DeviceInfo dev, ShortMessage message) throws MidiUnavailableException {
//        DeviceInfo dev = AppInfo.INSTANCE.getSelectedDevice();

        if (dev != null) {
//            MidiDevice midiInputDevice = dev.getMidiInputDevice();
//            if (midiInputDevice != null) {
            if (dev.getReceiver() != null) {
                dev.getReceiver().send(message, -1);
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, asHex(message.getMessage()));
            }
        }
    }

    List<Midi> midisList = new ArrayList<>();

    public void reset(DeviceInfo dev) {
        midisList = new ArrayList<>();

        sendAllNotesOff(dev.getReceiver());

        try {
            Midi midi;

            // Pitch Wheel
            midi = new Midi("pitch wheel", 0, 0xE0, 0x0, 0x40);
            distributeOverAllChannels(midi);

            // Modulation Wheel
            midi = new Midi("modulation wheel", 0, 0xB0, 0x01, 0x00);
            distributeOverAllChannels(midi);

            // Volume
            midi = new Midi("volume", 0, 0xB0, 0x07, 0x00);
            distributeOverAllChannels(midi);

            // Panning
            midi = new Midi("panning", 0, 0xB0, 0x0A, 0x40);
            distributeOverAllChannels(midi);

            // Sustain Pedal
            midi = new Midi("sustain pedal", 0, 0xB0, 0x40, 0x00);
            distributeOverAllChannels(midi);

            // Sustenuto
            midi = new Midi("sustenuto", 0, 0xB0, 0x42, 0x00);
            distributeOverAllChannels(midi);

            // Soft Pedal
            midi = new Midi("soft pedal", 0, 0xB0, 0x43, 0x00);
            distributeOverAllChannels(midi);

            // All Controllers Off
            midi = new Midi("all controllers off", 0, 0xB0, 0x79, 0x00);
            distributeOverAllChannels(midi);

            // All Notes Off
            midi = new Midi("all notes off", 0, 0xB0, 0x7B, 0x00);
            distributeOverAllChannels(midi);

            // All Sound Off
            midi = new Midi("all sound off", 0, 0xB0, 0x78, 0x00);
            distributeOverAllChannels(midi);

            // Note Offs
//            midi = new Midi("note off using note on (velocity 0)", 0, 0x90, 0x00, 0x00);
//            distributeOverAllNotes(midi);

            sendBulk(dev, midisList);
        } catch (InvalidMidiDataException | MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    private void distributeOverAllChannels(Midi midi) throws InvalidMidiDataException {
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

            midisList.add(channelMidi);
        }
    }

    public void testTone(DeviceInfo dev) {
        midisList = new ArrayList<>();

        try {
            Midi midi = new Midi("Bank Select MSB", 0, 0xB0, 0X00, 0x00);
            midisList.add(midi);

            midi = new Midi("Bank Select LSB", 0, 0xB0, 0X20, 0x00);
            midisList.add(midi);

            midi = new Midi("Program Change", 0, 0xC0, 0X2C);
            midisList.add(midi);

            midi = new Midi("Note On", 0, 0x90, 0X3C, 0x64);
            midisList.add(midi);

            sendBulk(dev, midisList);
            Thread.sleep(1000);
            reset(dev);
        } catch (InvalidMidiDataException | MidiUnavailableException| InterruptedException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    public void sendBulk(DeviceInfo dev, List<Midi> midisList) throws MidiUnavailableException {
        for (Midi midi : midisList) {
            send(dev, midi);
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public void sendAllNotesOff(Receiver receiver) {
        if (receiver == null) return;

        try {
            for (int channel = 0; channel < 16; channel++) {
                ShortMessage msg = new ShortMessage();
                // Control Change (0xB0), Controller 123 (All Notes Off), Value 0
                msg.setMessage(ShortMessage.CONTROL_CHANGE, channel, 123, 0);
                receiver.send(msg, -1);
            }
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }}
