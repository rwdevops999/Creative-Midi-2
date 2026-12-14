package util.sysex;

import entity.device.DeviceInfo;
import entity.sysex.Sysex;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.communication.CommunicationType;
import util.registry.CommunicationMessage;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.SysexMessage;

import static util.keyboards.yamaha.General.asHex;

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
        sendBytes(sysex.getContent().getBytes(), true);
    }

    public void send(String sysexName, Sysex sysex) throws InvalidMidiDataException, MidiUnavailableException {
        if ("Select Registration Button 2".equalsIgnoreCase(sysexName)) {
            System.out.println("BR1");
        }
        sendBytes(sysexName, sysex.getContent().getBytes(), true);
    }

    public void sendBytes(byte[] bytes, boolean render) throws InvalidMidiDataException, MidiUnavailableException {
        if (dev != null) {
            SysexMessage message = new SysexMessage();
            message.setMessage(bytes, bytes.length);

            dev.getReceiver().send(message, -1);

            if (render) {
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, asHex(message.getMessage()));
            }
        }
    }

    public void sendBytes(String sysexName, byte[] bytes, boolean render) throws InvalidMidiDataException, MidiUnavailableException {
        if (dev != null) {
            if ("Select Registration Button 2".equalsIgnoreCase(sysexName)) {
                System.out.println("BR2");
            }

            SysexMessage message = new SysexMessage();
            message.setMessage(bytes, bytes.length);

            dev.getReceiver().send(message, -1);

            if (render) {
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, sysexName);
            }
        }
    }
}
