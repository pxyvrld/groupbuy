package pl.groupbuy.image.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.util.unit.DataSize;

class UploadRateLimiterTest {

    private static final int LIMIT = 30;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
    private final UploadRateLimiter limiter = new UploadRateLimiter(
            new ImageProperties(Path.of("unused"), DataSize.ofMegabytes(5), 50_000_000L, LIMIT, 2), clock);

    @Test
    void allowsLimitWithinAnHourThenRejects() {
        UUID user = UUID.randomUUID();
        for (int i = 0; i < LIMIT; i++) {
            limiter.acquire(user);
            clock.advance(Duration.ofSeconds(10));
        }

        assertThatThrownBy(() -> limiter.acquire(user))
                .isInstanceOfSatisfying(ImageUploadLimitException.class, ex -> {
                    // The first upload was 300 s ago, so it leaves the hour in 3300 s.
                    assertThat(ex.getRetryAfterSeconds()).isEqualTo(3300);
                    assertThat(ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("3300");
                });
    }

    @Test
    void rejectedAttemptsDoNotExtendTheWait() {
        UUID user = UUID.randomUUID();
        for (int i = 0; i < LIMIT; i++) {
            limiter.acquire(user);
        }
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> limiter.acquire(user)).isInstanceOf(ImageUploadLimitException.class);
        }

        clock.advance(Duration.ofHours(1).plusSeconds(1));

        assertThatNoException().isThrownBy(() -> limiter.acquire(user));
    }

    @Test
    void limitIsPerUser() {
        UUID busy = UUID.randomUUID();
        for (int i = 0; i < LIMIT; i++) {
            limiter.acquire(busy);
        }

        assertThatNoException().isThrownBy(() -> limiter.acquire(UUID.randomUUID()));
    }

    @Test
    void purgeForgetsUsersWithoutRecentUploads() {
        limiter.acquire(UUID.randomUUID());
        clock.advance(Duration.ofMinutes(30));
        limiter.acquire(UUID.randomUUID());
        clock.advance(Duration.ofMinutes(31));

        limiter.purgeExpired();

        assertThat(limiter.trackedUsers()).isEqualTo(1);
    }

    static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
