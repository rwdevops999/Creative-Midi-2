package util.midi;

import entity.events.EventMbtPosition;

import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.Sequence;
import javax.sound.midi.Track;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MidiTimingHelper {

    public record TimeSigChange(long sequenceTick, int numerator, int denominator) {
        /** Ticks per beat in the given PPQ resolution */
        public double ticksPerBeat(int ppq) {
            return (ppq * 4.0) / denominator;
        }

        /** Ticks per full measure in the given PPQ resolution */
        public double ticksPerMeasure(int ppq) {
            return numerator * ticksPerBeat(ppq);
        }
    }

    /**
     * Collects all Time Signature (0x58) events from the sequence, sorted by sequenceTick.
     * Defaults to 4/4 at tick 0 if none is present.
     */
    public static List<TimeSigChange> getTimeSignatures(Sequence sequence) {
        List<TimeSigChange> list = new ArrayList<>();
        if (sequence != null) {
            for (Track track : sequence.getTracks()) {
                for (int i = 0; i < track.size(); i++) {
                    MidiEvent event = track.get(i);
                    if (event.getMessage() instanceof MetaMessage meta && meta.getType() == 0x58) {
                        byte[] data = meta.getData();
                        if (data.length >= 2) {
                            int num = data[0] & 0xFF;
                            int den = 1 << (data[1] & 0xFF); // 2^dd (e.g., 2 -> 4, 3 -> 8)
                            list.add(new TimeSigChange(event.getTick(), num, den));
                        }
                    }
                }
            }
        }
        list.sort(Comparator.comparingLong(TimeSigChange::sequenceTick));

        if (list.isEmpty() || list.get(0).sequenceTick() > 0) {
            list.add(0, new TimeSigChange(0L, 4, 4));
        }
        return list;
    }

    /**
     * Converts an MbtPosition (1-based Measure, 1-based Beat, 0-based Tick in targetPpq)
     * into an exact sequenceTick (in sequence.getResolution()).
     */
    public static long mbtToSequenceTick(Sequence sequence, EventMbtPosition pos, int targetPpq) {
        int seqPpq = sequence.getResolution();
        List<TimeSigChange> timeSigs = getTimeSignatures(sequence);

        int currentMeasure = 1;
        long currentSeqTick = 0;

        for (int i = 0; i < timeSigs.size(); i++) {
            TimeSigChange ts = timeSigs.get(i);
            double ticksPerMeasure = ts.ticksPerMeasure(seqPpq);

            if (i + 1 < timeSigs.size()) {
                long nextTsTick = timeSigs.get(i + 1).sequenceTick();
                int measuresInSegment = (int) Math.round((nextTsTick - currentSeqTick) / ticksPerMeasure);

                if (pos.measure() < currentMeasure + measuresInSegment) {
                    // Target measure falls inside this time signature segment
                    double ticksPerBeat = ts.ticksPerBeat(seqPpq);
                    long measureOffset = Math.round((pos.measure() - currentMeasure) * ticksPerMeasure);
                    long beatOffset = Math.round((pos.beat() - 1) * ticksPerBeat);
                    long subBeatOffset = Math.round((double) pos.tick() * seqPpq / targetPpq);
                    return currentSeqTick + measureOffset + beatOffset + subBeatOffset;
                }

                currentMeasure += measuresInSegment;
                currentSeqTick = nextTsTick;
            } else {
                // Last (or only) time signature segment
                double ticksPerBeat = ts.ticksPerBeat(seqPpq);
                long measureOffset = Math.round((pos.measure() - currentMeasure) * ticksPerMeasure);
                long beatOffset = Math.round((pos.beat() - 1) * ticksPerBeat);
                long subBeatOffset = Math.round((double) pos.tick() * seqPpq / targetPpq);
                return currentSeqTick + measureOffset + beatOffset + subBeatOffset;
            }
        }
        return 0L;
    }

    /**
     * Scales a sequenceTick (in sequence.getResolution()) to tableTick (in targetPpq).
     */
    public static long sequenceTickToTableTick(Sequence sequence, long sequenceTick, int targetPpq) {
        int seqPpq = sequence.getResolution();
        if (seqPpq == targetPpq) return sequenceTick;
        return Math.round((double) sequenceTick * targetPpq / seqPpq);
    }
}