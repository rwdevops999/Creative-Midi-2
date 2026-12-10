package util.audio;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;
import java.io.IOException;

public class WavValidator {
    public static boolean isValidKeyboardWav(File wavFile) {
        try {
            AudioFileFormat fileFormat = AudioSystem.getAudioFileFormat(wavFile);
            AudioFormat format = fileFormat.getFormat();

            boolean isWaveFile = fileFormat.getType() == AudioFileFormat.Type.WAVE;
            boolean isPcmSigned = format.getEncoding() == AudioFormat.Encoding.PCM_SIGNED;
            boolean is44100Hz = Math.abs(format.getSampleRate() - 44100.0f) < 0.1f;
            boolean is16Bit = format.getSampleSizeInBits() == 16;
            boolean isStereo = format.getChannels() == 2;

            return isWaveFile && isPcmSigned && is44100Hz && is16Bit && isStereo;

        } catch (UnsupportedAudioFileException | IOException e) {
            // Geen geldig audiobestand of bestand is onleesbaar
            return false;
        }
    }
}