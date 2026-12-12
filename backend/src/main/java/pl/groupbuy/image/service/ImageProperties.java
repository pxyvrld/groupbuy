package pl.groupbuy.image.service;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Settings of uploaded photos (D39).
 *
 * @param dir                   directory of the stored files (a Docker volume in deployment)
 * @param maxFileSize           largest accepted upload; the multipart limit of the server is set to match
 * @param maxPixels             largest width × height of an upload, checked before decoding
 * @param uploadsPerHour        uploads one user may start within any hour
 * @param concurrentProcessing  uploads decoded at the same time; others wait (bounds memory use)
 */
@ConfigurationProperties("groupbuy.images")
public record ImageProperties(
        Path dir,
        DataSize maxFileSize,
        long maxPixels,
        int uploadsPerHour,
        int concurrentProcessing) {

    public ImageProperties {
        if (dir == null) {
            throw new IllegalArgumentException("groupbuy.images.dir is not set");
        }
        if (maxFileSize == null) {
            maxFileSize = DataSize.ofMegabytes(5);
        }
        if (maxPixels <= 0) {
            maxPixels = 50_000_000L;
        }
        if (uploadsPerHour <= 0) {
            uploadsPerHour = 30;
        }
        if (concurrentProcessing <= 0) {
            concurrentProcessing = 2;
        }
    }
}
