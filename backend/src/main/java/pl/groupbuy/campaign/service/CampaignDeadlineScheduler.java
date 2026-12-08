package pl.groupbuy.campaign.service;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Closes campaigns after their deadline (UC16, D10, diagram 06d). Every minute it calls
 * {@link CampaignService#closeExpiredBatch} until a batch is empty; each batch is a separate
 * transaction through the service's proxy, so locks are held briefly. Disabled with
 * {@code groupbuy.scheduler.enabled=false} (the test profile).
 */
@Component
@ConditionalOnProperty(name = SchedulingConfig.ENABLED_PROPERTY, havingValue = "true", matchIfMissing = true)
public class CampaignDeadlineScheduler {

    static final int BATCH_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(CampaignDeadlineScheduler.class);

    private final CampaignService campaignService;
    private final Clock clock;

    public CampaignDeadlineScheduler(CampaignService campaignService, Clock clock) {
        this.campaignService = campaignService;
        this.clock = clock;
    }

    /**
     * One run of the scheduler. The same {@code now} is used for every batch of the run.
     *
     * @return the number of campaigns closed (ignored by the scheduler, used by tests)
     */
    @Scheduled(fixedDelay = 60, timeUnit = TimeUnit.SECONDS)
    public int closeExpired() {
        Instant now = clock.instant();
        int total = 0;
        int closed;
        do {
            closed = campaignService.closeExpiredBatch(now, BATCH_SIZE);
            total += closed;
        } while (closed > 0);
        if (total > 0) {
            log.info("Closed {} campaigns after their deadline", total);
        }
        return total;
    }
}
