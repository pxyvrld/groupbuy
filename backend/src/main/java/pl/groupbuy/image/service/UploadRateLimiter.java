package pl.groupbuy.image.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Upload limit per user within a sliding hour (D39), kept in memory: it holds for one application
 * instance and starts empty after a restart, which is enough to stop a runaway client.
 */
@Component
public class UploadRateLimiter {

    static final Duration WINDOW = Duration.ofHours(1);

    private final Map<UUID, Deque<Instant>> uploads = new ConcurrentHashMap<>();
    private final int limit;
    private final Clock clock;

    public UploadRateLimiter(ImageProperties properties, Clock clock) {
        this.limit = properties.uploadsPerHour();
        this.clock = clock;
    }

    /**
     * Counts an upload of {@code userId}.
     *
     * @throws ImageUploadLimitException if the user already started {@code limit} uploads within
     *                                   the last hour; it says when the oldest of them leaves the window
     */
    public void acquire(UUID userId) {
        Instant now = clock.instant();
        Instant[] retryAt = {null};
        uploads.compute(userId, (id, times) -> {
            Deque<Instant> recent = times == null ? new ArrayDeque<>() : times;
            dropExpired(recent, now);
            if (recent.size() >= limit) {
                retryAt[0] = recent.peekFirst().plus(WINDOW);
            } else {
                recent.addLast(now);
            }
            return recent;
        });
        if (retryAt[0] != null) {
            throw new ImageUploadLimitException(Duration.between(now, retryAt[0]));
        }
    }

    /** Forgets users without an upload in the last hour, so the map does not grow forever. */
    public void purgeExpired() {
        Instant now = clock.instant();
        uploads.keySet().forEach(id -> uploads.computeIfPresent(id, (key, times) -> {
            dropExpired(times, now);
            return times.isEmpty() ? null : times;
        }));
    }

    int trackedUsers() {
        return uploads.size();
    }

    private static void dropExpired(Deque<Instant> times, Instant now) {
        Instant start = now.minus(WINDOW);
        while (!times.isEmpty() && !times.peekFirst().isAfter(start)) {
            times.removeFirst();
        }
    }
}
