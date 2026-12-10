package util.voice.receiver;

import fx.component.ChannelIndicator;
import javafx.application.Platform;
import lombok.Setter;
import util.midi.MidiHelper;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import java.util.Map;

import static util.Constants.CHANNEL_STYLE;

import static util.Constants.CHANNEL_STYLE;

public class MultiChannelMidiReceiver implements Receiver {
    private MidiHelper midiHelper = MidiHelper.getInstance();

    private Map<Integer, ChannelIndicator> indicators;

    private boolean[] indicatorStatus = new boolean[16];
    private boolean[] buttonStatus = new boolean[16];
    private int[][] activeNotes = new int[16][128];

    @Setter
    private Receiver keyboardReceiver;

    public MultiChannelMidiReceiver() {
        super();
    }

    public MultiChannelMidiReceiver(Map<Integer, ChannelIndicator> channelIndicators) {
        this();
        indicators = channelIndicators;
    }

    @Override
    public void send(MidiMessage message, long timeStamp) {
        if (!(message instanceof ShortMessage sm)) {
            return;
        }

        int channel = sm.getChannel();
        int command = sm.getCommand();

        if (channel > 2 && channel < 9) {
            return;
        }

        // Bewaar welke noten momenteel lopen (ook als het kanaal gemute is)
        if (command == ShortMessage.NOTE_ON) {
            activeNotes[channel][sm.getData1()] = sm.getData2();
        } else if (command == ShortMessage.NOTE_OFF) {
            activeNotes[channel][sm.getData1()] = 0;
        }

        int targetIndicatorChannel = (channel >= 9 && channel <= 15) ? CHANNEL_STYLE : channel;

        boolean listen = true;
        if (channel >= 0 && channel < 3) {
            var listenProp = midiHelper.getListen().get(channel);
            if (listenProp != null && !listenProp.get()) {
                listen = false;
            }
        } else if (channel >= 9 && channel <= 15) {
            var listenProp = midiHelper.getListen().get(CHANNEL_STYLE);
            if (listenProp != null && !listenProp.get()) {
                listen = false;
            }
        }

        if (!listen) {
            if (buttonStatus[channel]) {
                midiHelper.soundOff(channel);
                updateUIIndicator(targetIndicatorChannel, false);
                buttonStatus[channel] = false;
            }
            return;
        }

        // Als het kanaal hiervoor uit stond (buttonStatus was false), herstart dan lopende noten
        if (!buttonStatus[channel]) {
            buttonStatus[channel] = true;
            retriggerActiveNotes(channel, sm, timeStamp);
        }

        if (keyboardReceiver != null) {
            keyboardReceiver.send(message, timeStamp);
        }

        if (command == ShortMessage.NOTE_ON) {
            int velocity = sm.getData2();
            if (velocity > 0) {
                updateUIIndicator(targetIndicatorChannel, true);
            } else {
                updateUIIndicator(targetIndicatorChannel, false);
            }
        } else if (command == ShortMessage.NOTE_OFF) {
            updateUIIndicator(targetIndicatorChannel, false);
        }
    }

    private void retriggerActiveNotes(int channel, ShortMessage currentMsg, long timeStamp) {
        if (keyboardReceiver == null) return;
        try {
            int currentNote = (currentMsg.getCommand() == ShortMessage.NOTE_ON) ? currentMsg.getData1() : -1;
            for (int note = 0; note < 128; note++) {
                if (note == currentNote) continue;
                int velocity = activeNotes[channel][note];
                if (velocity > 0) {
                    keyboardReceiver.send(new ShortMessage(ShortMessage.NOTE_ON, channel, note, velocity), timeStamp);
                }
            }
        } catch (InvalidMidiDataException ignored) {
        }
    }

    private void updateUIIndicator(int targetChannel, boolean turnOn) {
        if (indicators != null && indicators.containsKey(targetChannel)) {
            if (indicatorStatus[targetChannel] != turnOn) {
                indicatorStatus[targetChannel] = turnOn;
                Platform.runLater(() -> {
                    ChannelIndicator indicator = indicators.get(targetChannel);
                    if (indicator != null) {
                        indicator.setActive(turnOn);
                    }
                });
            }
        }
    }

    public void resetIndicators() {
        for (int i = 0; i < 16; i++) {
            buttonStatus[i] = false;
            indicatorStatus[i] = false;
            for (int note = 0; note < 128; note++) {
                activeNotes[i][note] = 0;
            }
            updateUIIndicator(i, false);
        }
        if (CHANNEL_STYLE < 16) {
            indicatorStatus[CHANNEL_STYLE] = false;
        }
        updateUIIndicator(CHANNEL_STYLE, false);
    }

    @Override
    public void close() {
    }

    public void setIndicators(Map<Integer, ChannelIndicator> indicators) {
        this.indicators = indicators;
        java.util.Arrays.fill(this.indicatorStatus, false);
    }
}
