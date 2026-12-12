package pl.groupbuy.image.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.spi.IIORegistry;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.twelvemonkeys.imageio.plugins.jpeg.JPEGImageReaderSpi;
import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;

/**
 * Turns an uploaded file into the stored versions (D39, D40): decodes it, applies the EXIF
 * orientation, scales it down and encodes it again as JPEG. The output is drawn from pixels only,
 * so no metadata of the upload (EXIF with GPS and camera data, XMP, IPTC, comments, ICC profile)
 * survives; the original file is never stored.
 *
 * <p>Readers are created for the detected format, not looked up by {@code ImageIO.read}: other
 * formats are never decoded, and a packaged application whose plugin scan missed the TwelveMonkeys
 * readers still uses them. Plain Java without Spring, so it is tested without a context.
 */
public class ImageProcessor {

    /** Longer side of the full version in pixels. */
    public static final int FULL_SIZE = 1200;

    /** Longer side of the thumbnail in pixels. */
    public static final int THUMBNAIL_SIZE = 400;

    static final float FULL_QUALITY = 0.85f;
    static final float THUMBNAIL_QUALITY = 0.80f;

    /** EXIF orientation values (TIFF tag 274): 1 is upright, 2–8 flips and quarter turns. */
    static final int ORIENTATION_NORMAL = 1;

    private final long maxPixels;

    /**
     * @param maxPixels the largest width × height accepted; checked from the file header before
     *                  the pixels are decoded (protection against decompression bombs)
     */
    public ImageProcessor(long maxPixels) {
        this.maxPixels = maxPixels;
    }

    /** Both stored versions as JPEG. */
    public record ProcessedImage(Encoded full, Encoded thumbnail) {
    }

    /** One stored version. */
    public record Encoded(byte[] jpeg, int width, int height) {
    }

    /**
     * @param data the uploaded file
     * @param type the format detected from the first bytes ({@link ImageType#detect})
     * @throws ImageUnreadableException if the file cannot be decoded or has too many pixels
     */
    public ProcessedImage process(byte[] data, ImageType type) {
        int orientation = readOrientation(data);
        BufferedImage decoded = decode(data, type);
        BufferedImage full = orient(fit(toRgb(decoded), FULL_SIZE), orientation);
        BufferedImage thumbnail = fit(full, THUMBNAIL_SIZE);
        return new ProcessedImage(encode(full, FULL_QUALITY), encode(thumbnail, THUMBNAIL_QUALITY));
    }

    // --- decoding ---

    private BufferedImage decode(byte[] data, ImageType type) {
        ImageReader reader = createReader(type);
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            // Metadata is ignored here: the orientation is read separately, nothing else is kept.
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width <= 0 || height <= 0) {
                throw ImageUnreadableException.damaged();
            }
            if ((long) width * height > maxPixels) {
                throw ImageUnreadableException.tooManyPixels();
            }
            ImageReadParam param = reader.getDefaultReadParam();
            int step = subsampling(Math.max(width, height));
            if (step > 1) {
                param.setSourceSubsampling(step, step, 0, 0);
            }
            return reader.read(0, param);
        } catch (ImageUnreadableException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            // Decoders report damaged data with various exceptions (IIOException, index errors, ...).
            throw ImageUnreadableException.damaged();
        } finally {
            reader.dispose();
        }
    }

    /**
     * Every n-th pixel for a large image, so that memory and time depend little on the camera; the
     * decoded image keeps at least twice the full size, so the later smooth scaling hides aliasing.
     */
    static int subsampling(int longerSide) {
        return Math.max(1, longerSide / (2 * FULL_SIZE));
    }

    private static ImageReader createReader(ImageType type) {
        try {
            return switch (type) {
                case JPEG -> registered(JPEGImageReaderSpi.class).createReaderInstance(null);
                case WEBP -> registered(WebPImageReaderSpi.class).createReaderInstance(null);
                // The JDK's own PNG reader, always present.
                case PNG -> firstReader(ImageIO.getImageReadersByFormatName("png"));
            };
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * A TwelveMonkeys reader provider as registered in the ImageIO registry; registered here when
     * the plugin scan did not find it (a packaged application). Registration matters: the JPEG
     * provider finds the JDK reader it delegates to only then.
     */
    private static <T extends ImageReaderSpi> T registered(Class<T> providerClass) {
        IIORegistry registry = IIORegistry.getDefaultInstance();
        T provider = registry.getServiceProviderByClass(providerClass);
        if (provider == null) {
            try {
                registry.registerServiceProvider(providerClass.getDeclaredConstructor().newInstance());
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Cannot register " + providerClass.getName(), ex);
            }
            provider = registry.getServiceProviderByClass(providerClass);
        }
        return provider;
    }

    private static ImageReader firstReader(Iterator<ImageReader> readers) {
        if (!readers.hasNext()) {
            throw new IllegalStateException("No PNG reader in this Java runtime");
        }
        return readers.next();
    }

    /**
     * EXIF orientation of a JPEG, PNG ({@code eXIf}) or WebP file; upright when the file has none
     * or its metadata cannot be read (the pixels may still be fine).
     */
    static int readOrientation(byte[] data) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(data));
            ExifIFD0Directory exif = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (exif == null || !exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                return ORIENTATION_NORMAL;
            }
            int orientation = exif.getInt(ExifIFD0Directory.TAG_ORIENTATION);
            return orientation >= 1 && orientation <= 8 ? orientation : ORIENTATION_NORMAL;
        } catch (ImageProcessingException | MetadataException | IOException | RuntimeException ex) {
            return ORIENTATION_NORMAL;
        }
    }

    // --- pixels ---

    /** Opaque RGB; transparent areas become white, as on the page background. */
    static BufferedImage toRgb(BufferedImage source) {
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    /**
     * Scaled down so that the longer side is at most {@code maxSide}; a smaller image is returned as
     * it is (never enlarged). Halving steps with bilinear filtering avoid the aliasing of one large
     * step.
     */
    static BufferedImage fit(BufferedImage source, int maxSide) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longer = Math.max(width, height);
        if (longer <= maxSide) {
            return source;
        }
        double scale = (double) maxSide / longer;
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        BufferedImage current = source;
        int w = width;
        int h = height;
        do {
            w = Math.max(targetWidth, w / 2);
            h = Math.max(targetHeight, h / 2);
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = next.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.drawImage(current, 0, 0, w, h, null);
            } finally {
                g.dispose();
            }
            current = next;
        } while (w != targetWidth || h != targetHeight);
        return current;
    }

    /**
     * The image as it should be displayed for an EXIF orientation (1–8): orientations 5–8 swap width
     * and height. Each output pixel is taken from its source pixel, so the result is exact.
     */
    static BufferedImage orient(BufferedImage source, int orientation) {
        if (orientation == ORIENTATION_NORMAL) {
            return source;
        }
        int w = source.getWidth();
        int h = source.getHeight();
        boolean swap = orientation >= 5;
        int outWidth = swap ? h : w;
        int outHeight = swap ? w : h;
        int[] in = source.getRGB(0, 0, w, h, null, 0, w);
        int[] out = new int[outWidth * outHeight];
        for (int y = 0; y < outHeight; y++) {
            for (int x = 0; x < outWidth; x++) {
                int sx;
                int sy;
                switch (orientation) {
                    case 2 -> { sx = w - 1 - x; sy = y; }          // mirrored horizontally
                    case 3 -> { sx = w - 1 - x; sy = h - 1 - y; }  // rotated 180°
                    case 4 -> { sx = x; sy = h - 1 - y; }          // mirrored vertically
                    case 5 -> { sx = y; sy = x; }                  // transposed
                    case 6 -> { sx = y; sy = h - 1 - x; }          // needs 90° clockwise
                    case 7 -> { sx = w - 1 - y; sy = h - 1 - x; }  // transversed
                    case 8 -> { sx = w - 1 - y; sy = x; }          // needs 90° counter-clockwise
                    default -> throw new IllegalArgumentException("EXIF orientation " + orientation);
                }
                out[y * outWidth + x] = in[sy * w + sx];
            }
        }
        BufferedImage result = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_RGB);
        result.setRGB(0, 0, outWidth, outHeight, out, 0, outWidth);
        return result;
    }

    // --- encoding ---

    /** Baseline JPEG without any metadata segment except the JFIF header. */
    static Encoded encode(BufferedImage image, float quality) {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IllegalStateException("No JPEG writer in this Java runtime");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        } finally {
            writer.dispose();
        }
        return new Encoded(bytes.toByteArray(), image.getWidth(), image.getHeight());
    }
}
