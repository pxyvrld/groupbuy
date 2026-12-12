package pl.groupbuy.image.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ImageTypeTest {

    @Test
    void recognizesAcceptedFormatsByContent() {
        assertThat(ImageType.detect(ImageFixtures.jpeg(ImageFixtures.quadrants(8, 8)))).isEqualTo(ImageType.JPEG);
        assertThat(ImageType.detect(ImageFixtures.png(ImageFixtures.quadrants(8, 8)))).isEqualTo(ImageType.PNG);
        assertThat(ImageType.detect(ImageFixtures.resource("orientation6-gps-alpha.webp"))).isEqualTo(ImageType.WEBP);
    }

    @Test
    void textNamedLikeAPhotoIsNotAnImage() {
        // What a file "photo.jpg" with text inside would contain; the name and declared type are never read.
        assertThat(ImageType.detect("To nie jest zdjęcie, tylko tekst.".getBytes(StandardCharsets.UTF_8))).isNull();
    }

    @Test
    void otherFormatsAreNotAccepted() {
        assertThat(ImageType.detect("GIF89a......".getBytes(StandardCharsets.US_ASCII))).isNull();
        assertThat(ImageType.detect("RIFF\0\0\0\0WAVEfmt ".getBytes(StandardCharsets.US_ASCII))).isNull();
        // HEIC: an ISO BMFF "ftyp" box.
        assertThat(ImageType.detect("\0\0\0\u0018ftypheic".getBytes(StandardCharsets.ISO_8859_1))).isNull();
    }

    @Test
    void truncatedHeaderIsNotAnImage() {
        assertThat(ImageType.detect(new byte[0])).isNull();
        assertThat(ImageType.detect(new byte[] {(byte) 0xFF, (byte) 0xD8})).isNull();
        assertThat(ImageType.detect("RIFF\0\0\0\0WEB".getBytes(StandardCharsets.US_ASCII))).isNull();
    }
}
