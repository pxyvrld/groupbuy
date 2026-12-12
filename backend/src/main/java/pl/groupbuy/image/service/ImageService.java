package pl.groupbuy.image.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.image.persistence.Image;
import pl.groupbuy.image.persistence.ImageRepository;

/**
 * Upload of campaign photos and their life cycle (D39, D40). An upload is checked from the cheapest
 * test to the most expensive one: size, format by the first bytes, the user's hourly limit, then
 * decoding, which runs for a bounded number of uploads at a time and outside any transaction.
 */
@Service
public class ImageService {

    /** A photo not attached to any campaign for this long is deleted by the cleanup. */
    public static final Duration ORPHAN_AGE = Duration.ofHours(24);

    private final ImageRepository images;
    private final ImageStorage storage;
    private final ImageProcessor processor;
    private final UploadRateLimiter rateLimiter;
    private final AuthService authService;
    private final Clock clock;
    private final long maxFileBytes;
    private final Semaphore processing;

    public ImageService(ImageRepository images, ImageStorage storage, ImageProcessor processor,
            UploadRateLimiter rateLimiter, AuthService authService, Clock clock, ImageProperties properties) {
        this.images = images;
        this.storage = storage;
        this.processor = processor;
        this.rateLimiter = rateLimiter;
        this.authService = authService;
        this.clock = clock;
        this.maxFileBytes = properties.maxFileSize().toBytes();
        this.processing = new Semaphore(properties.concurrentProcessing(), true);
    }

    /**
     * Stores an uploaded photo of {@code userId}: a new JPEG in two sizes without the metadata of
     * the file (D40). The row is inserted before the files are written, so stored files always have
     * a row; if writing fails, the row is removed again.
     *
     * @throws ImageTooLargeException          if the file exceeds the size limit
     * @throws ImageTypeNotSupportedException  if the content is not JPEG, PNG or WebP
     * @throws ImageUploadLimitException       if the user reached the hourly limit
     * @throws ImageUnreadableException        if the image cannot be decoded or has too many pixels
     */
    public Image upload(MultipartFile file, UUID userId) {
        if (file.getSize() > maxFileBytes) {
            throw new ImageTooLargeException();
        }
        return upload(read(file), userId);
    }

    /**
     * Stores a photo of {@code userId} given as bytes, with the same checks and processing as an
     * upload through the API; used by {@link #upload(MultipartFile, UUID)} and the demo data.
     *
     * @throws ImageTooLargeException          if the data exceed the size limit
     * @throws ImageTypeNotSupportedException  if the content is not JPEG, PNG or WebP
     * @throws ImageUploadLimitException       if the user reached the hourly limit
     * @throws ImageUnreadableException        if the image cannot be decoded or has too many pixels
     */
    public Image upload(byte[] data, UUID userId) {
        if (data.length > maxFileBytes) {
            throw new ImageTooLargeException();
        }
        ImageType type = ImageType.detect(data);
        if (type == null) {
            throw new ImageTypeNotSupportedException();
        }
        rateLimiter.acquire(userId);
        ImageProcessor.ProcessedImage processed = processLimited(data, type);

        Image image = images.save(new Image(authService.getUser(userId),
                clock.instant().truncatedTo(ChronoUnit.MICROS)));
        try {
            storage.write(image.getId(), processed);
        } catch (RuntimeException ex) {
            images.deleteById(image.getId());
            throw ex;
        }
        return image;
    }

    /**
     * Locks the photo a campaign is about to use and checks that {@code userId} uploaded it. The
     * lock lasts until the campaign is saved, so the cleanup cannot delete the photo meanwhile.
     * Whether another campaign uses it is checked by the campaign module.
     *
     * @throws ImageNotUsableException if the photo does not exist or belongs to someone else
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockOwnedBy(UUID imageId, UUID userId) {
        images.findByIdForUpdate(imageId)
                .filter(image -> image.isOwnedBy(userId))
                .orElseThrow(ImageNotUsableException::new);
    }

    /**
     * Deletes the rows of one batch of photos older than {@link #ORPHAN_AGE} and attached to no
     * campaign, in its own transaction. The caller deletes their files after the commit.
     *
     * @return ids of the deleted photos; empty when none is left
     */
    @Transactional
    public List<UUID> deleteOrphansBatch(Instant now, int limit) {
        List<Image> orphans = images.findOrphansForUpdate(now.minus(ORPHAN_AGE), limit);
        images.deleteAllInBatch(orphans);
        return orphans.stream().map(Image::getId).toList();
    }

    private ImageProcessor.ProcessedImage processLimited(byte[] data, ImageType type) {
        try {
            processing.acquire();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to process an image", ex);
        }
        try {
            return processor.process(data, type);
        } finally {
            processing.release();
        }
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
