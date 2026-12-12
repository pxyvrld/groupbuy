package pl.groupbuy.image.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.image.service.ImageStorage.Variant;

/**
 * Cleanup of photos never attached to a campaign (D39) with a fixed clock (D11). The scheduler bean
 * is off in the test profile, so each test builds one. No test transaction: rows are committed
 * first, each batch commits on its own, and a row lock held by another transaction is real. Photos
 * are dated 2001, so photos of other test classes (uploaded now) are never old enough.
 */
class ImageCleanupIT extends IntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(ImageCleanupIT.class);

    private static final Instant NOW = Instant.parse("2001-06-01T12:00:00Z");

    @Autowired
    private ImageService imageService;

    @Autowired
    private ImageStorage storage;

    @Autowired
    private UploadRateLimiter rateLimiter;

    @Autowired
    private ImageProcessor processor;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID ownerId;
    private final List<UUID> images = new ArrayList<>();

    @BeforeEach
    void createOwner() {
        ownerId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, display_name) VALUES (?, ?, 'x', 'Pasieka')",
                ownerId, "img-" + ownerId + "@example.com");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM campaigns WHERE organizer_id = ?", ownerId);
        jdbc.update("DELETE FROM images WHERE owner_id = ?", ownerId);
        jdbc.update("DELETE FROM users WHERE id = ?", ownerId);
        images.forEach(storage::delete);
    }

    @Test
    void deletesOnlyOldPhotosWithoutCampaign() {
        UUID oldOrphan = insertImage(NOW.minus(Duration.ofHours(25)));
        UUID justOldEnough = insertImage(NOW.minus(ImageService.ORPHAN_AGE).minusSeconds(1));
        UUID young = insertImage(NOW.minus(Duration.ofHours(23)));
        UUID oldAttached = insertImage(NOW.minus(Duration.ofDays(30)));
        attachToCampaign(oldAttached);

        int deleted = scheduler(NOW).deleteOrphans();

        assertThat(deleted).isEqualTo(2);
        assertGone(oldOrphan);
        assertGone(justOldEnough);
        assertKept(young);
        assertKept(oldAttached);
    }

    @Test
    void deletesManyPhotosInBatches() {
        for (int i = 0; i < ImageCleanupScheduler.BATCH_SIZE + 5; i++) {
            insertImage(NOW.minus(Duration.ofDays(2)));
        }

        assertThat(scheduler(NOW).deleteOrphans()).isEqualTo(ImageCleanupScheduler.BATCH_SIZE + 5);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM images WHERE owner_id = ?", Integer.class, ownerId))
                .isZero();
    }

    /**
     * A campaign being saved holds the photo's row lock (D39): the cleanup skips the photo instead
     * of deleting it under the campaign or waiting for it.
     */
    @Test
    void skipsPhotoLockedByCampaignBeingSaved() throws Exception {
        UUID locked = insertImage(NOW.minus(Duration.ofDays(2)));
        UUID free = insertImage(NOW.minus(Duration.ofDays(2)));
        CountDownLatch lockTaken = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        CompletableFuture<Void> campaignSave = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(s -> {
            jdbc.queryForObject("SELECT id FROM images WHERE id = ? FOR UPDATE", UUID.class, locked);
            lockTaken.countDown();
            await(release);
        }));
        try {
            assertThat(lockTaken.await(10, TimeUnit.SECONDS)).isTrue();
            long start = System.nanoTime();

            int deleted = scheduler(NOW).deleteOrphans();

            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            log.info("Cleanup with one photo locked by another transaction took {} ms", millis);
            assertThat(deleted).isEqualTo(1);
            assertKept(locked);
            assertGone(free);
        } finally {
            release.countDown();
            campaignSave.get(10, TimeUnit.SECONDS);
        }
    }

    // --- helpers ---

    private ImageCleanupScheduler scheduler(Instant now) {
        return new ImageCleanupScheduler(imageService, storage, rateLimiter, Clock.fixed(now, ZoneOffset.UTC));
    }

    /** A photo row with both files, as an upload leaves it. */
    private UUID insertImage(Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO images (id, owner_id, created_at) VALUES (?, ?, ?)", id, ownerId,
                Timestamp.from(createdAt));
        storage.write(id, processor.process(ImageFixtures.png(ImageFixtures.quadrants(40, 20)), ImageType.PNG));
        images.add(id);
        return id;
    }

    private void attachToCampaign(UUID imageId) {
        jdbc.update("""
                INSERT INTO campaigns (id, organizer_id, title, category, image_id, base_price, min_participants,
                    max_participants, deadline, pickup_address, pickup_location, pickup_time)
                VALUES (?, ?, 'Miód', 'FOOD', ?, 42.00, 3, 20, ?, 'ul. Królewska 57, Kraków',
                    CAST(ST_SetSRID(ST_MakePoint(19.9366, 50.0614), 4326) AS geography), ?)""",
                UUID.randomUUID(), ownerId, imageId, Timestamp.from(NOW.plus(Duration.ofDays(7))),
                Timestamp.from(NOW.plus(Duration.ofDays(9))));
    }

    private void assertGone(UUID id) {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM images WHERE id = ?", Integer.class, id)).isZero();
        assertThat(Files.exists(storage.path(id, Variant.FULL))).isFalse();
        assertThat(Files.exists(storage.path(id, Variant.THUMBNAIL))).isFalse();
    }

    private void assertKept(UUID id) {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM images WHERE id = ?", Integer.class, id)).isOne();
        assertThat(Files.exists(storage.path(id, Variant.FULL))).isTrue();
        assertThat(Files.exists(storage.path(id, Variant.THUMBNAIL))).isTrue();
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
