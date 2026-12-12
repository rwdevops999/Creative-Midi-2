package util.app;

import entity.device.DeviceInfo;
import util.keyboards.yamaha.KbCommunication;
import util.midi.MidiWriter;
import util.midi.MultiMidiPlayer;
import util.sysex.SysexWriter;

public class Distribution {
    public static void distributeDevice(DeviceInfo dev) {
        AppInfo.INSTANCE.setSelectedDevice(dev);

        // distribute the device to all utilities that need the device
        // to prevent that they show a dialog box of 'no device selected'
        System.out.println("Distribute device: " + (dev == null ? "null" : dev.getName()));

        System.out.println("- KbCommunication");
        KbCommunication.getInstance().setCommunicationDevice(dev);

        System.out.println("- MidiWriter");
        MidiWriter.getInstance().setCommunicationDevice(dev);

        System.out.println("- SysexWriter");
        SysexWriter.getInstance().setCommunicationDevice(dev);

        System.out.println("- MultiMidiPlayer");
        MultiMidiPlayer.getInstance().setCommunicationDevice(dev);
    }
}
