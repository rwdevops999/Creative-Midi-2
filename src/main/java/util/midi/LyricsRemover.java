package util.midi;

import entity.midi.MidiEventInfo;

import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.Sequence;
import javax.sound.midi.Track;
import java.util.ArrayList;
import java.util.List;

public class LyricsRemover {
    public static void removeAllLyrics(Sequence sequence, List<MidiEventInfo> eventInfoList) {
        if (sequence == null) return;

        // 1. Remove all Lyric (0x05) MetaMessages from every track in the Sequence
        for (Track track : sequence.getTracks()) {
            List<MidiEvent> toRemove = new ArrayList<>();
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getMessage() instanceof MetaMessage meta && meta.getType() == 0x05) {
                    toRemove.add(event);
                }
            }
            toRemove.forEach(track::remove);
        }

        // 2. Remove matching Lyric entries from your MidiEventInfo list
        if (eventInfoList != null) {
            eventInfoList.removeIf(info ->
                    info.getOriginalEvent() != null
                            && info.getOriginalEvent().getMessage() instanceof MetaMessage meta
                            && meta.getType() == 0x05
            );
        }
    }
}
