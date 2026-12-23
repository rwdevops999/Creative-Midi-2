package util.midi;

import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import entity.midi.MidiSequence;
import entity.voice.VoiceInfo;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;
import util.properties.AppProperties;

import javax.sound.midi.*;
import java.io.File;
import java.io.IOException;
import java.util.*;

import static util.midi.EventKeyType.META;
import static util.midi.EventKeyType.META_MARKER;
import static util.properties.PropertyKeys.BASE_OCTAVE;

public class MidiUtil {
    private static final Logger logger = LoggerFactory.getLogger(AppProperties.class);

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

/*            for (Track track : activeSequence.getTracks()) {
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
            } */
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

    public static int findIndexForTick(List<MidiEventInfo> eventInfos, long currentTick, double scale) {
        if (eventInfos == null || eventInfos.isEmpty()) {
            return -1;
        }

        int low = 0;
        int high = eventInfos.size() - 1;
        int foundIndex = 0;

        while (low <= high) {
            int mid = (low + high) >>> 1;
            long eventTick = Math.round(eventInfos.get(mid).getOriginalEvent().getTick() * scale);

            if (eventTick <= currentTick) {
                foundIndex = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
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

    public static MidiFileInfo processMidiFile(File midiFile, int octaveOffset) {
        Sequence loadedSequence = null;

        try {
            // 1. Load directly via standard Java MIDI so all Note-Offs, ticks, and Yamaha headers stay intact
            loadedSequence = MidiSystem.getSequence(midiFile);
        } catch (InvalidMidiDataException | IOException e) {
            logger.warn("Standard MidiSystem loader failed ({}), falling back to custom parser.", e.getMessage());
            MidiFileParser midiParser = new MidiFileParser(midiFile);
            MidiSequence customSequence = midiParser.getCustomSequence();
            try {
                loadedSequence = MidiSequenceConverter.convertToStandardSequence(customSequence);
            } catch (Exception ex) {
                logger.error("Fallback parser failed. CAUSE {}", ex.getMessage());
                return null;
            }
        }

        try {
            sequence = loadedSequence;

            if (loadedSequence.getDivisionType() == Sequence.PPQ) {
                long gridStep = Math.max(1L, loadedSequence.getResolution() / 4L);
                long tolerance = 15L;
                for (Track track : loadedSequence.getTracks()) {
                    List<MidiEvent> normalized = new ArrayList<>(track.size());
                    for (int i = 0; i < track.size(); i++) {
                        MidiEvent ev = track.get(i);
                        long t = ev.getTick();
                        long nearest = Math.round((double) t / gridStep) * gridStep;
                        normalized.add(new MidiEvent(ev.getMessage(), (Math.abs(t - nearest) <= tolerance) ? nearest : t));
                    }
                    while (track.size() > 0) track.remove(track.get(0));
                    for (MidiEvent ev : normalized) track.add(ev);
                }
            }

            // 2. Only transpose if the user explicitly requested an octave shift
            if (octaveOffset != 0) {
                MidiUtil.transposeChannel1ByOctaves(sequence, octaveOffset);
            }

            // 3. Configure PPQ & timing helpers from the intact Sequence
            int midiPPQ = (sequence.getDivisionType() == Sequence.PPQ) ? sequence.getResolution() : 480;
            MBTCalculator.setPPQ(midiPPQ);
            MidiFileHelper.setPPQ(midiPPQ);
            MidiFileHelper.retrieveBpmAndTimeSignature(sequence);
            MBTCalculator.setTimeSignature(MidiFileHelper.getTimeSignature());

            MidiFileInfo midiFileInfo = new MidiFileInfo()
                    .withFilename(midiFile.getName())
                    .withBpm(MidiFileHelper.getBPM())
                    .withTimeSignature(MidiFileHelper.getTimeSignature().toString())
                    .withDuration(MidiFileHelper.getDuration());

            // 4. Clear stale note state from any previously opened song before building the UI table
            MidiNoteMatcher.getInstance().reset();
            MidiFileProcessor.processMidi(sequence, midiFile.getName());

            return midiFileInfo;
        } catch (Exception e) {
            logger.error("Exception processing MIDI file. CAUSE {}", e.getMessage());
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

            MidiEventInfo event = new MidiEventInfo(" ");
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

    public static int findRowForNote(
            List<MidiEventInfo> eventInfos,
            long currentTick1920,
            double scale,
            long lookaheadTicks,
            int channel,
            int noteNumber,
            int lastHighlightedIndex) {
        if (eventInfos == null || eventInfos.isEmpty()) {
            return -1;
        }

        int start = Math.max(0, lastHighlightedIndex + 1);

        int match = searchNoteFrom(eventInfos, start, currentTick1920, scale, lookaheadTicks, channel, noteNumber);
        if (match >= 0) {
            return match;
        }

        return searchNoteFrom(eventInfos, 0, currentTick1920, scale, lookaheadTicks, channel, noteNumber);
    }

    private static int searchNoteFrom(
            List<MidiEventInfo> eventInfos,
            int startIndex,
            long currentTick1920,
            double scale,
            long lookaheadTicks,
            int channel,
            int noteNumber) {
        for (int i = startIndex; i < eventInfos.size(); i++) {
            MidiEvent event = eventInfos.get(i).getOriginalEvent();

            if (event.getMessage() instanceof ShortMessage sm
                    && sm.getCommand() == ShortMessage.NOTE_ON
                    && sm.getData2() > 0
                    && sm.getChannel() == channel
                    && sm.getData1() == noteNumber) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isPatchEvent(MidiEventInfo info) {
        if (info == null || info.getOriginalEvent() == null) return false;
        if (info.getOriginalEvent().getMessage() instanceof ShortMessage sm) {
            int cmd = sm.getCommand();
            int data1 = sm.getData1();
            return cmd == ShortMessage.PROGRAM_CHANGE
                    || (cmd == ShortMessage.CONTROL_CHANGE && (data1 == 0 || data1 == 32));
        }
        return false;
    }

    public static boolean hasPatchEvents(Sequence sequence) {
        if (sequence == null) return false;
        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (track.get(i).getMessage() instanceof ShortMessage sm) {
                    int cmd = sm.getCommand();
                    int d1 = sm.getData1();
                    if (cmd == ShortMessage.PROGRAM_CHANGE
                            || (cmd == ShortMessage.CONTROL_CHANGE && (d1 == 0 || d1 == 32))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static void ensureTrebleRange(Sequence sequence) {
        final int TREBLE_MIN_THRESHOLD = 53; // F3 (safe threshold for PSR-SX600 treble clef)
        int minKey = 127;
        boolean hasCh1Notes = false;

        System.out.println("Ensure in Treble Range");
        // 1. Scan all tracks for Channel 1 (channel == 0) notes to find the lowest pitch
        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (track.get(i).getMessage() instanceof ShortMessage sm &&
                        sm.getChannel() == 0 &&
                        sm.getCommand() == ShortMessage.NOTE_ON &&
                        sm.getData2() > 0) {
                    minKey = Math.min(minKey, sm.getData1());
                    hasCh1Notes = true;
                }
            }
        }

        // 2. If Channel 1 has notes dipping below the threshold, shift octaves up in memory
        if (hasCh1Notes && minKey < TREBLE_MIN_THRESHOLD) {
            int octavesToShift = (int) Math.ceil((TREBLE_MIN_THRESHOLD - minKey) / 12.0);
            int semitones = octavesToShift * 12;

            for (Track track : sequence.getTracks()) {
                for (int i = 0; i < track.size(); i++) {
                    if (track.get(i).getMessage() instanceof ShortMessage sm &&
                            sm.getChannel() == 0 &&
                            (sm.getCommand() == ShortMessage.NOTE_ON || sm.getCommand() == ShortMessage.NOTE_OFF)) {
                        try {
                            int shiftedKey = Math.min(127, sm.getData1() + semitones);
                            sm.setMessage(sm.getCommand(), sm.getChannel(), shiftedKey, sm.getData2());
                        } catch (InvalidMidiDataException e) {
                            e.printStackTrace();
                        }
                    }
                }
            }
        }
    }

    public static void ensureIndividualNotesInTrebleRange(Sequence sequence) {
        if (sequence == null) {
            return;
        }

        int baseOctave = AppProperties.getInstance().getPropertyAsInteger(BASE_OCTAVE, 0);
        int octaveOffsetSemitones = baseOctave * 12;

        // 55 (0x37) = F#2 on the PSR-SX600 hardware
        final int TREBLE_MIN_THRESHOLD = 55;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (track.get(i).getMessage() instanceof ShortMessage sm &&
                        sm.getChannel() == 0 &&
                        (sm.getCommand() == ShortMessage.NOTE_ON || sm.getCommand() == ShortMessage.NOTE_OFF)) {

                    // 1. Align MIDI pitch with baseOctave so Event List "A2" (69 when baseOctave=-1)
                    //    becomes actual Yamaha A2 (57 / 0x39) on the PSR-SX600
                    int adjustedKey = sm.getData1() + octaveOffsetSemitones;

                    // 2. Keep individual notes at or above Yamaha A2 (57) so PSR-SX600 stays in Treble Clef
                    if (adjustedKey < TREBLE_MIN_THRESHOLD) {
                        int octavesToShift = (int) Math.ceil((TREBLE_MIN_THRESHOLD - adjustedKey) / 12.0);
                        adjustedKey += octavesToShift * 12;
                    }

                    int finalKey = Math.max(0, Math.min(127, adjustedKey));

                    if (finalKey != sm.getData1()) {
                        try {
                            sm.setMessage(sm.getCommand(), sm.getChannel(), finalKey, sm.getData2());
                        } catch (InvalidMidiDataException e) {
                            e.printStackTrace();
                        }
                    }
                }
            }
        }
    }

    public static boolean isNoteOnEvent(MidiEventInfo info) {
        if (info == null || info.getOriginalEvent() == null) {
            return false;
        }
        if (info.getOriginalEvent().getMessage() instanceof ShortMessage sm) {
            return sm.getCommand() == ShortMessage.NOTE_ON && sm.getData2() > 0;
        }
        return false;
    }

    public static void transposeChannel1ByOctaves(Sequence sequence, int octaves) {
        if (sequence == null || octaves == 0) {
            return;
        }

        int semitoneShift = octaves * 12;

        System.out.println("Transpose by " + octaves + " octaves");
        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getMessage() instanceof ShortMessage sm) {
                    int command = sm.getCommand();
                    // Channel 1 in UI is 0-based channel 0 in javax.sound.midi
                    if (sm.getChannel() == 0
                            && (command == ShortMessage.NOTE_ON || command == ShortMessage.NOTE_OFF)) {
                        int originalNote = sm.getData1();
                        int transposedNote = Math.max(0, Math.min(127, originalNote + semitoneShift));

                        if (transposedNote != originalNote) {
                            try {
                                sm.setMessage(command, 0, transposedNote, sm.getData2());
                            } catch (InvalidMidiDataException e) {
                                logger.error("Failed to transpose note {} on Ch 1: {}", originalNote, e.getMessage());
                            }
                        }
                    }
                }
            }
        }
    }
}

