package util.midi;

import entity.midi.MidiEventInfo;
import util.app.AppInfo;

import javax.sound.midi.*;
import java.util.ArrayList;
import java.util.List;

public class MidiUtil {
    public static void deleteEvent(List<MidiEventInfo> events, MidiEventInfo eventInfoToDelete, Sequence activeSequence) {
        events.remove(eventInfoToDelete);

        MidiEvent targetEvent = eventInfoToDelete.getOriginalEvent();
        if (targetEvent == null || targetEvent.getMessage() == null) return;

        // 1. Always remove the exact original event first
        for (Track track : activeSequence.getTracks()) {
            if (track.remove(targetEvent)) {
                break;
            }
        }

        // 2. If it's a channel message, also clean up nearby MSB/LSB/PC events on that channel
        if (targetEvent.getMessage() instanceof ShortMessage targetSm) {
            int targetChannel = targetSm.getChannel();

            // Use the actual tick from the event, not a guessed multiplier
            long startTick = targetEvent.getTick();
            long endTickWindow = startTick + 5;

            for (Track track : activeSequence.getTracks()) {
                List<MidiEvent> eventsToRemove = new ArrayList<>();

                for (int i = 0; i < track.size(); i++) {
                    MidiEvent currentEvent = track.get(i);
                    long currentTick = currentEvent.getTick();

                    if (currentTick >= startTick && currentTick <= endTickWindow) {
                        if (currentEvent.getMessage() instanceof ShortMessage currentSm
                                && currentSm.getChannel() == targetChannel) {

                            int cmd = currentSm.getCommand();
                            boolean isMSB = (cmd == ShortMessage.CONTROL_CHANGE && currentSm.getData1() == 0);
                            boolean isLSB = (cmd == ShortMessage.CONTROL_CHANGE && currentSm.getData1() == 32);
                            boolean isPC  = (cmd == ShortMessage.PROGRAM_CHANGE);

                            if (isMSB || isLSB || isPC) {
                                eventsToRemove.add(currentEvent);
                            }
                        }
                    }
                }

                for (MidiEvent event : eventsToRemove) {
                    track.remove(event);
                }
            }
        }
    }

    public static double extractBpm(Sequence sequence) {
        final int SET_TEMPO = 0x51;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                MidiMessage message = event.getMessage();

                if (message instanceof MetaMessage meta && meta.getType() == SET_TEMPO) {
                    byte[] data = meta.getData();
                    if (data.length == 3) {
                        // Combine 3 bytes (big-endian) into microseconds per quarter note
                        int mpq = ((data[0] & 0xFF) << 16)
                                | ((data[1] & 0xFF) << 8)
                                | (data[2] & 0xFF);

                        if (mpq > 0) {
                            return 60_000_000.0 / mpq;
                        }
                    }
                }
            }
        }

        return 120.0;
    }

    public static int findIndexForTick(List<MidiEventInfo> eventInfos, long currentTick, int lastHighlightedIndex) {
        int start = Math.max(0, lastHighlightedIndex);
        int foundIndex = -1;

        for (int i = start; i < eventInfos.size(); i++) {
            long eventTick = eventInfos.get(i).getOriginalEvent().getTick();
            if (eventTick <= currentTick) {
                foundIndex = i;
            } else {
                // Since the list is sorted, we can stop as soon as we pass currentTick
                break;
            }
        }
        return foundIndex;
    }

    public static int getInitialBeatsPerBar(Sequence sequence) {
        if (sequence == null) return 4;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getMessage() instanceof MetaMessage meta && meta.getType() == 0x58) {
                    byte[] data = meta.getData();
                    if (data.length >= 1) {
                        return data[0] & 0xFF; // Numerator = beats per bar
                    }
                }
            }
        }
        return 4; // Standard MIDI default (4/4) when no 0x58 event exists
    }

    public static int getBeatsPerBarAtTick(Sequence sequence, long targetTick) {
        int beatsPerBar = 4;
        long latestTsTick = -1;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getTick() > targetTick) {
                    break; // Track events are ordered by tick
                }

                if (event.getMessage() instanceof MetaMessage meta && meta.getType() == 0x58) {
                    byte[] data = meta.getData();
                    if (data.length >= 1 && event.getTick() >= latestTsTick) {
                        latestTsTick = event.getTick();
                        beatsPerBar = data[0] & 0xFF;
                    }
                }
            }
        }
        return beatsPerBar;
    }

    // CHORD EVENTS
    public static boolean isChordEvent(MidiEvent event) {
        if (event == null || !(event.getMessage() instanceof MetaMessage meta)) {
            return false;
        }
        if (meta.getType() != 0x7F) {
            return false;
        }
        byte[] data = meta.getData();
        return data.length >= 7
                && (data[0] & 0xFF) == 0x43
                && (data[1] & 0xFF) == 0x7B
                && (data[2] & 0xFF) == 0x01;
    }

    public static boolean removeChordEvents(Sequence sequence, List<MidiEventInfo> events) {
        if (sequence == null) return false;

        // 1. Remove from every Track in the Sequence
        for (Track track : sequence.getTracks()) {
            List<MidiEvent> toRemove = new ArrayList<>();
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (isChordEvent(event)) {
                    toRemove.add(event);
                }
            }
            toRemove.forEach(track::remove);
        }

        // 2. Remove from your master List<MidiEventInfo>
        events.removeIf(info -> isChordEvent(info.getOriginalEvent()));

        // 3. Refresh TableView and disable the menu item
        return true;
    }

    public static boolean hasChordEvents(Sequence sequence) {
        if (sequence == null) return false;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (isChordEvent(track.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    // LYRICS
    public static boolean isLyricEvent(MidiEvent event) {
        return event != null
                && event.getMessage() instanceof MetaMessage meta
                && meta.getType() == 0x05;
    }

    public static boolean hasLyricEvents(Sequence sequence) {
        if (sequence == null) return false;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (isLyricEvent(track.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean removeLyricEvents(Sequence sequence, List<MidiEventInfo> events) {
        if (sequence == null) return false;

        // 1. Remove from every Track in the Sequence (reverse loop prevents index shifting)
        for (Track track : sequence.getTracks()) {
            for (int i = track.size() - 1; i >= 0; i--) {
                MidiEvent event = track.get(i);
                if (isLyricEvent(event)) {
                    track.remove(event);
                }
            }
        }

        // 2. Remove from your master List<MidiEventInfo>
        events.removeIf(info -> isLyricEvent(info.getOriginalEvent()));

        return true;
    }

}
