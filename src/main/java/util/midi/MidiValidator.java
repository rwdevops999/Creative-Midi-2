package util.midi;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiFileFormat;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import java.io.File;
import java.io.IOException;

public class MidiValidator {

    public static boolean isValidMidiFile(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return false;
        }

        try {
            // 1. Fast header check (verifies the MThd header and SMF format 0, 1, or 2)
            MidiFileFormat fileFormat = MidiSystem.getMidiFileFormat(file);
            int type = fileFormat.getType(); // 0 = single track, 1 = multi-track, 2 = sequential

            // Most hardware keyboards only support SMF Format 0 and Format 1
            if (type != 0 && type != 1) {
                return false;
            }

            // 2. Optional deep check: ensure the sequence parses cleanly and has tracks
            Sequence sequence = MidiSystem.getSequence(file);
            return sequence.getTracks().length > 0 && sequence.getTickLength() > 0;

        } catch (InvalidMidiDataException | IOException e) {
            // Not a valid MIDI file or file cannot be read
            return false;
        }
    }
}
