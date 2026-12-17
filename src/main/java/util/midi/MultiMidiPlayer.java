package util.midi;

import entity.device.DeviceInfo;
import entity.midi.ChannelVoice;
import entity.midi.MidiEventInfo;
import entity.midi.MidiFileInfo;
import fx.component.ChannelIndicator;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.AppNotifications;
import util.OS;
import util.app.AppInfo;
import util.midi.MidiPlayStatus;
import util.properties.AppProperties;
import util.voice.receiver.MultiChannelMidiReceiver;

import javax.sound.midi.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static util.midi.MidiUtil.*;
import static util.properties.PropertyKeys.TARGET_PPQ;

public class MultiMidiPlayer {
    private static final Logger logger = LoggerFactory.getLogger(MultiMidiPlayer.class);

    @Getter
    private static final MultiMidiPlayer instance = new MultiMidiPlayer();

    private MultiMidiPlayer() {
    }

    private boolean muteChannels = true;
    public void setMuteChannels(boolean muteChannels) {
        this.muteChannels = muteChannels;

        if (this.channelReceiver == null) {
            this.channelReceiver = new MultiChannelMidiReceiver();
        }

        if (muteChannels) {
            silenceChannels4To8();
            this.channelReceiver.setMuteChannels(true);
        } else {
            this.channelReceiver.setMuteChannels(false);
            restoreVoicesForChannels4To8();
        }
    }

    private DeviceInfo dev;

    private Consumer<Boolean> onSuccessHandler = null;
    public void setOnSuccessHandler(Consumer<Boolean> handler) {
        this.onSuccessHandler = handler;
    }

    private Consumer<Boolean> onInterruptHandler = null;
    public void setOnInterruptHandler(Consumer<Boolean> handler) {
        this.onInterruptHandler = handler;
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

    @Getter
    private Sequence sequenceToPlay;

    public void setSequenceToPlay(Sequence sequenceToPlay) {
        indexVoicesForChannels4To8(sequenceToPlay);
        this.sequenceToPlay = sequenceToPlay;
    }

    @Getter
    @Setter
    private List<MidiEventInfo> midiEvents;

    private Sequencer sequencer;
    private AnimationTimer playbackTimer;
    private long pausedTick = 0L;

    private Supplier<Integer> highlightSupplier;
    private Consumer<Integer> highlightConsumer;

    private MultiChannelMidiReceiver channelReceiver;

    private static final int FIRST_VOICE_CH = 3; // MIDI channel 4 (0-based)
    private static final int LAST_VOICE_CH = 7;  // MIDI channel 8 (0-based)
    private static final int VOICE_CH_COUNT = LAST_VOICE_CH - FIRST_VOICE_CH + 1;

    @SuppressWarnings("unchecked")
    private final NavigableMap<Long, ChannelVoice>[] voiceTimeline = new NavigableMap[VOICE_CH_COUNT];

    private void restoreVoicesForChannels4To8() {
        if (channelReceiver == null) {
            return;
        }
        long rawTick = (sequencer != null) ? sequencer.getTickPosition() : 0L;

        try {
            for (int ch = FIRST_VOICE_CH; ch <= LAST_VOICE_CH; ch++) {
                NavigableMap<Long, ChannelVoice> map = voiceTimeline[ch - FIRST_VOICE_CH];
                if (map == null || map.isEmpty()) {
                    continue;
                }
                Map.Entry<Long, ChannelVoice> entry = map.floorEntry(rawTick);
                if (entry == null) {
                    entry = map.firstEntry();
                }
                ChannelVoice v = entry.getValue();
                channelReceiver.send(new ShortMessage(ShortMessage.CONTROL_CHANGE, ch, 0, v.msb()), -1);
                channelReceiver.send(new ShortMessage(ShortMessage.CONTROL_CHANGE, ch, 32, v.lsb()), -1);
                channelReceiver.send(new ShortMessage(ShortMessage.PROGRAM_CHANGE, ch, v.pc(), 0), -1);
            }
        } catch (InvalidMidiDataException e) {
            logger.error("Failed to restore voices for channels 4..8: {}", e.getMessage());
        }
    }

    private void indexVoicesForChannels4To8(Sequence sequence) {
        int[] curMsb = new int[VOICE_CH_COUNT];
        int[] curLsb = new int[VOICE_CH_COUNT];

        for (int i = 0; i < VOICE_CH_COUNT; i++) {
            voiceTimeline[i] = new TreeMap<>();
        }
        if (sequence == null) {
            return;
        }

        List<MidiEvent> filteredEvents = new ArrayList<>();
        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getMessage() instanceof ShortMessage sm) {
                    int ch = sm.getChannel();
                    if (ch >= FIRST_VOICE_CH && ch <= LAST_VOICE_CH) {
                        filteredEvents.add(event);
                    }
                }
            }
        }
        filteredEvents.sort(Comparator.comparingLong(MidiEvent::getTick));

        for (MidiEvent event : filteredEvents) {
            ShortMessage sm = (ShortMessage) event.getMessage();
            int idx = sm.getChannel() - FIRST_VOICE_CH;

            if (sm.getCommand() == ShortMessage.CONTROL_CHANGE) {
                if (sm.getData1() == 0) {
                    curMsb[idx] = sm.getData2();
                } else if (sm.getData1() == 32) {
                    curLsb[idx] = sm.getData2();
                }
            } else if (sm.getCommand() == ShortMessage.PROGRAM_CHANGE) {
                voiceTimeline[idx].put(event.getTick(), new ChannelVoice(curMsb[idx], curLsb[idx], sm.getData1()));
            }
        }
    }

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

    private final AtomicInteger lastMatchedRow = new AtomicInteger(-1);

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
            Receiver forwardingReceiver = new Receiver() {
                @Override
                public void send(MidiMessage message, long timeStamp) {
                    if (status != MidiPlayStatus.PLAYING) return;

                    // 1. Always send straight to the Yamaha keyboard first
                    channelReceiver.send(message, timeStamp);

                    // 2. Then highlight/scroll the matching Note On row
                    if (!(message instanceof ShortMessage sm)
                            || sm.getCommand() != ShortMessage.NOTE_ON
                            || sm.getData2() <= 0) {
                        return;
                    }

                    Sequence activeSequence = sequencer.getSequence();
                    int seqPpq = (activeSequence != null && activeSequence.getResolution() > 0)
                            ? activeSequence.getResolution()
                            : 480;
                    double targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480).doubleValue();
                    double scale = targetPPQ / seqPpq;

                    long currentTick = Math.round(sequencer.getTickPosition() * scale);
                    int channel = sm.getChannel();
                    int note = sm.getData1();

                    Platform.runLater(() -> {
                        int rowIndex = findRowForNote(
                                midiEvents,
                                currentTick,
                                scale,
                                Math.round(targetPPQ),
                                channel,
                                note,
                                lastMatchedRow.get()
                        );
                        if (rowIndex >= 0) {
                            lastMatchedRow.set(rowIndex);
                            if (highlightConsumer != null) {
                                highlightConsumer.accept(rowIndex);
                            }
                        }
                    });
                }

                @Override
                public void close() {
                    channelReceiver.close();
                }
            };
            sequencer.getTransmitter().setReceiver(forwardingReceiver);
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

        stop(false, false);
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

                MultiMidiPlayer.this.stop(false, false);
                return;
            }

            // 3. Update TableView scrolling / UI highlight
/*            if (highlightConsumer != null && highlightSupplier != null) {
                long currentTick = sequencer.getTickPosition();
                int currentHighlight = Math.max(0, highlightSupplier.get()); // Guard against -1
                int activeIndex = findIndexForTick(midiEvents, currentTick, currentHighlight);
                highlightConsumer.accept(activeIndex);
            } */

                Sequence activeSequence = sequencer.getSequence();

                int seqPpq = (activeSequence != null && activeSequence.getResolution() > 0)
                        ? activeSequence.getResolution()
                        : 480;
                double targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480).doubleValue();
                double scale = targetPPQ / seqPpq;

                long currentTick = Math.round(sequencer.getTickPosition() * scale);
/*                int activeIndex = findIndexForTick(midiEvents, currentTick, scale);
                highlightConsumer.accept(activeIndex); */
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

            MidiWriter.getInstance().sendAllNotesOff();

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
        stop(false, false); // Make sure that there is a clean start and put status on STOPPED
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

    public void stop(boolean interrupt, boolean closeFull) {
        status = MidiPlayStatus.STOPPED;

        if (playbackTimer != null) {
            playbackTimer.stop();
            playbackTimer = null;
        }

/*        if (sequencer != null) {
            if (sequencer.isRunning()) {
                sequencer.stop();
            }

            if (! OS.isWindows()) {
                // Flush hanging notes on macOS Gervill / CoreMIDI before closing!
                for (Transmitter transmitter : sequencer.getTransmitters()) {
                    Receiver receiver = transmitter.getReceiver();
                    if (receiver != null) {
                        MidiWriter.getInstance().sendAllNotesOff(receiver);
                    }
                }
            }


            if (sequencer.isOpen()) {
                sequencer.close();
            }
            sequencer = null;
        }
*/
        if (sequencer != null) {
            if (sequencer.isRunning()) {
                sequencer.stop();
            }

/*            if (! OS.isWindows()) {
                for (Transmitter transmitter : sequencer.getTransmitters()) {
                    Receiver receiver = transmitter.getReceiver();
                    if (receiver != null) {
                        MidiWriter.getInstance().sendAllNotesOff(receiver);
                    }
                }
            }
*/
            MidiWriter.getInstance().sendAllNotesOff();

//            sequencer.setTickPosition(0);

            if (closeFull) {

                if (sequencer.isOpen()) {
                    sequencer.close();
                }

                sequencer = null;
            }
        }

        if (channelReceiver != null) {
            channelReceiver.resetIndicators();
        }

        pausedTick = 0L;
        AppInfo.INSTANCE.setMidiPlaying(false);

        if (highlightConsumer != null) {
            highlightConsumer.accept(-1);
        }

        if (onInterruptHandler != null && interrupt) {
            onInterruptHandler.accept(true);
        }
    }

    public void loopFrom(long startTick) {
        long loopEndTick = findNextMarkerTick(sequenceToPlay, midiEvents, startTick);

        if (loopEndTick <= startTick) {
            return;
        }

        stop(false, false);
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

    private void silenceChannels4To8() {
        if (this.channelReceiver == null) {
            return;
        }
        try {
            for (int ch = FIRST_VOICE_CH; ch <= LAST_VOICE_CH; ch++) {
                this.channelReceiver.send(new ShortMessage(ShortMessage.CONTROL_CHANGE, ch, 123, 0), -1);
            }
        } catch (InvalidMidiDataException e) {
            logger.error("Failed to silence channels 4..8: {}", e.getMessage());
        }
    }
}
