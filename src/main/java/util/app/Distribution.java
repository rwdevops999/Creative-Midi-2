package util.app;

import entity.device.DeviceInfo;
import util.keyboards.yamaha.KbCommunication;

public class Distribution {
    public static void distributeDevice(DeviceInfo dev) {
        AppInfo.INSTANCE.setSelectedDevice(dev);

        // distribute the device to all utilities that need the device
        // to prevent that they show a dialog box of 'no device selected'
        System.out.println("Distribute device: " + (dev == null ? "null" : dev.getName()));
        KbCommunication.getInstance().setCommunicationDevice(dev);
    }
}
