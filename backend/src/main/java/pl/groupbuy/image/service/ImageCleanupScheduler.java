package pl.groupbuy.image.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import pl.groupbuy.campaign.service.SchedulingConfig;

/**
 * Deletes photos uploaded more than 24 h ago and never attached to a campaign (D39), every hour,
 * in batches like the deadline scheduler (D10): each batch is a transaction of
 * {@link ImageService#deleteOrphansBatch}; the files go after its commit. Also forgets users
 * without recent uploads in the upload limiter. Disabled with {@code groupbuy.scheduler.enabled=false}.
 */
@Component
@ConditionalOnProperty(name = SchedulingConfig.ENABLED_PROPERTY, havingValue = "true", matchIfMissing = true)
public class ImageCleanupScheduler {

    static final int BATCH_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(ImageCleanupScheduler.class);

    private final ImageService imageService;
    private final ImageStorage storage;
    private final UploadRateLimiter rateLimiter;
    private final Clock clock;

    public ImageCleanupScheduler(ImageService imageService, ImageStorage storage, UploadRateLimiter rateLimiter,
            Clock clock) {
        this.imageService = imageService;
        this.storage = storage;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    /** @return the number of photos deleted (ignored by the scheduler, used by tests) */
    @Scheduled(fixedDelay = 60, initialDelay = 5, timeUnit = TimeUnit.MINUTES)
    public int deleteOrphans() {
        Instant now = clock.instant();
        int total = 0;
        List<UUID> deleted;
        do {
            deleted = imageService.deleteOrphansBatch(now, BATCH_SIZE);
            deleted.forEach(storage::delete);
            total += deleted.size();
        } while (!deleted.isEmpty());
        rateLimiter.purgeExpired();
        if (total > 0) {
            log.info("Deleted {} photos not attached to any campaign", total);
        }
        return total;
    }
}
