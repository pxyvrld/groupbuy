package pl.groupbuy.campaign.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.campaign.persistence.CampaignRepository;

/**
 * Closing campaigns after the deadline (UC16, D10, diagram 06d) with a fixed clock (D11). The
 * scheduler bean is off in the test profile, so each test builds one with its own clock. No test
 * transaction: the data are committed first, each batch commits on its own, and JDBC reads only
 * committed rows. Deadlines lie in 2001, before any campaign of other test classes.
 */
class CampaignDeadlineSchedulerIT extends IntegrationTest {

    private static final Instant NOW = Instant.parse("2001-06-01T12:00:00Z");

    @Autowired
    private CampaignService campaignService;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID organizerId;

    @BeforeEach
    void createOrganizer() {
        organizerId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, display_name) VALUES (?, ?, 'x', 'Pasieka')",
                organizerId, "org-" + organizerId + "@example.com");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM campaigns WHERE organizer_id = ?", organizerId);
        jdbc.update("DELETE FROM users WHERE id = ?", organizerId);
    }

    @Test
    void closesWhenMinimumReachedAndCancelsOtherwise() {
        UUID reached = insert(NOW.minusSeconds(60), "THRESHOLD_REACHED", 3, 5);
        UUID exactlyMinimum = insert(NOW.minusSeconds(60), "THRESHOLD_REACHED", 3, 3);
        UUID notReached = insert(NOW.minusSeconds(60), "OPEN", 3, 2);
        UUID empty = insert(NOW, "OPEN", 3, 0);
        UUID notYetExpired = insert(NOW.plusSeconds(1), "OPEN", 3, 1);
        UUID closedBefore = insert(NOW.minusSeconds(3600), "CLOSED", 3, 4);
        UUID completed = insert(NOW.minusSeconds(3600), "COMPLETED", 3, 4);
        UUID cancelled = insert(NOW.minusSeconds(3600), "CANCELLED", 3, 0);

        int closed = scheduler(NOW).closeExpired();

        assertThat(closed).isEqualTo(4);
        assertThat(status(reached)).isEqualTo("CLOSED");
        assertThat(status(exactlyMinimum)).isEqualTo("CLOSED");
        assertThat(status(notReached)).isEqualTo("CANCELLED");
        assertThat(status(empty)).isEqualTo("CANCELLED");
        assertThat(status(notYetExpired)).isEqualTo("OPEN");
        assertThat(status(closedBefore)).isEqualTo("CLOSED");
        assertThat(status(completed)).isEqualTo("COMPLETED");
        assertThat(status(cancelled)).isEqualTo("CANCELLED");
        assertThat(participantCount(reached)).isEqualTo(5);
        assertThat(participantCount(notReached)).isEqualTo(2);

        assertThat(scheduler(NOW).closeExpired()).isZero();
        assertThat(scheduler(NOW.plusSeconds(1)).closeExpired()).isEqualTo(1);
        assertThat(status(notYetExpired)).isEqualTo("CANCELLED");
    }

    @Test
    void closesInBatchesOfHundredEachCommittedSeparately() {
        insertExpired(250);

        assertThat(campaignService.closeExpiredBatch(NOW, CampaignDeadlineScheduler.BATCH_SIZE)).isEqualTo(100);
        assertThat(countActive()).isEqualTo(150);
        assertThat(campaignService.closeExpiredBatch(NOW, CampaignDeadlineScheduler.BATCH_SIZE)).isEqualTo(100);
        assertThat(countActive()).isEqualTo(50);
        assertThat(campaignService.closeExpiredBatch(NOW, CampaignDeadlineScheduler.BATCH_SIZE)).isEqualTo(50);
        assertThat(countActive()).isZero();
        assertThat(campaignService.closeExpiredBatch(NOW, CampaignDeadlineScheduler.BATCH_SIZE)).isZero();
        assertThat(countByStatus("CLOSED")).isEqualTo(125);
        assertThat(countByStatus("CANCELLED")).isEqualTo(125);
    }

    @Test
    void schedulerRunClosesAllBatches() {
        insertExpired(250);

        assertThat(scheduler(NOW).closeExpired()).isEqualTo(250);

        assertThat(countActive()).isZero();
        assertThat(countByStatus("CLOSED")).isEqualTo(125);
        assertThat(countByStatus("CANCELLED")).isEqualTo(125);
    }

    @Test
    void skipsCampaignLockedByRunningJoin() throws Exception {
        UUID locked = insert(NOW.minusSeconds(60), "OPEN", 3, 0);
        UUID free1 = insert(NOW.minusSeconds(60), "OPEN", 3, 0);
        UUID free2 = insert(NOW.minusSeconds(60), "THRESHOLD_REACHED", 3, 3);

        CountDownLatch lockHeld = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        CompletableFuture<Void> join = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(status -> {
            campaignRepository.findByIdForUpdate(locked).orElseThrow();
            lockHeld.countDown();
            await(release);
        }));
        try {
            assertThat(lockHeld.await(10, TimeUnit.SECONDS)).as("row locked by the other transaction").isTrue();

            long startedAt = System.nanoTime();
            int closed = scheduler(NOW).closeExpired();
            Duration elapsed = Duration.ofNanos(System.nanoTime() - startedAt);

            assertThat(closed).isEqualTo(2);
            assertThat(elapsed).as("no waiting for the locked row").isLessThan(Duration.ofSeconds(5));
            assertThat(status(locked)).isEqualTo("OPEN");
            assertThat(status(free1)).isEqualTo("CANCELLED");
            assertThat(status(free2)).isEqualTo("CLOSED");
        } finally {
            release.countDown();
            join.get(10, TimeUnit.SECONDS);
        }

        assertThat(scheduler(NOW).closeExpired()).isEqualTo(1);
        assertThat(status(locked)).isEqualTo("CANCELLED");
    }

    private CampaignDeadlineScheduler scheduler(Instant now) {
        return new CampaignDeadlineScheduler(campaignService, Clock.fixed(now, ZoneOffset.UTC));
    }

    private UUID insert(Instant deadline, String status, int min, int participantCount) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO campaigns (id, organizer_id, title, category, base_price, min_participants,
                    max_participants, participant_count, deadline, pickup_address, pickup_location, pickup_time, status)
                VALUES (?, ?, 'Kampania', 'FOOD', 40, ?, 30, ?, ?, 'Kraków',
                    CAST(ST_SetSRID(ST_MakePoint(19.9366, 50.0614), 4326) AS geography), ?, ?)""",
                id, organizerId, min, participantCount, utc(deadline), utc(deadline.plusSeconds(86_400)), status);
        return id;
    }

    /** {@code count} expired campaigns: half with the minimum reached (to be CLOSED), half without. */
    private void insertExpired(int count) {
        jdbc.update("""
                INSERT INTO campaigns (id, organizer_id, title, category, base_price, min_participants,
                    max_participants, participant_count, deadline, pickup_address, pickup_location, pickup_time, status)
                SELECT gen_random_uuid(), ?, 'Kampania ' || g, 'FOOD', 40, 3, 30,
                    CASE WHEN g % 2 = 0 THEN 3 ELSE 1 END,
                    ? - g * interval '1 minute', 'Kraków',
                    CAST(ST_SetSRID(ST_MakePoint(19.9366, 50.0614), 4326) AS geography),
                    ? + interval '1 day',
                    CASE WHEN g % 2 = 0 THEN 'THRESHOLD_REACHED' ELSE 'OPEN' END
                FROM generate_series(1, ?) AS g""",
                organizerId, utc(NOW), utc(NOW), count);
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private String status(UUID id) {
        return jdbc.queryForObject("SELECT status FROM campaigns WHERE id = ?", String.class, id);
    }

    private int participantCount(UUID id) {
        return jdbc.queryForObject("SELECT participant_count FROM campaigns WHERE id = ?", Integer.class, id);
    }

    private int countActive() {
        return jdbc.queryForObject("SELECT count(*) FROM campaigns WHERE organizer_id = ?"
                + " AND status IN ('OPEN', 'THRESHOLD_REACHED')", Integer.class, organizerId);
    }

    private int countByStatus(String status) {
        return jdbc.queryForObject("SELECT count(*) FROM campaigns WHERE organizer_id = ? AND status = ?",
                Integer.class, organizerId, status);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Lock was not released in time");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }
}
