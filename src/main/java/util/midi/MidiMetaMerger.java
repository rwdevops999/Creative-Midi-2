package util.midi;

import javax.sound.midi.*;
import java.io.File;
import java.util.Set;

public class MidiMetaMerger {

    // 0x2F = End of Track (always skip)
    private static final int META_END_OF_TRACK = 0x2F;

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