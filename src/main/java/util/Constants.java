package util;

import java.util.Map;

public class Constants {

    public static final int APP_WIDTH = 1024;
    public static final int APP_HEIGHT = 768; // 3/4 of WIDTH

    public static final int MONITOR_HEIGHT = 100;

    public static final String SCENE_SPA="SPA";

    public static final int OS_MAC=0;
    public static final int OS_WINDOWS=1;

    // Midi Constants
    public static final int TEMPO_EVENT = 0x51;
    public static final int TIME_SIGNATURE_EVENT = 0x58;

    public final static String[] BASE_NOTES = {"C", "C#", "D", "E♭", "E", "F", "F#", "G", "G#", "A", "B♭", "B"};

    public static final int CHANNEL_RIGHT1 = 0;
    public static final int CHANNEL_LEFT = 1;
    public static final int CHANNEL_RIGHT2 = 2;

    public static final int CHANNEL_STYLE = 3;

    public static final String MONITOR_ACTION_CLEAR = "Clear";
    public static final String MONITOR_ACTION_EXPORT = "Export";

    public static final String[] XF_ACCIDENTALS = {"bbb", "bb", "b", "", "#", "##", "###"};
    public static final String[] XF_NOTES = {"", "C", "D", "E", "F", "G", "A", "B"};

    public static final Map<Integer, String> XF_CHORD_TYPES = Map.ofEntries(
            Map.entry(0x00, ""),        // Major
            Map.entry(0x01, "6"),
            Map.entry(0x02, "M7"),
            Map.entry(0x03, "M7(#11)"),
            Map.entry(0x04, "(9)"),
            Map.entry(0x05, "M7(9)"),
            Map.entry(0x06, "6(9)"),
            Map.entry(0x07, "aug"),
            Map.entry(0x08, "m"),       // Minor
            Map.entry(0x09, "m6"),
            Map.entry(0x0A, "m7"),
            Map.entry(0x0B, "m7b5"),
            Map.entry(0x0C, "m(9)"),
            Map.entry(0x0D, "m7(9)"),
            Map.entry(0x0E, "m7(11)"),
            Map.entry(0x0F, "mM7"),
            Map.entry(0x10, "mM7(9)"),
            Map.entry(0x11, "dim"),
            Map.entry(0x12, "dim7"),
            Map.entry(0x13, "7"),
            Map.entry(0x14, "7sus4"),
            Map.entry(0x15, "7b5"),
            Map.entry(0x16, "7(9)"),
            Map.entry(0x17, "7(#11)"),
            Map.entry(0x18, "7(13)"),
            Map.entry(0x19, "7(b9)"),
            Map.entry(0x1A, "7(b13)"),
            Map.entry(0x1B, "7(#9)"),
            Map.entry(0x1C, "M7aug"),
            Map.entry(0x1D, "7aug"),
            Map.entry(0x1E, "1+8"),
            Map.entry(0x1F, "1+5"),
            Map.entry(0x20, "sus4"),
            Map.entry(0x21, "1+2+5"),
            Map.entry(0x22, "N.C.")
    );
}
