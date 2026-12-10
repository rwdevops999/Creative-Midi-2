package util.midi;

import entity.device.DeviceInfo;
import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import fx.component.ChannelIndicator;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.eventlist.editor.FileHandlerPane;
import util.app.AppInfo;
import util.voice.receiver.MultiChannelMidiReceiver;

import javax.sound.midi.*;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static java.lang.Thread.sleep;
import static util.midi.MidiUtil.findIndexForTick;

public class MultiMidiPlayer {
    private static final Logger logger = LoggerFactory.getLogger(MultiMidiPlayer.class);

    @Getter
    private static final MultiMidiPlayer instance = new MultiMidiPlayer();

    private MultiMidiPlayer() {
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

    public void play() {
        if (status == MidiPlayStatus.PAUSED && sequencer != null && sequencer.isOpen()) {
            resume();
            return;
        }

        stop();
        AppInfo.INSTANCE.setMidiPlaying(true);

        DeviceInfo dev = AppInfo.INSTANCE.getSelectedDevice();

        try {
            sequencer = MidiSystem.getSequencer(false);
            sequencer.open();

            if (channelReceiver == null) {
                channelReceiver = new MultiChannelMidiReceiver();
            }
            channelReceiver.setKeyboardReceiver(dev != null ? dev.getReceiver() : null);
            sequencer.getTransmitter().setReceiver(channelReceiver);

            sequencer.setSequence(sequenceToPlay);
            sequencer.setTickPosition(0);
            sequencer.start();
            status = MidiPlayStatus.PLAYING;

            startPlaybackTimer();

        } catch (MidiUnavailableException | InvalidMidiDataException e) {
            AppInfo.INSTANCE.setMidiPlaying(false);
            logger.error("Exception. CAUSE {} ", e.getMessage());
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
}
