package util.midi;

import javax.sound.midi.*;
import java.io.File;
import java.util.Set;

public class MidiExtensions {
    public static void addEmptyBarAtEnd(File inputFile, File outputFile) throws Exception {
        Sequence sequence = MidiSystem.getSequence(inputFile);

        // Alleen werken met PPQ (ticks per beat), wat standaard is voor bijna alle MIDI/Style files
        if (sequence.getDivisionType() != Sequence.PPQ) {
            throw new IllegalArgumentException("Alleen PPQ division type wordt ondersteund.");
        }

        int ppq = sequence.getResolution();

        // Standaard 4/4 maat (4 kwartnoten). Pas aan of lees MetaMessage 0x58 uit bij andere maatsoorten.
        int numerator = 4;
        int denominator = 4;

        // Optioneel: zoek de laatste Time Signature (0x58) in track 0
        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiMessage msg = track.get(i).getMessage();
                if (msg instanceof MetaMessage meta && meta.getType() == 0x58) {
                    byte[] data = meta.getData();
                    numerator = data[0] & 0xFF;
                    denominator = (int) Math.pow(2, data[1] & 0xFF);
                }
            }
        }

        // Bereken ticks voor 1 maat
        long ticksPerBar = (long) ppq * numerator * 4 / denominator;

        // Bepaal de totale lengte over alle tracks heen zodat elke track even lang wordt
        long maxTick = 0;
        for (Track track : sequence.getTracks()) {
            if (track.size() > 0) {
                long lastTick = track.get(track.size() - 1).getTick();
                if (lastTick > maxTick) {
                    maxTick = lastTick;
                }
            }
        }

        long newEndTick = maxTick + ticksPerBar;

        // Verplaats het End-of-Track event (0x2F) op elke track naar newEndTick
        for (Track track : sequence.getTracks()) {
            MidiEvent endOfTrackEvent = null;

            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                MidiMessage msg = event.getMessage();
                if (msg instanceof MetaMessage meta && meta.getType() == 0x2F) {
                    endOfTrackEvent = event;
                    break;
                }
            }

            if (endOfTrackEvent != null) {
                track.remove(endOfTrackEvent);
            }

            MetaMessage newEndMsg = new MetaMessage(0x2F, new byte[0], 0);
            track.add(new MidiEvent(newEndMsg, newEndTick));
        }

        // Schrijf terug in exact hetzelfde MIDI-formaat (meestal type 0 of 1)
        int[] supportedTypes = MidiSystem.getMidiFileTypes(sequence);
        int fileType = supportedTypes.length > 0 ? supportedTypes[0] : 1;
        MidiSystem.write(sequence, fileType, outputFile);
    }

    private static final int META_END_OF_TRACK = 0x2F;

/*        Set<Integer> allowedMetaTypes = new HashSet<>();
        allowed.add(0x05);
        allowed.add(0x7F);
*/

    public static void mergeMetaEvents(
            File sourceMetaFile,
            File targetFile,
            File outputFile,
            Set<Integer> allowedMetaTypes // e.g., Set.of(0x51, 0x58) for tempo & time sig, or null for all
    ) throws Exception {

        Sequence sourceSeq = MidiSystem.getSequence(sourceMetaFile);
        Sequence targetSeq = MidiSystem.getSequence(targetFile);

        if (sourceSeq.getDivisionType() != Sequence.PPQ || targetSeq.getDivisionType() != Sequence.PPQ) {
            throw new IllegalArgumentException("Only PPQ timing division is supported.");
        }

        double tickScale = (double) targetSeq.getResolution() / sourceSeq.getResolution();

        // Ensure target has at least one track (Track 0 = conductor track in SMF Type 1)
        Track targetTrack = targetSeq.getTracks().length > 0
                ? targetSeq.getTracks()[0]
                : targetSeq.createTrack();

        for (Track srcTrack : sourceSeq.getTracks()) {
            for (int i = 0; i < srcTrack.size(); i++) {
                MidiEvent event = srcTrack.get(i);
                MidiMessage msg = event.getMessage();

                if (msg instanceof MetaMessage meta) {
                    int type = meta.getType();
                    if (type == META_END_OF_TRACK) continue;
                    if (allowedMetaTypes != null && !allowedMetaTypes.contains(type)) continue;

                    long scaledTick = Math.round(event.getTick() * tickScale);
                    MidiMessage clonedMsg = (MidiMessage) meta.clone();
                    targetTrack.add(new MidiEvent(clonedMsg, scaledTick));
                }
            }
        }

        // Write as SMF Type 1 (or keep target's original type if preferred)
        int fileType = targetSeq.getTracks().length > 1 ? 1 : 0;
        MidiSystem.write(targetSeq, fileType, outputFile);
    }
}
