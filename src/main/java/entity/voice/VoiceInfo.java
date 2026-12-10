package entity.voice;

public record VoiceInfo(int msb, int lsb, int pc, String voiceName) {
    public static final VoiceInfo DEFAULT_PIANO = new VoiceInfo(0, 115, 0, "Concert Grand Piano");
}
