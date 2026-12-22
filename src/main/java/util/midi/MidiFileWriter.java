package util.midi;

import javax.sound.midi.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

public class MidiFileWriter {
    public void writeMidi(Sequence sequence, File outputFile) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(outputFile)) {

            // 1. Write the header chunk (MThd)
            fos.write("MThd".getBytes());
            write32BitInt(fos, 6); // is always 6 bytes

            // Keep type 1, set nr of tracks, and the ppq (resolution)
            int fileType = (sequence.getTracks().length == 1) ? 0 : 1;
            write16BitInt(fos, fileType);
            write16BitInt(fos, sequence.getTracks().length);
            write16BitInt(fos, sequence.getResolution());

            // 2. write the track chunks (MTrk)
            for (Track track : sequence.getTracks()) {
                java.io.ByteArrayOutputStream trackBuffer = new java.io.ByteArrayOutputStream();
                long previousTick = 0;

                long lastTick = 0;

                for (int i = 0; i < track.size(); i++) {
                    MidiEvent event = track.get(i);
                    MidiMessage msg = event.getMessage();

                    // Skip End-of-Track (0x2F) during main loop; write it once at the very end
                    if (msg instanceof MetaMessage meta && meta.getType() == 0x2F) {
                        if (event.getTick() > lastTick) {
                            lastTick = event.getTick();
                        }
                        continue;
                    }

                    long deltaTime = Math.max(0, event.getTick() - previousTick);
                    writeVariableLengthInt(trackBuffer, deltaTime);

                    byte[] messageBytes = msg.getMessage();
                    int length = msg.getLength();

                    if (msg instanceof SysexMessage && length > 1 && (messageBytes[0] & 0xFF) == 0xF0) {
                        // SMF requires: 0xF0 + variable-length byte count + remaining bytes (including 0xF7)
                        trackBuffer.write(0xF0);
                        writeVariableLengthInt(trackBuffer, length - 1);
                        trackBuffer.write(messageBytes, 1, length - 1);
                    } else {
                        if (length > 0 && (messageBytes[0] & 0xFF) != (msg.getStatus() & 0xFF)) {
                            trackBuffer.write(msg.getStatus());
                        }
                        if (length > 0) {
                            trackBuffer.write(messageBytes, 0, length);
                        }
                    }

                    previousTick = event.getTick();
                    if (previousTick > lastTick) {
                        lastTick = previousTick;
                    }
                }

                // Always write End-of-Track (FF 2F 00) as the final event of MTrk
                long eotDelta = Math.max(0, lastTick - previousTick);
                writeVariableLengthInt(trackBuffer, eotDelta);
                trackBuffer.write(0xFF);
                trackBuffer.write(0x2F);
                trackBuffer.write(0x00);

                // write the track header (MTrk) and the exact length to the file
                fos.write("MTrk".getBytes());
                write32BitInt(fos, trackBuffer.size());

                // write the track content to the file
                fos.write(trackBuffer.toByteArray());
            }
        }
    }

    private void write32BitInt(FileOutputStream fos, int value) throws IOException {
        byte[] bytes = ByteBuffer.allocate(4).putInt(value).array();
        fos.write(bytes);
    }

    private void write16BitInt(FileOutputStream fos, int value) throws IOException {
        byte[] bytes = ByteBuffer.allocate(2).putShort((short) value).array();
        fos.write(bytes);
    }

    private void writeVariableLengthInt(java.io.ByteArrayOutputStream stream, long value) {
        long buffer = value & 0x7F;
        while ((value >>= 7) > 0) {
            buffer <<= 8;
            buffer |= ((value & 0x7F) | 0x80);
        }
        while (true) {
            stream.write((int) (buffer & 0xFF));
            if ((buffer & 0x80) != 0) {
                buffer >>= 8;
            } else {
                break;
            }
        }
    }
}