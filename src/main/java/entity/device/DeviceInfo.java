package entity.device;

import entity.NameEntity;
import lombok.Getter;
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
    private DeviceDirection deviceDirection;

    @Getter
    private MidiDevice midiInputDevice;

    @Getter
    private Receiver receiver;

    public void setMidiInputDevice(MidiDevice midiDevice) {
        midiInputDevice = midiDevice;

        try {
            if (! midiDevice.isOpen()) {
                midiDevice.open();
            }

            receiver = midiDevice.getReceiver();
        } catch (MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }

        if (midiInputDevice != null) {
            if (! midiInputDevice.isOpen()) {
                try {
                    midiInputDevice.open();
                } catch (MidiUnavailableException e) {
                    try {
                        midiInputDevice.close();
                    } catch (Exception closeEx) {
                        // ignore, just to free resources
                    }

                    midiInputDevice = null;
                }
            }
        }
    }

    @Getter
    private MidiDevice midiOutputDevice;

    @Getter
    private Transmitter transmitter;

    public void setMidiOutputDevice(MidiDevice midiDevice) {
        midiOutputDevice = midiDevice;

        try {
            if (! midiDevice.isOpen()) {
                midiDevice.open();
            }

            transmitter = midiDevice.getTransmitter();
        } catch (MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }

        if (midiOutputDevice != null) {
            if (! midiOutputDevice.isOpen()) {
                try {
                    midiOutputDevice.open();
                } catch (MidiUnavailableException e) {
                    try {
                        midiOutputDevice.close();
                    } catch (Exception closeEx) {
                        // ignore, just free the resources
                    }
                    midiOutputDevice = null;
                }
            }
        }
    }

    public DeviceInfo() {
        this.name = "";
        this.textIcon = "";
        this.deviceDirection = null;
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
        if (midiOutputDevice != null && midiOutputDevice.isOpen()) {
            midiOutputDevice.close();
        }
        if (midiInputDevice != null && midiInputDevice.isOpen()) {
            midiInputDevice.close();
        }
    }
}
