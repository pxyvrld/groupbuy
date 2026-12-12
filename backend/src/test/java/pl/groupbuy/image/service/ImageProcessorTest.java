package pl.groupbuy.image.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.GpsDirectory;

import pl.groupbuy.common.web.ErrorCode;
import pl.groupbuy.image.service.ImageProcessor.Encoded;
import pl.groupbuy.image.service.ImageProcessor.ProcessedImage;

class ImageProcessorTest {

    private static final long MAX_PIXELS = 50_000_000L;

    private final ImageProcessor processor = new ImageProcessor(MAX_PIXELS);

    // --- metadata (D40) ---

    @Test
    void jpegWithGpsPositionLosesAllMetadata() throws Exception {
        byte[] upload = ImageFixtures.jpegWithExif(ImageFixtures.quadrants(300, 200), 1, true);
        Metadata before = ImageMetadataReader.readMetadata(new ByteArrayInputStream(upload));
        GpsDirectory gpsBefore = before.getFirstDirectoryOfType(GpsDirectory.class);
        assertThat(gpsBefore).as("the fixture carries a GPS position").isNotNull();
        assertThat(gpsBefore.getGeoLocation().getLatitude()).isBetween(50.06, 50.07);
        assertThat(before.getFirstDirectoryOfType(ExifIFD0Directory.class).getString(ExifIFD0Directory.TAG_MAKE))
                .isEqualTo(ImageFixtures.CAMERA_MAKE);

        ProcessedImage result = processor.process(upload, ImageType.JPEG);

        for (Encoded version : new Encoded[] {result.full(), result.thumbnail()}) {
            Metadata after = ImageMetadataReader.readMetadata(new ByteArrayInputStream(version.jpeg()));
            assertThat(after.getFirstDirectoryOfType(GpsDirectory.class)).isNull();
            assertThat(after.getFirstDirectoryOfType(ExifIFD0Directory.class)).isNull();
            assertThat(segmentMarkers(version.jpeg())).as("only the JFIF header, no APP1 (EXIF/XMP)")
                    .doesNotContain(0xE1).doesNotContain(0xED);
            assertThat(new String(version.jpeg(), StandardCharsets.ISO_8859_1))
                    .doesNotContain("Exif").doesNotContain(ImageFixtures.CAMERA_MAKE);
        }
    }

    // --- orientation (D40) ---

    /**
     * The stored quadrants (red, blue / green, black) as the EXIF orientation says they should be
     * displayed; 5–8 also swap width and height.
     */
    @ParameterizedTest(name = "orientation {0}")
    @CsvSource({
            "1, RED, BLUE, GREEN, BLACK",
            "2, BLUE, RED, BLACK, GREEN",
            "3, BLACK, GREEN, BLUE, RED",
            "4, GREEN, BLACK, RED, BLUE",
            "5, RED, GREEN, BLUE, BLACK",
            "6, GREEN, RED, BLACK, BLUE",
            "7, BLACK, BLUE, GREEN, RED",
            "8, BLUE, BLACK, RED, GREEN",
    })
    void appliesExifOrientationBeforeDroppingIt(int orientation, String topLeft, String topRight,
            String bottomLeft, String bottomRight) {
        byte[] upload = ImageFixtures.jpegWithExif(ImageFixtures.quadrants(200, 100), orientation, false);

        ProcessedImage result = processor.process(upload, ImageType.JPEG);

        boolean swapped = orientation >= 5;
        assertThat(result.full().width()).isEqualTo(swapped ? 100 : 200);
        assertThat(result.full().height()).isEqualTo(swapped ? 200 : 100);
        BufferedImage image = decode(result.full().jpeg());
        assertThat(image.getWidth()).isEqualTo(result.full().width());
        assertQuadrants(image, topLeft, topRight, bottomLeft, bottomRight);
        assertQuadrants(decode(result.thumbnail().jpeg()), topLeft, topRight, bottomLeft, bottomRight);
    }

    @Test
    void webpWithOrientationAndTransparency() throws Exception {
        // 64 × 32: left half opaque red, right half transparent; EXIF orientation 6 and a GPS position.
        byte[] upload = ImageFixtures.resource("orientation6-gps-alpha.webp");
        assertThat(ImageType.detect(upload)).isEqualTo(ImageType.WEBP);

        ProcessedImage result = processor.process(upload, ImageType.WEBP);

        assertThat(result.full().width()).isEqualTo(32);
        assertThat(result.full().height()).isEqualTo(64);
        BufferedImage image = decode(result.full().jpeg());
        assertColor(image, 16, 12, Color.RED);
        assertColor(image, 16, 52, Color.WHITE);
        Metadata after = ImageMetadataReader.readMetadata(new ByteArrayInputStream(result.full().jpeg()));
        assertThat(after.getFirstDirectoryOfType(GpsDirectory.class)).isNull();
    }

    @Test
    void transparentPngGetsWhiteBackground() {
        BufferedImage source = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 100; y++) {
            for (int x = 50; x < 100; x++) {
                source.setRGB(x, y, Color.RED.getRGB());
            }
        }

        ProcessedImage result = processor.process(ImageFixtures.png(source), ImageType.PNG);

        BufferedImage image = decode(result.full().jpeg());
        assertColor(image, 20, 50, Color.WHITE);
        assertColor(image, 80, 50, Color.RED);
    }

    // --- sizes ---

    @Test
    void scalesLargeImageToBothSizes() {
        byte[] upload = ImageFixtures.jpeg(ImageFixtures.quadrants(2400, 1600));

        ProcessedImage result = processor.process(upload, ImageType.JPEG);

        assertThat(result.full()).extracting(Encoded::width, Encoded::height).containsExactly(1200, 800);
        assertThat(result.thumbnail()).extracting(Encoded::width, Encoded::height).containsExactly(400, 267);
        BufferedImage full = decode(result.full().jpeg());
        assertThat(full.getWidth()).isEqualTo(1200);
        assertQuadrants(full, "RED", "BLUE", "GREEN", "BLACK");
    }

    @Test
    void doesNotEnlargeSmallImage() {
        ProcessedImage result = processor.process(ImageFixtures.png(ImageFixtures.quadrants(300, 200)), ImageType.PNG);

        assertThat(result.full()).extracting(Encoded::width, Encoded::height).containsExactly(300, 200);
        assertThat(result.thumbnail()).extracting(Encoded::width, Encoded::height).containsExactly(300, 200);
    }

    @Test
    void decodesHugeImageAtReducedResolution() {
        assertThat(ImageProcessor.subsampling(2400)).isEqualTo(1);
        assertThat(ImageProcessor.subsampling(4799)).isEqualTo(1);
        assertThat(ImageProcessor.subsampling(4800)).isEqualTo(2);
        assertThat(ImageProcessor.subsampling(8064)).isEqualTo(3);

        ProcessedImage result = processor.process(ImageFixtures.jpeg(ImageFixtures.quadrants(6000, 3000)), ImageType.JPEG);

        assertThat(result.full()).extracting(Encoded::width, Encoded::height).containsExactly(1200, 600);
        assertQuadrants(decode(result.full().jpeg()), "RED", "BLUE", "GREEN", "BLACK");
    }

    // --- rejected files ---

    @Test
    void rejectsResolutionAboveLimitWithoutDecoding() {
        byte[] bomb = ImageFixtures.pngHeaderOnly(100_000, 100_000);
        assertThat(ImageType.detect(bomb)).isEqualTo(ImageType.PNG);

        assertThatThrownBy(() -> processor.process(bomb, ImageType.PNG))
                .isInstanceOfSatisfying(ImageUnreadableException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.IMAGE_UNREADABLE));
    }

    @Test
    void rejectsDamagedFileWithValidMagicBytes() {
        byte[] jpeg = ImageFixtures.jpeg(ImageFixtures.quadrants(200, 100));
        byte[] truncated = java.util.Arrays.copyOf(jpeg, 40);

        assertThatThrownBy(() -> processor.process(truncated, ImageType.JPEG))
                .isInstanceOf(ImageUnreadableException.class);
        assertThatThrownBy(() -> processor.process("\u0089PNG\r\n\u001a\nnot really".getBytes(StandardCharsets.ISO_8859_1),
                ImageType.PNG))
                .isInstanceOf(ImageUnreadableException.class);
    }

    // --- helpers ---

    private static void assertQuadrants(BufferedImage image, String topLeft, String topRight, String bottomLeft,
            String bottomRight) {
        int w = image.getWidth();
        int h = image.getHeight();
        assertColor(image, w / 4, h / 4, color(topLeft));
        assertColor(image, 3 * w / 4, h / 4, color(topRight));
        assertColor(image, w / 4, 3 * h / 4, color(bottomLeft));
        assertColor(image, 3 * w / 4, 3 * h / 4, color(bottomRight));
    }

    /** JPEG is lossy: each channel within 40 of the expected value. */
    private static void assertColor(BufferedImage image, int x, int y, Color expected) {
        Color actual = new Color(image.getRGB(x, y));
        assertThat(new int[] {actual.getRed(), actual.getGreen(), actual.getBlue()})
                .as("colour at (%d, %d), expected %s", x, y, expected)
                .satisfies(rgb -> {
                    assertThat(rgb[0]).isCloseTo(expected.getRed(), org.assertj.core.data.Offset.offset(40));
                    assertThat(rgb[1]).isCloseTo(expected.getGreen(), org.assertj.core.data.Offset.offset(40));
                    assertThat(rgb[2]).isCloseTo(expected.getBlue(), org.assertj.core.data.Offset.offset(40));
                });
    }

    private static Color color(String name) {
        return switch (name) {
            case "RED" -> Color.RED;
            case "BLUE" -> Color.BLUE;
            case "GREEN" -> Color.GREEN;
            case "BLACK" -> Color.BLACK;
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static BufferedImage decode(byte[] jpeg) {
        try {
            return ImageIO.read(new ByteArrayInputStream(jpeg));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Markers of the JPEG segments before the image data (APPn, DQT, SOF, ...). */
    private static java.util.List<Integer> segmentMarkers(byte[] jpeg) {
        java.util.List<Integer> markers = new java.util.ArrayList<>();
        int i = 2;
        while (i + 4 <= jpeg.length && (jpeg[i] & 0xFF) == 0xFF) {
            int marker = jpeg[i + 1] & 0xFF;
            markers.add(marker);
            if (marker == 0xDA) {
                break;
            }
            int length = ((jpeg[i + 2] & 0xFF) << 8) | (jpeg[i + 3] & 0xFF);
            i += 2 + length;
        }
        return markers;
    }
}
