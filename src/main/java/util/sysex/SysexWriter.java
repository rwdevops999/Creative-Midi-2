package util.sysex;

import entity.device.DeviceInfo;
import entity.sysex.Sysex;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.communication.CommunicationType;
import util.registry.CommunicationMessage;

import javax.sound.midi.*;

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
        sendBytes(sysexName, sysex.getContent().getBytes(), true);
    }
/*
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
            MidiMessage message;
            if (bytes.length == 3 && (bytes[0] & 0xFF) < 0xF0) {
                ShortMessage sm = new ShortMessage();
                sm.setMessage(bytes[0] & 0xFF, bytes[1] & 0xFF, bytes[2] & 0xFF);
                message = sm;
            } else {
                SysexMessage sysex = new SysexMessage();
                sysex.setMessage(bytes, bytes.length);
                message = sysex;
            }
            dev.getReceiver().send(message, -1);
            if (render) {
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, sysexName + "(" + asHex(bytes) + ")");
            }
        }
    }
 */
/*
    public void sendBytes(String sysexName, byte[] bytes, boolean render) throws InvalidMidiDataException, MidiUnavailableException {
        if (dev != null) {
            SysexMessage message = new SysexMessage();
            message.setMessage(bytes, bytes.length);

            dev.getReceiver().send(message, -1);

            if (render) {
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, sysexName + "(" + asHex(bytes) + ")");
            }
        }
    }
 */

    public void sendBytes(byte[] bytes, boolean render) throws InvalidMidiDataException, MidiUnavailableException {
        if (dev != null && bytes != null && bytes.length > 0) {
            MidiMessage message = buildMidiMessage(bytes);
//            dispatchToDevice(message);
            dev.getReceiver().send(message, -1);

            if (render) {
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, asHex(message.getMessage()));
            }
        }
    }

    public void sendBytes(String sysexName, byte[] bytes, boolean render) throws InvalidMidiDataException, MidiUnavailableException {
        if (dev != null && bytes != null && bytes.length > 0) {
            MidiMessage message = buildMidiMessage(bytes);

//            dispatchToDevice(message);
            dev.getReceiver().send(message, -1);

            if (render) {
                CommunicationMessage.getInstance().showMessage(CommunicationType.OUTBOUND, sysexName + "(" + asHex(bytes) + ")");
            }
        }
    }

    private MidiMessage buildMidiMessage(byte[] bytes) throws InvalidMidiDataException {
        if ((bytes[0] & 0xFF) != 0xF0) {
            System.out.println("THREATENING SYSEX AS MIDI MESSAGE");
            ShortMessage shortMessage = new ShortMessage();
            int status = bytes[0] & 0xFF;
            int data1 = bytes.length > 1 ? (bytes[1] & 0xFF) : 0;
            int data2 = bytes.length > 2 ? (bytes[2] & 0xFF) : 0;
            shortMessage.setMessage(status, data1, data2);
            return shortMessage;
        }

        SysexMessage sysexMessage = new SysexMessage();
        sysexMessage.setMessage(bytes, bytes.length);
        return sysexMessage;
    }

        private void dispatchToDevice(MidiMessage message) {
            Runnable sendTask = () -> {
                if (dev != null && dev.getReceiver() != null) {
                    dev.getReceiver().send(message, -1);
                }
            };

            if (javafx.application.Platform.isFxApplicationThread()) {
                sendTask.run();
            } else {
                javafx.application.Platform.runLater(sendTask);
            }
        }
}
