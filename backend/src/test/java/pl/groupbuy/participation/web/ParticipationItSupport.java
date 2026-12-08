package pl.groupbuy.participation.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.auth.service.JwtService;

/**
 * Helpers of the participation integration tests. Test data are committed through JDBC and the
 * API, without a test transaction, so every request runs in its own transaction as in production.
 */
@AutoConfigureMockMvc
abstract class ParticipationItSupport extends IntegrationTest {

    /** Kraków, Rynek Główny. */
    static final double LAT = 50.0614;
    static final double LNG = 19.9366;

    /** BCrypt hash of no real password: these users get a token directly and never log in. */
    private static final String UNUSED_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5BWX4Z8xGzK7S2l6mWfX0rF0tQ1aS";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JsonMapper jsonMapper;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JwtService jwtService;

    record Caller(UUID id, String displayName, String token) {
    }

    /** A committed user with a valid token. */
    Caller newCaller(String displayName) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, display_name) VALUES (?, ?, ?, ?)",
                id, "user-" + id + "@example.com", UNUSED_HASH, displayName);
        return new Caller(id, displayName, jwtService.generateToken(id));
    }

    void deleteUsers(List<Caller> callers) {
        for (Caller caller : callers) {
            jdbc.update("DELETE FROM participations WHERE user_id = ?", caller.id());
            jdbc.update("DELETE FROM campaigns WHERE organizer_id = ?", caller.id());
            jdbc.update("DELETE FROM users WHERE id = ?", caller.id());
        }
    }

    static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, Caller caller) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + caller.token());
    }

    /**
     * Campaign created through the API: base price 42, tiers from {@code min} (36) and from
     * {@code max} (32), deadline in 7 days.
     */
    UUID createCampaign(Caller organizer, int min, int max) throws Exception {
        Instant deadline = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        List<Map<String, Object>> tiers = min < max
                ? List.of(tier(min, "36.00"), tier(max, "32.00"))
                : List.of(tier(max, "32.00"));
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("title", "Miód wielokwiatowy");
        request.put("category", "FOOD");
        request.put("basePrice", "42.00");
        request.put("minParticipants", min);
        request.put("maxParticipants", max);
        request.put("priceTiers", tiers);
        request.put("deadline", deadline.toString());
        request.put("pickupTime", deadline.plus(2, ChronoUnit.DAYS).toString());
        request.put("pickup", Map.of("lat", LAT, "lng", LNG, "address", "ul. Królewska 57, Kraków"));
        String body = mockMvc.perform(withToken(post("/api/campaigns"), organizer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private static Map<String, Object> tier(int minParticipants, String unitPrice) {
        return Map.of("minParticipants", minParticipants, "unitPrice", unitPrice);
    }

    ResultActions join(Caller caller, UUID campaignId) throws Exception {
        return mockMvc.perform(withToken(post("/api/campaigns/{id}/participations", campaignId), caller));
    }

    UUID joined(Caller caller, UUID campaignId) throws Exception {
        String body = join(caller, campaignId).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    ResultActions leave(Caller caller, UUID campaignId) throws Exception {
        return mockMvc.perform(withToken(delete("/api/campaigns/{id}/participations/me", campaignId), caller));
    }

    ResultActions pickedUp(Caller caller, UUID campaignId, UUID participationId) throws Exception {
        return mockMvc.perform(withToken(
                post("/api/campaigns/{id}/participations/{pid}/picked-up", campaignId, participationId), caller));
    }

    ResultActions participants(Caller caller, UUID campaignId) throws Exception {
        return mockMvc.perform(withToken(get("/api/campaigns/{id}/participants", campaignId), caller));
    }

    ResultActions complete(Caller caller, UUID campaignId) throws Exception {
        return mockMvc.perform(withToken(post("/api/campaigns/{id}/complete", campaignId), caller));
    }

    ResultActions cancel(Caller caller, UUID campaignId) throws Exception {
        return mockMvc.perform(withToken(post("/api/campaigns/{id}/cancel", campaignId), caller));
    }

    /** State set directly, as the scheduler or time would set it. */
    void setStatus(UUID campaignId, String status) {
        jdbc.update("UPDATE campaigns SET status = ? WHERE id = ?", status, campaignId);
    }

    /** Deadline one minute ago; the scheduler (off in tests) has not closed the campaign yet. */
    void expireDeadline(UUID campaignId) {
        jdbc.update("UPDATE campaigns SET deadline = now() - interval '1 minute' WHERE id = ?", campaignId);
    }

    String campaignStatus(UUID campaignId) {
        return jdbc.queryForObject("SELECT status FROM campaigns WHERE id = ?", String.class, campaignId);
    }

    int participantCount(UUID campaignId) {
        return jdbc.queryForObject("SELECT participant_count FROM campaigns WHERE id = ?", Integer.class, campaignId);
    }

    /** D23: {@code participant_count} equals the number of ACTIVE and PICKED_UP participations. */
    void assertParticipantCountConsistent(UUID campaignId) {
        Integer counted = jdbc.queryForObject(
                "SELECT count(*) FROM participations WHERE campaign_id = ? AND status IN ('ACTIVE', 'PICKED_UP')",
                Integer.class, campaignId);
        assertThat(participantCount(campaignId)).as("participant_count of %s", campaignId).isEqualTo(counted);
    }

    static void expectConflict(ResultActions result, String code) throws Exception {
        result.andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.detail").isString());
    }
}
