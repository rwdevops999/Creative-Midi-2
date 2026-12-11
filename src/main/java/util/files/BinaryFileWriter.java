package util.files;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;

public class BinaryFileWriter implements AutoCloseable {
    private final BufferedOutputStream bos;

    // The constructor opens the stream once
    public BinaryFileWriter(String filePath) throws IOException {
        FileOutputStream fos = new FileOutputStream(filePath);
        this.bos = new BufferedOutputStream(fos);
    }

    public void writeBytes(byte[] bytes) throws IOException {
        bos.write(bytes);
    }

    public void write32BitInt(int value) throws IOException {
        bos.write(new byte[]{
                (byte)(value >>> 24),
                (byte)(value >>> 16),
                (byte)(value >>> 8),
                (byte)value
        });
    }

    // AutoCloseable takes care that the try-with-resources flushes the buffer and close it
    @Override
    public void close() throws IOException {
            bos.flush(); // Push the final bytes to the disk
            bos.close(); // close the stream
    }
}