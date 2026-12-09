package util.sysex;

import entity.device.DeviceInfo;
import entity.sysex.Sysex;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;
import util.communication.CommunicationType;
import util.registry.CommunicationMessage;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiDevice;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.SysexMessage;

public class SysexWriter {
    private static final Logger logger = LoggerFactory.getLogger(SysexWriter.class);

    @Getter
    private static final SysexWriter instance = new SysexWriter();

    private SysexWriter() {
    }

    public void send(DeviceInfo dev, Sysex sysex) throws InvalidMidiDataException, MidiUnavailableException {
        sendBytes(dev, sysex.getContent().getBytes());
    }

    public void sendBytes(DeviceInfo dev, byte[] bytes) throws InvalidMidiDataException, MidiUnavailableException {
        SysexMessage message = new SysexMessage();
        message.setMessage(bytes, bytes.length);

        dev.getReceiver().send(message, -1);
    }
}
