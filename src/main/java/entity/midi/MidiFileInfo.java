package entity.midi;

public record MidiFileInfo(String fileName, Integer bpm, String timeSignature, String duration) {
        // Extra constructor die arg2 en arg3 op null zet
        public MidiFileInfo() {
            this(null, null, null, null);
        }

    public MidiFileInfo withFilename(String name) {
        return new MidiFileInfo(name, this.bpm, this.timeSignature, this.duration);
    }

    public MidiFileInfo withBpm(Integer bpm) {
        return new MidiFileInfo(this.fileName, bpm, this.timeSignature, this.duration);
    }

    public MidiFileInfo withTimeSignature(String signature) {
        return new MidiFileInfo(this.fileName, this.bpm, signature, this.duration);
    }

    public MidiFileInfo withDuration(String dur) {
        return new MidiFileInfo(this.fileName, this.bpm, this.timeSignature, dur);
    }
}
