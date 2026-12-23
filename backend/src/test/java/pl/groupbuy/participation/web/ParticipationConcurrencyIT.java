package pl.groupbuy.participation.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletResponse;

import com.jayway.jsonpath.JsonPath;

/**
 * FR11 under concurrent joins (D05, 06b): 50 users join a campaign with 10 places at the same
 * moment. The class has no test transaction: the campaign and the users are committed before the
 * threads start, and every request runs in its own transaction of {@code ParticipationService.join},
 * so the {@code SELECT ... FOR UPDATE} on the campaign row queues the joins: all places get taken
 * and the rejected requests get {@code CAMPAIGN_FULL}.
 */
class ParticipationConcurrencyIT extends ParticipationItSupport {

    private static final Logger log = LoggerFactory.getLogger(ParticipationConcurrencyIT.class);

    private static final int PLACES = 10;
    private static final int USERS = 50;

    private final List<Caller> callers = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        deleteUsers(callers);
        callers.clear();
    }

    @Test
    void concurrentJoinsNeverExceedLimit() throws Exception {
        Caller organizer = register("Pasieka");
        UUID campaignId = createCampaign(organizer, 5, PLACES);
        List<Caller> participants = new ArrayList<>();
        for (int i = 0; i < USERS; i++) {
            participants.add(register("Uczestnik " + i));
        }

        ExecutorService executor = Executors.newFixedThreadPool(USERS);
        CountDownLatch ready = new CountDownLatch(USERS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
        try {
            for (Caller participant : participants) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return join(participant, campaignId).andReturn().getResponse();
                }));
            }
            assertThat(ready.await(30, TimeUnit.SECONDS)).as("all threads ready").isTrue();

            long startedAt = System.nanoTime();
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(60, TimeUnit.SECONDS));
            }
            Duration elapsed = Duration.ofNanos(System.nanoTime() - startedAt);

            Map<Integer, Long> byStatus = responses.stream()
                    .collect(Collectors.groupingBy(MockHttpServletResponse::getStatus, Collectors.counting()));
            log.info("{} concurrent joins, limit {}: {} accepted, {} rejected in {} ms",
                    USERS, PLACES, byStatus.getOrDefault(201, 0L), byStatus.getOrDefault(409, 0L),
                    elapsed.toMillis());

            assertThat(byStatus).containsOnlyKeys(201, 409)
                    .containsEntry(201, (long) PLACES)
                    .containsEntry(409, (long) (USERS - PLACES));
            List<String> rejectionCodes = new ArrayList<>();
            for (MockHttpServletResponse response : responses) {
                if (response.getStatus() == 409) {
                    rejectionCodes.add(JsonPath.read(response.getContentAsString(), "$.code"));
                }
            }
            assertThat(rejectionCodes).hasSize(USERS - PLACES).containsOnly("CAMPAIGN_FULL");
        } finally {
            executor.shutdownNow();
        }

        Map<String, Long> rowsByStatus = jdbc.queryForList(
                        "SELECT status FROM participations WHERE campaign_id = ?", String.class, campaignId)
                .stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        assertThat(rowsByStatus).containsOnly(Map.entry("ACTIVE", (long) PLACES));
        assertThat(participantCount(campaignId)).isEqualTo(PLACES);
        assertThat(campaignStatus(campaignId)).isEqualTo("THRESHOLD_REACHED");
        assertParticipantCountConsistent(campaignId);
    }

    private Caller register(String displayName) {
        Caller caller = newCaller(displayName);
        callers.add(caller);
        return caller;
    }
}
