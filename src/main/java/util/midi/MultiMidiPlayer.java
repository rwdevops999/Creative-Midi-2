package util.midi;

import lombok.Getter;

public class MultiMidiPlayer {
    @Getter
    private static final MultiMidiPlayer instance = new MultiMidiPlayer();

    private MultiMidiPlayer() {
    }

    public void play() {
    }

    public void playFromTo(int from, int to) {
    }

    public void loopFromTo(int from, int to) {
    }

    public void stop() {
    }

    public void pause() {
    }

    public void continuePlay() {
    }
}
