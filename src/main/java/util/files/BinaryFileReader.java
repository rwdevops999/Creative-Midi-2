package util.files;

import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;

public class BinaryFileReader implements AutoCloseable {
    private final BufferedInputStream bis;

    // The constructor opens the stream once for the complete file
    public BinaryFileReader(String filePath) throws IOException {
        FileInputStream fis = new FileInputStream(filePath);
        this.bis = new BufferedInputStream(fis);
    }

    /**
     * Read exactly 'num' bytes. Guarantees that the buffer is full.
     */
    public byte[] readBytes(int num) throws IOException {
        byte[] data = bis.readNBytes(num);

        if (data.length < num) {
            throw new IOException("Unexpected end of file. Expected "
                    + num + " bytes, but got only " + data.length);
        }
        return data;
    }

    /**
     * Re-construct a 32-bit integer from 4 sequential bytes (Big-Endian).
     */
    public int read32BitInt() throws IOException {
        byte[] bytes = readBytes(4);
        return ((bytes[0] & 0xFF) << 24) |
                ((bytes[1] & 0xFF) << 16) |
                ((bytes[2] & 0xFF) << 8)  |
                ((bytes[3] & 0xFF));
    }

    /**
     * Close the stream at the end of the try-with-resources.
     */
    @Override
    public void close() throws IOException {
        bis.close();
    }
}
