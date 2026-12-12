package util.sysex;

import entity.device.DeviceInfo;
import entity.sysex.Sysex;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.SysexMessage;

public class SysexWriter {
    private static final Logger logger = LoggerFactory.getLogger(SysexWriter.class);

    @Getter
    private static final SysexWriter instance = new SysexWriter();

    private DeviceInfo dev;

    private SysexWriter() {
    }

    public void setCommunicationDevice(DeviceInfo dev) {
        this.dev = dev;
    }

    public void send(Sysex sysex) throws InvalidMidiDataException, MidiUnavailableException {
        sendBytes(sysex.getContent().getBytes());
    }

    public void sendBytes(byte[] bytes) throws InvalidMidiDataException, MidiUnavailableException {
        if (dev != null) {
            SysexMessage message = new SysexMessage();
            message.setMessage(bytes, bytes.length);

            dev.getReceiver().send(message, -1);
        }
    }
}
