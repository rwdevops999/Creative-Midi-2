package util.app;

import entity.device.DeviceInfo;
import javafx.scene.paint.Color;
import util.Constants;
import util.Toast;
import util.keyboards.yamaha.KbCommunication;
import util.midi.MidiWriter;
import util.midi.MultiMidiPlayer;
import util.sysex.SysexWriter;

import java.util.Objects;

public class Distribution {
    private static DeviceInfo distributedDevice = null;
    public static void distributeDevice(DeviceInfo dev) {
        // Exit early ONLY if the exact same device is already active
        if (Objects.equals(dev, distributedDevice)) {
            return;
        }

/*        Toast.show(
                AppInfo.INSTANCE.getPrimaryStage(),
                dev.getName(),
                Color.CADETBLUE,
                200.0,
                50.0
        );
*/
        // Disconnect and close the previous device before switching
        if (distributedDevice != null) {
            if (AppInfo.INSTANCE.isDebugMode()) {
                System.out.println("Disconnecting previous device: " + distributedDevice.getName());
            }
            distributedDevice.close();
        }

        distributedDevice = dev;
        AppInfo.INSTANCE.setSelectedDevice(dev);

        if (AppInfo.INSTANCE.isDebugMode()) {
            // Distribute the new device (or null) to all utilities
            System.out.println("Distribute device: " + (dev == null ? "null" : dev.getName()));
        }

        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println("- KbCommunication");
        }
        KbCommunication.getInstance().setCommunicationDevice(dev);

        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println("- MidiWriter");
        }
        MidiWriter.getInstance().setCommunicationDevice(dev);

        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println("- SysexWriter");
        }
        SysexWriter.getInstance().setCommunicationDevice(dev);

        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println("- MultiMidiPlayer");
        }
        MultiMidiPlayer.getInstance().setCommunicationDevice(dev);
    }
}
