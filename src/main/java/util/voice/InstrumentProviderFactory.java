package util.voice;

import entity.voice.KeyboardVoice;

public class InstrumentProviderFactory {
    public static InstrumentProvider getProvider(KeyboardVoice voice) {
        if (VoiceType.INS.equals(voice.getVoiceType())) {
            return new InsProvider(voice.getName() + ".ins");
        } else if (VoiceType.MS2S.equals(voice.getVoiceType())) {
            return new MS2SProvider(voice.getName() + ".txt");
        }

        return null;
    }
}
