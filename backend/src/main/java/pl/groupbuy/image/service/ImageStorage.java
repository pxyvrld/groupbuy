package pl.groupbuy.image.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Files of the stored photos in the configured directory (D39): {@code {id}.jpg} and
 * {@code {id}-thumb.jpg}. Names come only from the server-generated id, never from the upload.
 * A file is written next to its target and then moved, so a reader never sees half a file.
 */
@Component
public class ImageStorage {

    /** Stored version of a photo. */
    public enum Variant {
        FULL(".jpg"),
        THUMBNAIL("-thumb.jpg");

        private final String suffix;

        Variant(String suffix) {
            this.suffix = suffix;
        }
    }

    private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);

    private final Path dir;

    public ImageStorage(ImageProperties properties) {
        this.dir = properties.dir().toAbsolutePath().normalize();
        try {
            Files.createDirectories(dir);
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot create the image directory " + dir, ex);
        }
    }

    /** Path of a stored version; the file may not exist. */
    public Path path(UUID id, Variant variant) {
        return dir.resolve(id + variant.suffix);
    }

    public void write(UUID id, ImageProcessor.ProcessedImage image) {
        try {
            writeFile(path(id, Variant.FULL), image.full().jpeg());
            writeFile(path(id, Variant.THUMBNAIL), image.thumbnail().jpeg());
        } catch (IOException ex) {
            delete(id);
            throw new UncheckedIOException("Cannot store image " + id, ex);
        }
    }

    /** Deletes both versions; a missing file is not an error, a failure is only logged. */
    public void delete(UUID id) {
        for (Variant variant : Variant.values()) {
            try {
                Files.deleteIfExists(path(id, variant));
            } catch (IOException ex) {
                log.warn("Cannot delete image file {}", path(id, variant), ex);
            }
        }
    }

    private void writeFile(Path target, byte[] content) throws IOException {
        Path temp = Files.createTempFile(dir, ".upload-", ".tmp");
        try {
            Files.write(temp, content);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
