package entity.device;

import entity.NameEntity;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.device.DeviceDirection;

import javax.sound.midi.MidiDevice;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Transmitter;
import java.util.Objects;

public class DeviceInfo extends NameEntity {
    private static final Logger logger = LoggerFactory.getLogger(DeviceInfo.class);

    @Getter
    @Setter
    private String defaultDevice;

    @Getter
    private DeviceDirection deviceDirection;

    @Getter
    private MidiDevice midiInputDevice;

    @Getter
    private Receiver receiver;

    @Getter
    private MidiDevice midiOutputDevice;

    @Getter
    private Transmitter transmitter;

    public DeviceInfo() {
        this.name = "";
        this.textIcon = "";
        this.deviceDirection = null;
    }

    public DeviceInfo(String deviceName) {
        this();

        this.name = deviceName;
    }

    public void setMidiInputDevice(MidiDevice midiDevice) {
        midiInputDevice = midiDevice;
        receiver = null;

        if (midiDevice == null) {
            return;
        }

        try {
            if (!midiDevice.isOpen()) {
                midiDevice.open();
            }
            receiver = midiDevice.getReceiver();
        } catch (MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
            safeClose(midiDevice);
            midiInputDevice = null;
        }
    }

    public void setMidiOutputDevice(MidiDevice midiDevice) {
        midiOutputDevice = midiDevice;
        transmitter = null;

        if (midiDevice == null) {
            return;
        }

        try {
            if (!midiDevice.isOpen()) {
                midiDevice.open();
            }
            transmitter = midiDevice.getTransmitter();
        } catch (MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
            safeClose(midiDevice);
            midiOutputDevice = null;
        }
    }

    public void setDeviceDirection(DeviceDirection deviceDirection) {
        this.deviceDirection = deviceDirection;
        if (deviceDirection == DeviceDirection.INPUT) {
            this.textIcon = "➡ ";
        } else if (deviceDirection == DeviceDirection.OUTPUT) {
            this.textIcon = "⬅ ";
        } else if (deviceDirection == DeviceDirection.BIDIRECTIONAL) {
            this.textIcon = "⇄ ";
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof DeviceInfo other)) {
            return false;
        }
        // If NameEntity has its own equals(), consider: if (!super.equals(obj)) return false;
        return Objects.equals(this.name, other.name)
                && this.deviceDirection == other.deviceDirection;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, deviceDirection);
    }

    public void close() {
        if (transmitter != null) {
            transmitter.close();
            transmitter = null;
        }
        if (receiver != null) {
            receiver.close();
            receiver = null;
        }
        safeClose(midiOutputDevice);
        midiOutputDevice = null;
        safeClose(midiInputDevice);
        midiInputDevice = null;
    }

    private void safeClose(MidiDevice device) {
        if (device != null && device.isOpen()) {
            try {
                device.close();
            } catch (Exception closeEx) {
                // ignore, just to free resources
            }
        }
    }
}
