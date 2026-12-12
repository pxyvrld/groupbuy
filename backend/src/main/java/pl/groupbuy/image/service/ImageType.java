package pl.groupbuy.image.service;

import java.util.Arrays;

/**
 * Accepted upload formats, recognized by the first bytes of the file (magic bytes), never by the
 * file name or the declared content type (D39).
 */
public enum ImageType {

    JPEG,
    PNG,
    WEBP;

    /** Bytes needed by {@link #detect(byte[])}. */
    public static final int HEADER_LENGTH = 12;

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_FORM = {'W', 'E', 'B', 'P'};

    /**
     * Format of a file by its first bytes.
     *
     * @param header the beginning of the file; may be shorter than {@link #HEADER_LENGTH}
     * @return the format, or {@code null} for anything else (text, GIF, HEIC, a truncated file)
     */
    public static ImageType detect(byte[] header) {
        if (startsWith(header, 0, JPEG_MAGIC)) {
            return JPEG;
        }
        if (startsWith(header, 0, PNG_MAGIC)) {
            return PNG;
        }
        // RIFF container: "RIFF", 4 bytes of size, then the form type "WEBP".
        if (startsWith(header, 0, RIFF) && startsWith(header, 8, WEBP_FORM)) {
            return WEBP;
        }
        return null;
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        return data.length >= offset + prefix.length
                && Arrays.equals(data, offset, offset + prefix.length, prefix, 0, prefix.length);
    }
}
