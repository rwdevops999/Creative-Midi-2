package util.midi;

import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import entity.midi.MidiSequence;
import entity.voice.VoiceInfo;
import lombok.Getter;
import util.app.AppInfo;

import javax.sound.midi.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static util.midi.EventKeyType.META;
import static util.midi.EventKeyType.META_MARKER;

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

    @Getter
    private static Sequence sequence;

    public static MidiFileInfo processMidiFile (File midiFile) {
        /**
         * parse the events from the file and put them in the custom sequence
         */
        MidiFileParser midiParser = new MidiFileParser(midiFile);
        /**
         * retrieve the custom sequence
         */
        MidiSequence customSequence = midiParser.getCustomSequence();

        try {
            // Convert our custom sequence to javax midi sequence
            sequence = MidiSequenceConverter.convertToStandardSequence(customSequence);

            // now we have an official midi sequence so we will use it
            MBTCalculator.setPPQ(sequence.getResolution());
            MidiFileHelper.setPPQ(sequence.getResolution());
            MidiFileHelper.retrieveBpmAndTimeSignature(sequence);

            MBTCalculator.setTimeSignature(MidiFileHelper.getTimeSignature());

            MidiFileInfo midiFileInfo = new MidiFileInfo()
                    .withFilename(midiFile.getName())
                    .withBpm(MidiFileHelper.getBPM())
                    .withTimeSignature(MidiFileHelper.getTimeSignature().toString())
                    .withDuration(MidiFileHelper.getDuration());

            MidiFileProcessor.processMidi(sequence, midiFile.getName());

            return midiFileInfo;
        } catch (Exception e) {
//            logger.debug("Exception. CAUSE {}", e.getMessage());
            System.out.println("TODO");
        }

        return null;
    }

    // MSB/LSB/PC
    public static VoiceInfo getVoiceInfo(List<MidiEventInfo> midiEvents, int targetChannel) {
        if (midiEvents == null || midiEvents.isEmpty()) {
            return null;
        }

        int msb = 0;
        int lsb = 115;
        int pc = 0;
        String voiceName = "Concert Grand Piano";

        boolean foundMsb = false;
        boolean foundLsb = false;
        boolean foundPc = false;

        for (MidiEventInfo info : midiEvents) {
            System.out.println("Examine MEI: " + info.toString());
            if (!Objects.equals(info.getChannel(), targetChannel) || info.getEventEventKey() == null) {
                continue;
            }

            // Pas de enum-namen hieronder aan naar jouw exacte EventKeyType waarden
            switch (info.getEventEventKey()) {
                case MIDI_BANK_SELECT_MSB -> {
                    if (!foundMsb && info.getValue() != null) {
                        msb = info.getValue();
                        foundMsb = true;
                    }
                }
                case MIDI_BANK_SELECT_LSB -> {
                    if (!foundLsb && info.getValue() != null) {
                        lsb = info.getValue();
                        foundLsb = true;
                    }
                }
                case MIDI_PROGRAM_CHANGE -> {
                    if (!foundPc) {
                        if (info.getValue() != null) {
                            pc = info.getValue();
                        }
                        if (info.getComment() != null && !info.getComment().isBlank()) {
                            voiceName = info.getComment();
                        } else if (info.getName() != null && !info.getName().isBlank()) {
                            voiceName = info.getName();
                        }
                        foundPc = true;
                    }
                }
                default -> {
                    // Andere events negeren
                }
            }

            if (foundMsb && foundLsb && foundPc) {
                break;
            }
        }

        if (!foundMsb && !foundLsb && !foundPc) {
            return null;
        }

        return new VoiceInfo(msb, lsb, pc, voiceName);
    }

    // MARKERS
    public static List<MidiEventInfo> extractMarkers(List<MidiEventInfo> events) {
        List<MidiEventInfo> markers = new ArrayList<>();

        if (events != null) {
            markers = new ArrayList<>(events.stream()
                    .filter(mei -> mei.getEventEventKey().equals(EventKeyType.META_MARKER))
                    .peek(marker -> marker.setName(marker.getComment()))
                    .toList());

            MidiEventInfo event = new MidiEventInfo("All");
            event.setEventEventKey(META_MARKER);
            event.setMbtPosition("001:1:0000");
            event.setTick(0);
            markers.add(0, event);
        }

        return markers;
    }

    public static long findNextMarkerTick(Sequence sequence, List<MidiEventInfo> events, long startTick) {
        long endOfSequence = (sequence != null) ? sequence.getTickLength() : 0L;

        if (events == null || events.isEmpty()) {
            return endOfSequence;
        }

        for (MidiEventInfo info : events) {
            if (info.getTick() > startTick && isMarkerEvent(info)) {
                return info.getTick();
            }
        }

        return endOfSequence;
    }

    public static boolean isMarkerEvent(MidiEventInfo info) {
        if (info.getEventEventKey() != null && "MARKER".equalsIgnoreCase(info.getEventEventKey().name())) {
            return true;
        }

        if (info.getOriginalEvent() != null && info.getOriginalEvent().getMessage() instanceof MetaMessage meta) {
            return meta.getType() == 0x06;
        }

        return false;
    }

    public static final int CC_VOLUME = 7;

    public static boolean isVolumeEvent(MidiEvent event) {
        if (event.getMessage() instanceof ShortMessage sm) {
            return sm.getCommand() == ShortMessage.CONTROL_CHANGE && sm.getData1() == CC_VOLUME;
        }
        return false;
    }

    public static boolean hasVolumeEvents(Sequence sequence) {
        if (sequence == null) return false;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiMessage msg = track.get(i).getMessage();
                if (isVolumeEvent(track.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean removeVolumeEvents(Sequence sequence, List<MidiEventInfo> events) {
        if (sequence == null || events == null || events.isEmpty()) {
            return false;
        }

        boolean modified = false;
        Track[] tracks = sequence.getTracks();
        List<MidiEventInfo> toRemoveFromList = new ArrayList<>();

        for (MidiEventInfo info : events) {
            MidiEvent targetEvent = info.getOriginalEvent();
            if (targetEvent != null && isVolumeEvent(targetEvent)) {
                int trackId = info.getTrackId();
                if (trackId >= 0 && trackId < tracks.length) {
                    Track track = tracks[trackId];

                    // 1. Try direct object removal first
                    boolean removed = track.remove(targetEvent);

                    // 2. Fallback: match by tick, channel, controller (7), and value if reference differs
                    if (!removed && targetEvent.getMessage() instanceof ShortMessage targetSm) {
                        for (int i = track.size() - 1; i >= 0; i--) {
                            MidiEvent ev = track.get(i);
                            if (ev.getTick() == targetEvent.getTick()
                                    && ev.getMessage() instanceof ShortMessage sm
                                    && sm.getCommand() == ShortMessage.CONTROL_CHANGE
                                    && sm.getChannel() == targetSm.getChannel()
                                    && sm.getData1() == 7
                                    && sm.getData2() == targetSm.getData2()) {
                                track.remove(ev);
                                removed = true;
                                break;
                            }
                        }
                    }

                    if (removed) {
                        toRemoveFromList.add(info);
                        modified = true;
                    }
                }
            }
        }

        // Remove the deleted items from the passed list if it is currentEvents
        if (!toRemoveFromList.isEmpty()) {
            events.removeAll(toRemoveFromList);
        }

        return modified;
    }
}

