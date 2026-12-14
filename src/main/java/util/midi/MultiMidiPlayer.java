package util.midi;

import entity.device.DeviceInfo;
import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import fx.component.ChannelIndicator;
import javafx.animation.AnimationTimer;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.AppNotifications;
import util.app.AppInfo;
import util.midi.MidiPlayStatus;
import util.voice.receiver.MultiChannelMidiReceiver;

import javax.sound.midi.*;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static util.midi.MidiUtil.findIndexForTick;
import static util.midi.MidiUtil.findNextMarkerTick;

public class MultiMidiPlayer {
    private static final Logger logger = LoggerFactory.getLogger(MultiMidiPlayer.class);

    @Getter
    private static final MultiMidiPlayer instance = new MultiMidiPlayer();

    private MultiMidiPlayer() {
    }

    private DeviceInfo dev;

    private Consumer<Boolean> onSuccessHandler = null;

    public void setOnSuccessHandler(Consumer<Boolean> handler) {
        this.onSuccessHandler = handler;
    }

    public void setCommunicationDevice(DeviceInfo dev) {
        this.dev = dev;
        if (channelReceiver != null) {
            channelReceiver.setKeyboardReceiver(dev != null ? dev.getReceiver() : null);
        }
    }

    @Getter
    @Setter
    private MidiFileInfo midiFileInfo;

    private MidiPlayStatus status = MidiPlayStatus.STOPPED;

    @Setter
    @Getter
    private Sequence sequenceToPlay;

    @Getter
    @Setter
    private List<MidiEventInfo> midiEvents;

    private Sequencer sequencer;
    private AnimationTimer playbackTimer;
    private long pausedTick = 0L;

    private Supplier<Integer> highlightSupplier;
    private Consumer<Integer> highlightConsumer;

    private MultiChannelMidiReceiver channelReceiver;

    public void setChannelIndicators(Map<Integer, ChannelIndicator> indicators) {
        if (this.channelReceiver == null) {
            this.channelReceiver = new MultiChannelMidiReceiver(indicators);
        } else {
            this.channelReceiver.setIndicators(indicators);
        }
    }

    public boolean isPaused() {
        return status == MidiPlayStatus.PAUSED;
    }

    public boolean isPlaying() {
        return status == MidiPlayStatus.PLAYING;
    }

    public void setHighlightHandlers(Supplier<Integer> supplier, Consumer<Integer> consumer) {
        this.highlightSupplier = supplier;
        this.highlightConsumer = consumer;
    }

    private boolean setupDevice() {
        boolean success = false;
        try {
            if (sequencer != null && sequencer.isOpen()) {
                sequencer.close();
            }
            sequencer = MidiSystem.getSequencer(false);
            sequencer.open();

            if (channelReceiver == null) {
                channelReceiver = new MultiChannelMidiReceiver();
            }
            channelReceiver.setKeyboardReceiver(dev != null ? dev.getReceiver() : null);
            sequencer.getTransmitter().setReceiver(channelReceiver);
            success = true;
        } catch (MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
            AppInfo.INSTANCE.setMidiPlaying(false);
        }

        return success;
    }

    public void play() {
        if (status == MidiPlayStatus.PAUSED && sequencer != null && sequencer.isOpen()) {
            resume();
            return;
        }

        stop();
        AppInfo.INSTANCE.setMidiPlaying(true);

        if (setupDevice()) {
            try {
                sequencer.setSequence(sequenceToPlay);
                sequencer.setTickPosition(0);
                sequencer.start();
                status = MidiPlayStatus.PLAYING;

                startPlaybackTimer();
            } catch (InvalidMidiDataException e) {
                AppInfo.INSTANCE.setMidiPlaying(false);
                logger.error("Exception. CAUSE {} ", e.getMessage());
            }
        }
    }

    private void startPlaybackTimer() {
        if (playbackTimer != null) {
            playbackTimer.stop();
        }

        playbackTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
            if (sequencer == null) {
                stop();
                return;
            }

            // 1. If paused, do nothing and wait for resume()
            if (status == MidiPlayStatus.PAUSED) {
                return;
            }

            // 2. Check if sequencer naturally reached the end of the entire sequence
            if (!sequencer.isRunning() || sequencer.getTickPosition() >= sequencer.getTickLength()) {
                if  (onSuccessHandler != null) {
                    onSuccessHandler.accept(true);
                }

                MultiMidiPlayer.this.stop();
                return;
            }

            // 3. Update TableView scrolling / UI highlight
            if (highlightConsumer != null && highlightSupplier != null) {
                long currentTick = sequencer.getTickPosition();
                int currentHighlight = Math.max(0, highlightSupplier.get()); // Guard against -1
                int activeIndex = findIndexForTick(midiEvents, currentTick, currentHighlight);
                highlightConsumer.accept(activeIndex);
            }
            }
        };

        playbackTimer.start();
    }

    public void pause() {
        if (status == MidiPlayStatus.PLAYING && sequencer != null && sequencer.isRunning()) {
            pausedTick = sequencer.getTickPosition();
            status = MidiPlayStatus.PAUSED;
            sequencer.stop();

            if (playbackTimer != null) {
                playbackTimer.stop();
            }

            if (channelReceiver != null) {
                channelReceiver.resetIndicators();
            }

            if (highlightConsumer != null) {
                highlightConsumer.accept(-1);
            }

            AppInfo.INSTANCE.setMidiPlaying(false);
        }
    }

    public void resume() {
        if (status == MidiPlayStatus.PAUSED && sequencer != null && sequencer.isOpen()) {
            sequencer.setTickPosition(pausedTick);
            status = MidiPlayStatus.PLAYING; // Set status BEFORE sequencer.start()!
            sequencer.start();

            if (playbackTimer != null) {
                playbackTimer.start();
            } else {
                startPlaybackTimer();
            }
            AppInfo.INSTANCE.setMidiPlaying(true);
        }
    }

    public void playFrom(long tick) {
        stop(); // Make sure that there is a clean start and put status on STOPPED
        AppInfo.INSTANCE.setMidiPlaying(true);

        if (setupDevice()) {
            try {
                // Load the sequence and set the position
                sequencer.setSequence(sequenceToPlay);
                sequencer.setTickPosition(tick);

                // Send all Program Changes, Bank Selects and Volumes which are situated before 'tick'
                if (tick > 0) {
                    sendInitialChannelSettingsBeforeTick(tick);
                }

                status = MidiPlayStatus.PLAYING;
                sequencer.start();

                startPlaybackTimer();

            } catch (InvalidMidiDataException e) {
                AppInfo.INSTANCE.setMidiPlaying(false);
                logger.error("Exception. CAUSE {} ", e.getMessage());
            }
        }
    }

    private void sendInitialChannelSettingsBeforeTick(long targetTick) {
        if (sequenceToPlay == null || channelReceiver == null) return;

        for (Track track : sequenceToPlay.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getTick() >= targetTick) {
                    break; // This track is sorted on tick, so we can stop
                }

                MidiMessage msg = event.getMessage();
                if (msg instanceof ShortMessage sm) {
                    int cmd = sm.getCommand();
                    // Send only settings (instrument, volume, panning, pitch) and not old notes
                    if (cmd == ShortMessage.PROGRAM_CHANGE || cmd == ShortMessage.CONTROL_CHANGE || cmd == ShortMessage.PITCH_BEND) {
                        channelReceiver.send(sm, -1);
                    }
                }
            }
        }
    }

    public void stop() {
        status = MidiPlayStatus.STOPPED;

        if (playbackTimer != null) {
            playbackTimer.stop();
            playbackTimer = null;
        }

        if (sequencer != null) {
            if (sequencer.isRunning()) {
                sequencer.stop();
            }
            if (sequencer.isOpen()) {
                sequencer.close();
            }
            sequencer = null;
        }

        if (channelReceiver != null) {
            channelReceiver.resetIndicators();
        }

        pausedTick = 0L;
        AppInfo.INSTANCE.setMidiPlaying(false);

        if (highlightConsumer != null) {
            highlightConsumer.accept(-1);
        }
    }

    public void loopFrom(long startTick) {
        long loopEndTick = findNextMarkerTick(sequenceToPlay, midiEvents, startTick);

        if (loopEndTick <= startTick) {
            return;
        }

        stop();
        AppInfo.INSTANCE.setMidiPlaying(true);

        if (setupDevice()) {
            try {
                sequencer.setSequence(sequenceToPlay);
                sequencer.setTickPosition(startTick);

                // Send all instruments/volumes situated before startTick
                if (startTick > 0) {
                    sendInitialChannelSettingsBeforeTick(startTick);
                }

                // Set up the infinite loop for startTick till the next marker (or the end)
                sequencer.setLoopStartPoint(startTick);
                sequencer.setLoopEndPoint(loopEndTick);
                sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);

                status = MidiPlayStatus.PLAYING;
                sequencer.start();

                startPlaybackTimer();
            } catch (InvalidMidiDataException e) {
                AppInfo.INSTANCE.setMidiPlaying(false);
                logger.error("Exception. CAUSE {} ", e.getMessage());
            }
        }
    }
}
