package util.device;

import entity.device.DeviceInfo;
import util.registry.AppEvent;
import util.registry.Registry;

import javax.sound.midi.MidiDevice;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DeviceScanner {

    private final MidiDeviceManager manager;
    private final Map<String, DeviceInfo> devices = new ConcurrentHashMap<>();
    private final Registry registry = Registry.getInstance();

    public DeviceScanner() {
        manager = new MidiDeviceManager();

        manager.addListener(new MidiDeviceManager.MidiConnectionListener() {
            @Override
            public void onDeviceAdded(MidiDevice device) {
                String deviceName = device.getDeviceInfo().getName();

                DeviceInfo deviceInfo = devices.computeIfAbsent(deviceName, DeviceInfo::new);

                if (device.getMaxTransmitters() != 0) {
                    deviceInfo.setMidiOutputDevice(device);
                    updateDeviceDirection(deviceInfo, DeviceDirection.OUTPUT);
                }
                if (device.getMaxReceivers() != 0) {
                    deviceInfo.setMidiInputDevice(device);
                    updateDeviceDirection(deviceInfo, DeviceDirection.INPUT);
                }

                setDeviceType(deviceInfo, device);
            }

            @Override
            public void onDeviceRemoved(MidiDevice.Info info) {
                devices.remove(info.getName());
            }

            @Override
            public void onScanCompleted() {
                notifyRegistry();
            }
        });
    }

    public void start() {
        manager.startPolling(2000);
    }

    public void stop() {
        manager.stopPolling();
    }

    private void notifyRegistry() {
        // Send an immutable copy so the FX thread never races with background updates
        List<DeviceInfo> snapshot = new ArrayList<>(devices.values());
        registry.post(new AppEvent(AppEvent.AppEventType.DEVICE, snapshot));
    }

    private void updateDeviceDirection(DeviceInfo info, DeviceDirection direction) {
        if (info.getDeviceDirection() == DeviceDirection.INPUT || info.getDeviceDirection() == DeviceDirection.OUTPUT) {
            System.out.println("Device " + info.getName() + " direction: BIDIRECTIONAL");
            info.setDeviceDirection(DeviceDirection.BIDIRECTIONAL);
            info.setDefaultDevice(info.getName());
        } else {
            System.out.println("Device " + info.getName() + " direction: " + (direction == DeviceDirection.INPUT ? "INPUT" : "OUTPUT"));
            info.setDeviceDirection(direction);
        }
    }

    private void setDeviceType(DeviceInfo info, MidiDevice device) {
        if (info.getDeviceDirection() == DeviceDirection.INPUT) {
            info.setMidiInputDevice(device);
        } else if (info.getDeviceDirection() == DeviceDirection.OUTPUT) {
            info.setMidiOutputDevice(device);
        }
    }
}
