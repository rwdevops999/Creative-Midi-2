package util.midi;

import javax.sound.midi.*;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static util.Util.insertTimestamp;

public class MidiMerger {
    public String mergeMidiParallel(String midi1FileName, String midi2FileName, boolean stripLeadingSilence) throws Exception {
        File file1 = new File(midi1FileName);
        File file2 = new File(midi2FileName);

        Sequence seq1 = MidiSystem.getSequence(file1);
        Sequence seq2 = MidiSystem.getSequence(file2);

        if (seq1.getDivisionType() != Sequence.PPQ || seq2.getDivisionType() != Sequence.PPQ) {
            throw new IllegalArgumentException("Only PPQ-based MIDI files are supported.");
        }

        int resolution = seq1.getResolution();
        double tickScale = (double) resolution / seq2.getResolution();
        int beatsPerBar = 4; // Set to 3 for 3/4 time
        long ticksPerBar = (long) resolution * beatsPerBar;

        long trimTicks1 = 0L;
        long trimTicks2 = 0L;

        if (stripLeadingSilence) {
            long firstNote2 = findFirstNoteTick(seq2, tickScale);
            trimTicks2 = (firstNote2 / ticksPerBar) * ticksPerBar;
        }

        long lastEventTick1 = findLastMusicalTick(seq1, 1.0);
        long file2StartOffset = ((lastEventTick1 / ticksPerBar) + 1) * ticksPerBar;

        Track[] tracks1 = seq1.getTracks();
        Track[] tracks2 = seq2.getTracks();
        int maxTracks = Math.max(tracks1.length, tracks2.length);

        List<List<MidiEvent>> cleanTracks = new ArrayList<>();

        for (int t = 0; t < maxTracks; t++) {
            List<MidiEvent> events = new ArrayList<>();

            // 1. Copy File 1 events and close any hanging notes before File 2 starts
            if (t < tracks1.length) {
                copyAndSanitize(tracks1[t], events, 1.0, trimTicks1, 0L, true, file2StartOffset - 1);
            }

            // 2. Append File 2 events into the same track
            if (t < tracks2.length) {
                long endLimit = Math.round(seq2.getTickLength() * tickScale) + file2StartOffset;
                copyAndSanitize(tracks2[t], events, tickScale, trimTicks2, file2StartOffset, false, endLimit);
            }

            events.sort((a, b) -> {
                int tickCmp = Long.compare(a.getTick(), b.getTick());
                if (tickCmp != 0) return tickCmp;
                boolean aMeta = a.getMessage() instanceof MetaMessage;
                boolean bMeta = b.getMessage() instanceof MetaMessage;
                return Boolean.compare(bMeta, aMeta);
            });

            // Veranker tick 0 op Track 0 zodat Cakewalk de lege maat 1 niet wegknipt
            if (t == 0 && !events.isEmpty() && events.get(0).getTick() > 0L) {
                MetaMessage anchor = new MetaMessage();
                anchor.setMessage(0x03, new byte[0], 0);
                events.add(0, new MidiEvent(anchor, 0L));
            }

            // Only keep tracks that actually have events
            if (!events.isEmpty()) {
                cleanTracks.add(events);
            }
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
        String timestamp = LocalDateTime.now().format(formatter);
        String mergedFileName = insertTimestamp(midi1FileName, timestamp);

        File outputFile = new File(mergedFileName);

        writeStandardMidiFile(outputFile, resolution, cleanTracks);

        return mergedFileName;
    }

    private static void copyAndSanitize(Track source, List<MidiEvent> dest, double tickScale,
                                        long trimLeadingTicks, long appendOffset,
                                        boolean isFirstFile, long closeNotesTick) throws InvalidMidiDataException {
        // Track active notes [channel][pitch] to prevent hanging/overlapping notes
        boolean[][] activeNotes = new boolean[16][128];

        for (int i = 0; i < source.size(); i++) {
            MidiEvent event = source.get(i);
            MidiMessage msg = event.getMessage();
            long scaledTick = Math.round(event.getTick() * tickScale);

            if (msg instanceof MetaMessage) {
                MetaMessage meta = (MetaMessage) msg;
                int type = meta.getType();

                // Strip End-of-Track (written automatically at end) and problematic port/prefix events
                if (type == 0x2F || type == 0x20 || type == 0x21) continue;

                // Strip duplicate headers/signatures from File 2
                if (!isFirstFile && (type == 0x03 || type == 0x04 || type == 0x58 || type == 0x59)) continue;

                // Pin File 1 setup metadata (including 1-sharp Key Signature 0x59) to tick 0
                if (isFirstFile && scaledTick <= trimLeadingTicks) {
                    dest.add(new MidiEvent((MidiMessage) msg.clone(), 0L));
                    continue;
                }
            }

            // Skip SysEx messages that can trigger Cakewalk parser exceptions
            if (msg instanceof SysexMessage) continue;

            long adjustedTick = Math.max(0L, scaledTick - trimLeadingTicks) + appendOffset;

            if (msg instanceof ShortMessage) {
                ShortMessage sm = (ShortMessage) msg;
                int cmd = sm.getCommand();
                int ch = sm.getChannel();
                int data1 = sm.getData1();
                int data2 = sm.getData2();

                if (cmd == ShortMessage.NOTE_ON && data2 > 0) {
                    // If this pitch is already active, close it first so Cakewalk never sees double Note-Ons
                    if (activeNotes[ch][data1]) {
                        ShortMessage off = new ShortMessage(ShortMessage.NOTE_OFF, ch, data1, 0);
                        dest.add(new MidiEvent(off, adjustedTick));
                    }
                    activeNotes[ch][data1] = true;
                } else if (cmd == ShortMessage.NOTE_OFF || (cmd == ShortMessage.NOTE_ON && data2 == 0)) {
                    activeNotes[ch][data1] = false;
                }
            }

            dest.add(new MidiEvent((MidiMessage) msg.clone(), adjustedTick));
        }

        // Force-close any notes still left open at the end of this part
        for (int ch = 0; ch < 16; ch++) {
            for (int pitch = 0; pitch < 128; pitch++) {
                if (activeNotes[ch][pitch]) {
                    ShortMessage off = new ShortMessage(ShortMessage.NOTE_OFF, ch, pitch, 0);
                    dest.add(new MidiEvent(off, Math.max(0L, closeNotesTick)));
                }
            }
        }
    }

    private static void writeStandardMidiFile(File file, int resolution, List<List<MidiEvent>> tracks) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            // MThd Header Chunk
            out.writeBytes("MThd");
            out.writeInt(6); // Header length
            out.writeShort(tracks.size() == 1 ? 0 : 1); // Format 0 or 1
            out.writeShort(tracks.size()); // Number of tracks
            out.writeShort(resolution); // PPQ division

            for (List<MidiEvent> trackEvents : tracks) {
                ByteArrayOutputStream trackBytes = new ByteArrayOutputStream();
                long lastTick = 0L;

                for (MidiEvent ev : trackEvents) {
                    long tick = ev.getTick();
                    long delta = Math.max(0L, tick - lastTick);
                    lastTick = tick;

                    writeVarLen(trackBytes, delta);
                    MidiMessage msg = ev.getMessage();

                    if (msg instanceof MetaMessage) {
                        MetaMessage meta = (MetaMessage) msg;
                        byte[] data = meta.getData();
                        trackBytes.write(0xFF);
                        trackBytes.write(meta.getType());
                        writeVarLen(trackBytes, data.length);
                        trackBytes.write(data);
                    } else {
                        // Write explicit status byte every time (no ambiguous running status)
                        trackBytes.write(msg.getMessage());
                    }
                }

                // Append single clean End-of-Track (0xFF 0x2F 0x00)
                writeVarLen(trackBytes, 0L);
                trackBytes.write(0xFF);
                trackBytes.write(0x2F);
                trackBytes.write(0x00);

                // MTrk Track Chunk
                out.writeBytes("MTrk");
                out.writeInt(trackBytes.size());
                trackBytes.writeTo(out);
            }
        }
    }

    private static void writeVarLen(OutputStream out, long value) throws IOException {
        long buffer = value & 0x7F;
        while ((value >>= 7) > 0) {
            buffer <<= 8;
            buffer |= ((value & 0x7F) | 0x80);
        }
        while (true) {
            out.write((int) (buffer & 0xFF));
            if ((buffer & 0x80) != 0) buffer >>= 8;
            else break;
        }
    }

    private static long findFirstNoteTick(Sequence seq, double tickScale) {
        long earliest = Long.MAX_VALUE;
        for (Track track : seq.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiMessage msg = track.get(i).getMessage();
                if (msg instanceof ShortMessage) {
                    ShortMessage sm = (ShortMessage) msg;
                    if (sm.getCommand() == ShortMessage.NOTE_ON && sm.getData2() > 0) {
                        earliest = Math.min(earliest, Math.round(track.get(i).getTick() * tickScale));
                    }
                }
            }
        }
        return (earliest == Long.MAX_VALUE) ? 0L : earliest;
    }

    private static long findLastMusicalTick(Sequence seq, double tickScale) {
        long latest = 0L;
        for (Track track : seq.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent ev = track.get(i);
                if (!(ev.getMessage() instanceof MetaMessage)) {
                    latest = Math.max(latest, Math.round(ev.getTick() * tickScale));
                }
            }
        }
        return latest;
    }
}
