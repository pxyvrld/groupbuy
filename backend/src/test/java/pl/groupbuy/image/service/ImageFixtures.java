package pl.groupbuy.image.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

/**
 * Test images built in code: JPEG files with an EXIF segment (orientation, GPS position, camera
 * make) assembled by hand, PNG files and a PNG header claiming a huge resolution. No extra library
 * is needed to write the metadata, and the bytes are exactly known.
 */
public final class ImageFixtures {

    /** Quadrant colours of {@link #quadrants}: top left, top right, bottom left, bottom right. */
    public static final Color TOP_LEFT = Color.RED;
    public static final Color TOP_RIGHT = Color.BLUE;
    public static final Color BOTTOM_LEFT = Color.GREEN;
    public static final Color BOTTOM_RIGHT = Color.BLACK;

    /** Camera make written into the EXIF of {@link #jpegWithExif}. */
    public static final String CAMERA_MAKE = "TestCam";

    /** Kraków, Rynek Główny: 50°3'41" N, 19°56'12" E. */
    static final int[][] LATITUDE = {{50, 1}, {3, 1}, {41, 1}};
    static final int[][] LONGITUDE = {{19, 1}, {56, 1}, {12, 1}};

    private ImageFixtures() {
    }

    /** RGB image split into four coloured quadrants, so every flip and turn is visible. */
    public static BufferedImage quadrants(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        int halfW = width / 2;
        int halfH = height / 2;
        fill(g, TOP_LEFT, 0, 0, halfW, halfH);
        fill(g, TOP_RIGHT, halfW, 0, width - halfW, halfH);
        fill(g, BOTTOM_LEFT, 0, halfH, halfW, height - halfH);
        fill(g, BOTTOM_RIGHT, halfW, halfH, width - halfW, height - halfH);
        g.dispose();
        return image;
    }

    public static byte[] jpeg(BufferedImage image) {
        return write(image, "jpeg");
    }

    public static byte[] png(BufferedImage image) {
        return write(image, "png");
    }

    /**
     * JPEG with an EXIF APP1 segment right after the start of image.
     *
     * @param orientation EXIF orientation 1–8
     * @param withGps     whether to add a GPS position and the camera make
     */
    public static byte[] jpegWithExif(BufferedImage image, int orientation, boolean withGps) {
        byte[] jpeg = jpeg(image);
        byte[] tiff = tiff(orientation, withGps);
        byte[] exif = ByteBuffer.allocate(6 + tiff.length).put("Exif\0\0".getBytes(StandardCharsets.US_ASCII))
                .put(tiff).array();
        ByteBuffer out = ByteBuffer.allocate(jpeg.length + 4 + exif.length);
        out.put(jpeg, 0, 2); // SOI
        out.put((byte) 0xFF).put((byte) 0xE1).putShort((short) (2 + exif.length)).put(exif);
        out.put(jpeg, 2, jpeg.length - 2);
        return out.array();
    }

    /**
     * Valid PNG signature and header for a {@code width} × {@code height} RGB image, without pixel
     * data: a decoder that trusted the header would try to allocate the whole image.
     */
    public static byte[] pngHeaderOnly(int width, int height) {
        ByteBuffer ihdr = ByteBuffer.allocate(13).putInt(width).putInt(height)
                .put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        chunk(out, "IHDR", ihdr.array());
        chunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    /** A file from {@code src/test/resources/images}. */
    public static byte[] resource(String name) {
        try (InputStream in = ImageFixtures.class.getResourceAsStream("/images/" + name)) {
            if (in == null) {
                throw new IllegalArgumentException("No test image " + name);
            }
            return in.readAllBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // --- EXIF (TIFF structure, big-endian) ---

    private record Entry(int tag, int type, int count, byte[] value) {
    }

    private static final int ASCII = 2;
    private static final int SHORT = 3;
    private static final int LONG = 4;
    private static final int RATIONAL = 5;

    private static byte[] tiff(int orientation, boolean withGps) {
        List<Entry> ifd0 = new ArrayList<>();
        ifd0.add(new Entry(0x0112, SHORT, 1, ByteBuffer.allocate(2).putShort((short) orientation).array()));
        List<Entry> gps = new ArrayList<>();
        if (withGps) {
            ifd0.add(new Entry(0x010F, ASCII, CAMERA_MAKE.length() + 1, ascii(CAMERA_MAKE)));
            gps.add(new Entry(1, ASCII, 2, ascii("N")));
            gps.add(new Entry(2, RATIONAL, 3, rationals(LATITUDE)));
            gps.add(new Entry(3, ASCII, 2, ascii("E")));
            gps.add(new Entry(4, RATIONAL, 3, rationals(LONGITUDE)));
            // The GPS IFD pointer; its value is filled in once the offset is known.
            ifd0.add(new Entry(0x8825, LONG, 1, new byte[4]));
        }
        ifd0.sort(Comparator.comparingInt(Entry::tag));

        int ifd0Offset = 8;
        int gpsOffset = ifd0Offset + ifdSize(ifd0);
        if (withGps) {
            Entry pointer = ifd0.stream().filter(e -> e.tag() == 0x8825).findFirst().orElseThrow();
            ByteBuffer.wrap(pointer.value()).putInt(gpsOffset);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {'M', 'M', 0, 42});
        out.writeBytes(ByteBuffer.allocate(4).putInt(ifd0Offset).array());
        writeIfd(out, ifd0, ifd0Offset);
        if (withGps) {
            writeIfd(out, gps, gpsOffset);
        }
        return out.toByteArray();
    }

    /** Entries, next-IFD pointer and the values longer than 4 bytes. */
    private static int ifdSize(List<Entry> entries) {
        int size = 2 + entries.size() * 12 + 4;
        for (Entry entry : entries) {
            if (entry.value().length > 4) {
                size += entry.value().length;
            }
        }
        return size;
    }

    private static void writeIfd(ByteArrayOutputStream out, List<Entry> entries, int offset) {
        int dataOffset = offset + 2 + entries.size() * 12 + 4;
        ByteBuffer table = ByteBuffer.allocate(2 + entries.size() * 12 + 4);
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        table.putShort((short) entries.size());
        for (Entry entry : entries) {
            table.putShort((short) entry.tag()).putShort((short) entry.type()).putInt(entry.count());
            if (entry.value().length <= 4) {
                table.put(ByteBuffer.allocate(4).put(entry.value()).array());
            } else {
                table.putInt(dataOffset + data.size());
                data.writeBytes(entry.value());
            }
        }
        table.putInt(0);
        out.writeBytes(table.array());
        out.writeBytes(data.toByteArray());
    }

    private static byte[] ascii(String text) {
        return (text + "\0").getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] rationals(int[][] values) {
        ByteBuffer buffer = ByteBuffer.allocate(values.length * 8);
        for (int[] value : values) {
            buffer.putInt(value[0]).putInt(value[1]);
        }
        return buffer.array();
    }

    // --- helpers ---

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        out.writeBytes(typeBytes);
        out.writeBytes(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static void fill(Graphics2D g, Color color, int x, int y, int w, int h) {
        g.setColor(color);
        g.fillRect(x, y, w, h);
    }

    private static byte[] write(BufferedImage image, String format) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(image, format, out)) {
                throw new IllegalStateException("No writer for " + format);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out.toByteArray();
    }
}
