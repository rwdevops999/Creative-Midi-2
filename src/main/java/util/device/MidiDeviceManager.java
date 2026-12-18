package util.device;

import entity.device.DeviceInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import uk.co.xfactorylibrarians.coremidi4j.CoreMidiDeviceProvider;
import uk.co.xfactorylibrarians.coremidi4j.CoreMidiException;
import util.OS;

import javax.sound.midi.*;
import java.util.*;
import java.util.concurrent.*;

import static util.AnsiColors.*;

public class MidiDeviceManager {
    private static final Logger logger = LoggerFactory.getLogger(MidiDeviceManager.class);

    public interface MidiConnectionListener {
        void onDeviceAdded(MidiDevice device);
        void onDeviceRemoved(MidiDevice.Info info);
        void onScanCompleted();
    }

    private final Map<String, MidiDevice> connectedDevices = new ConcurrentHashMap<>();
    private final List<MidiConnectionListener> listeners = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public void addListener(MidiConnectionListener listener) {
        listeners.add(listener);
    }

    public void startPolling(long intervalMillis) {
        scheduler.scheduleAtFixedRate(this::scan, 0, intervalMillis, TimeUnit.MILLISECONDS);
    }

    public void stopPolling() {
        scheduler.shutdown();
        connectedDevices.clear();
    }

    public synchronized void scan() {
        try {
            MidiDevice.Info[] currentInfos = OS.isWindows()
                    ? MidiSystem.getMidiDeviceInfo()
                    : CoreMidiDeviceProvider.getMidiDeviceInfo();

            Set<String> activeKeys = new HashSet<>();
            boolean changed = false;

            // 1. Detect newly connected devices
            for (MidiDevice.Info info : currentInfos) {
                String key = generateDeviceKey(info);
                activeKeys.add(key);

                if (!connectedDevices.containsKey(key)) {
                    try {
                        MidiDevice device = MidiSystem.getMidiDevice(info);
                        if (isSoftwareDevice(device)) continue;

                        connectedDevices.put(key, device);
                        notifyAdded(device);
                        changed = true;
                    } catch (MidiUnavailableException e) {
                        logger.warn("Device unavailable: {}", info.getName());
                    }
                }
            }

            // 2. Detect disconnected devices
            Iterator<Map.Entry<String, MidiDevice>> iterator = connectedDevices.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, MidiDevice> entry = iterator.next();
                if (!activeKeys.contains(entry.getKey())) {
                    MidiDevice removedDevice = entry.getValue();
                    iterator.remove();
                    notifyRemoved(removedDevice.getDeviceInfo());
                    changed = true;
                }
            }

            // 3. Only notify UI when the device list actually changed
            if (changed) {
                notifyScanCompleted();
            }

        } catch (Exception e) {
            logger.error("Error scanning MIDI devices: {}", e.getMessage());
        }
    }

    private String generateDeviceKey(MidiDevice.Info info) {
        return info.getName() + "|" + info.getVendor() + "|" + info.getDescription() + "|" + info.getVersion();
    }

    private boolean isSoftwareDevice(MidiDevice device) {
        String name = device.getDeviceInfo().getName();
        return (device instanceof Sequencer) ||
                (device instanceof Synthesizer) ||
                "Microsoft MIDI Mapper".equalsIgnoreCase(name) ||
                "Microsoft GS Wavetable Synth".equalsIgnoreCase(name);
    }

    private void notifyAdded(MidiDevice device) {
        for (MidiConnectionListener listener : listeners) {
            listener.onDeviceAdded(device);
        }
    }

    private void notifyRemoved(MidiDevice.Info info) {
        for (MidiConnectionListener listener : listeners) {
            listener.onDeviceRemoved(info);
        }
    }

    private void notifyScanCompleted() {
        for (MidiConnectionListener listener : listeners) {
            listener.onScanCompleted();
        }
    }
}
