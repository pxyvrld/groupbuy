package pl.groupbuy.campaign.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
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
import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.auth.service.JwtService;

@AutoConfigureMockMvc
class CampaignControllerIT extends IntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    /** Kraków, Rynek Główny; latitude differs from longitude, so a swapped order is detected. */
    private static final double LAT = 50.0614;
    private static final double LNG = 19.9366;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtService jwtService;

    // --- POST /api/campaigns ---

    @Test
    void createResponseHasAllFields() throws Exception {
        Caller organizer = newCaller("Pasieka Pod Lipami");

        ResultActions result = mockMvc.perform(withToken(post("/api/campaigns"), organizer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(validRequest())));

        String id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        result.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/api/campaigns/" + id)));
        expectDetailsOfNewCampaign(result, organizer);
    }

    @Test
    void createStoresPickupPointWhereIndicated() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());

        Map<String, Object> stored = jdbc.queryForMap("""
                SELECT ST_Y(pickup_location::geometry) AS lat,
                       ST_X(pickup_location::geometry) AS lng,
                       ST_SRID(pickup_location::geometry) AS srid,
                       ST_DWithin(pickup_location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, 1) AS at_point,
                       ST_DWithin(pickup_location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, 1000) AS at_swapped
                FROM campaigns WHERE id = ?""",
                LNG, LAT, LAT, LNG, id);

        assertThat((Double) stored.get("lat")).isCloseTo(LAT, within(1e-9));
        assertThat((Double) stored.get("lng")).isCloseTo(LNG, within(1e-9));
        assertThat(stored).containsEntry("srid", 4326)
                .containsEntry("at_point", true)
                .containsEntry("at_swapped", false);

        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(jsonPath("$.pickup.lat").value(LAT))
                .andExpect(jsonPath("$.pickup.lng").value(LNG));
    }

    @Test
    void createAsGuestGivesUnauthorized() throws Exception {
        mockMvc.perform(post("/api/campaigns").contentType(MediaType.APPLICATION_JSON).content(json(validRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void createWithInvalidFieldsGivesValidationErrorWithFields() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("title", " ");
        request.remove("category");
        request.put("imageUrl", "ftp://example.com/miod.jpg");
        request.put("basePrice", 0);
        request.put("priceTiers", List.of());
        request.put("pickup", Map.of("lat", 91, "lng", -181, "address", "ul. Królewska 57"));

        expectValidationError(create(newCaller("Anna"), request),
                "title", "category", "imageUrl", "basePrice", "priceTiers", "pickup.lat", "pickup.lng");
    }

    @Test
    void createWithMinAboveMaxGivesErrorOnMaxParticipants() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("minParticipants", 12);
        request.put("maxParticipants", 11);
        request.put("priceTiers", List.of(tier(5, "36.00")));

        expectValidationError(create(newCaller("Anna"), request), "maxParticipants");
    }

    @Test
    void createWithTiersNotAscendingGivesErrorOnTier() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("priceTiers", List.of(tier(10, "36.00"), tier(5, "32.00")));

        expectValidationError(create(newCaller("Anna"), request), "priceTiers[1].minParticipants");
    }

    @Test
    void createWithTierPricesNotDescendingGivesErrorOnTier() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("priceTiers", List.of(tier(5, "32.00"), tier(10, "32.00")));

        expectValidationError(create(newCaller("Anna"), request), "priceTiers[1].unitPrice");
    }

    @Test
    void createWithTierPriceNotBelowBasePriceGivesErrorOnTier() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("priceTiers", List.of(tier(5, "42.00"), tier(10, "32.00")));

        expectValidationError(create(newCaller("Anna"), request), "priceTiers[0].unitPrice");
    }

    @Test
    void createWithTierAboveMaxParticipantsGivesErrorOnTier() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("priceTiers", List.of(tier(5, "36.00"), tier(21, "32.00")));

        expectValidationError(create(newCaller("Anna"), request), "priceTiers[1].minParticipants");
    }

    @Test
    void createWithDeadlineInPastGivesErrorOnDeadline() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("deadline", Instant.now().minus(1, ChronoUnit.HOURS).toString());

        expectValidationError(create(newCaller("Anna"), request), "deadline");
    }

    @Test
    void createWithPickupNotAfterDeadlineGivesErrorOnPickupTime() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("pickupTime", request.get("deadline"));

        expectValidationError(create(newCaller("Anna"), request), "pickupTime");
    }

    @Test
    void createWithUnknownCategoryGivesErrorOnCategory() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("category", "XYZ");

        expectValidationError(create(newCaller("Anna"), request), "category");
    }

    @Test
    void createWithBadDateGivesErrorOnThatField() throws Exception {
        Map<String, Object> request = validRequest();
        request.put("deadline", "jutro");

        expectValidationError(create(newCaller("Anna"), request), "deadline");
    }

    // --- GET /api/campaigns/{id} ---

    @Test
    void detailsAsGuestHaveNoCallerContext() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.isOrganizer").value(false))
                .andExpect(jsonPath("$.myParticipationStatus").isEmpty());
    }

    @Test
    void detailsAsOrganizerSayIsOrganizer() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());

        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), organizer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isOrganizer").value(true))
                .andExpect(jsonPath("$.myParticipationStatus").isEmpty());
    }

    @Test
    void detailsAsParticipantShowParticipationStatus() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());
        Caller participant = newCaller("Jan");
        Caller other = newCaller("Ewa");
        insertParticipation(id, participant, "ACTIVE", 1);

        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), participant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isOrganizer").value(false))
                .andExpect(jsonPath("$.myParticipationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.participantCount").value(1));
        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), other))
                .andExpect(jsonPath("$.isOrganizer").value(false))
                .andExpect(jsonPath("$.myParticipationStatus").isEmpty());
    }

    @Test
    void detailsSayIsEditableOnlyToOrganizerOfCampaignWithoutParticipants() throws Exception {
        Caller organizer = newCaller("Anna");
        Caller other = newCaller("Ewa");
        UUID id = createCampaign(organizer, validRequest());

        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), organizer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isEditable").value(true));
        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isEditable").value(false));
        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isEditable").value(false));
    }

    @Test
    void detailsAreNotEditableForOrganizerOnceSomeoneJoined() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        insertParticipation(id, newCaller("Jan"), "ACTIVE", 1);

        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), organizer))
                .andExpect(jsonPath("$.isOrganizer").value(true))
                .andExpect(jsonPath("$.isEditable").value(false));
    }

    @Test
    void detailsAreNotEditableForOrganizerOfCancelledCampaign() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());

        cancel(organizer, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.isEditable").value(false));
    }

    @Test
    void detailsFollowPriceTiersOfParticipantCount() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        setParticipantCount(id, 4);
        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(jsonPath("$.currentUnitPrice").value(42.0))
                .andExpect(jsonPath("$.nextTier.minParticipants").value(5))
                .andExpect(jsonPath("$.nextTier.participantsNeeded").value(1));

        setParticipantCount(id, 5);
        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(jsonPath("$.currentUnitPrice").value(36.0))
                .andExpect(jsonPath("$.nextTier.minParticipants").value(10))
                .andExpect(jsonPath("$.nextTier.unitPrice").value(32.0))
                .andExpect(jsonPath("$.nextTier.participantsNeeded").value(5));

        setParticipantCount(id, 10);
        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(jsonPath("$.currentUnitPrice").value(32.0))
                .andExpect(jsonPath("$.nextTier").isEmpty());
    }

    @Test
    void detailsOfUnknownCampaignGiveNotFound() throws Exception {
        mockMvc.perform(get("/api/campaigns/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void detailsWithInvalidTokenGiveInvalidToken() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        mockMvc.perform(get("/api/campaigns/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    // --- PUT /api/campaigns/{id} ---

    @Test
    void updateByOrganizerReplacesDataAndIncrementsVersion() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        Map<String, Object> request = validRequest();
        request.put("title", "Miód rzepakowy");
        request.put("maxParticipants", 30);
        request.put("pickup", Map.of("lat", 50.0647, "lng", 19.9450, "address", "ul. Długa 1, Kraków"));
        request.put("priceTiers", List.of(tier(5, "35.00"), tier(15, "30.00")));
        request.put("version", 0);

        update(organizer, id, request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Miód rzepakowy"))
                .andExpect(jsonPath("$.maxParticipants").value(30))
                .andExpect(jsonPath("$.pickup.lat").value(50.0647))
                .andExpect(jsonPath("$.pickup.lng").value(19.9450))
                .andExpect(jsonPath("$.pickup.address").value("ul. Długa 1, Kraków"))
                .andExpect(jsonPath("$.priceTiers[*].minParticipants").value(containsInAnyOrder(5, 15)))
                .andExpect(jsonPath("$.priceTiers[0].unitPrice").value(35.0))
                .andExpect(jsonPath("$.priceTiers[1].unitPrice").value(30.0))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.isOrganizer").value(true));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM price_tiers WHERE campaign_id = ?", Integer.class, id))
                .isEqualTo(2);
    }

    @Test
    void updateByOtherUserGivesForbidden() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        update(newCaller("Jan"), id, withVersion(validRequest(), 0))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void updateAsGuestGivesUnauthorized() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        mockMvc.perform(put("/api/campaigns/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json(withVersion(validRequest(), 0))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void updateOfUnknownCampaignGivesNotFound() throws Exception {
        update(newCaller("Anna"), UUID.randomUUID(), withVersion(validRequest(), 0))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void updateWithStaleVersionGivesVersionConflict() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        Map<String, Object> firstEdit = withVersion(validRequest(), 0);
        firstEdit.put("title", "Miód rzepakowy");
        update(organizer, id, firstEdit).andExpect(status().isOk());

        update(organizer, id, withVersion(validRequest(), 0))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
    }

    @Test
    void updateOfTierPriceOnlyIncrementsVersion() throws Exception {
        Caller organizer = newCaller("Anna");
        Map<String, Object> request = validRequest();
        UUID id = createCampaign(organizer, request);
        request.put("priceTiers", List.of(tier(5, "35.00"), tier(10, "32.00")));

        update(organizer, id, withVersion(request, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceTiers[0].unitPrice").value(35.0))
                .andExpect(jsonPath("$.version").value(1));
        update(organizer, id, withVersion(request, 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
    }

    @Test
    void updateWithoutVersionGivesValidationError() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());

        expectValidationError(update(organizer, id, validRequest()), "version");
    }

    @Test
    void updateWithInvalidDataGivesValidationError() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        Map<String, Object> request = withVersion(validRequest(), 0);
        request.put("priceTiers", List.of(tier(5, "50.00")));

        expectValidationError(update(organizer, id, request), "priceTiers[0].unitPrice");
    }

    @Test
    void updateWithActiveParticipationGivesNotEditable() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        insertParticipation(id, newCaller("Jan"), "ACTIVE", 1);

        update(organizer, id, withVersion(validRequest(), 0))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_EDITABLE"));
    }

    @Test
    void updateWithOnlyCancelledParticipationIsAllowed() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        insertParticipation(id, newCaller("Jan"), "CANCELLED", 0);

        update(organizer, id, withVersion(validRequest(), 0)).andExpect(status().isOk());
    }

    // --- POST /api/campaigns/{id}/cancel ---

    @Test
    void cancelByOrganizerCancelsCampaign() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());

        cancel(organizer, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.isOrganizer").value(true));
    }

    @Test
    void cancelFromClosedIsAllowed() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        jdbc.update("UPDATE campaigns SET status = 'CLOSED' WHERE id = ?", id);

        cancel(organizer, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cancelTwiceGivesNotCancellable() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        cancel(organizer, id).andExpect(status().isOk());

        cancel(organizer, id)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_CANCELLABLE"));
    }

    @Test
    void updateAfterCancelGivesNotEditable() throws Exception {
        Caller organizer = newCaller("Anna");
        UUID id = createCampaign(organizer, validRequest());
        String body = cancel(organizer, id).andReturn().getResponse().getContentAsString();
        int version = JsonPath.read(body, "$.version");

        update(organizer, id, withVersion(validRequest(), version))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_EDITABLE"));
    }

    @Test
    void cancelByOtherUserGivesForbidden() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        cancel(newCaller("Jan"), id)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/campaigns/{id}", id)).andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void cancelAsGuestGivesUnauthorized() throws Exception {
        UUID id = createCampaign(newCaller("Anna"), validRequest());

        mockMvc.perform(post("/api/campaigns/{id}/cancel", id))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void cancelOfUnknownCampaignGivesNotFound() throws Exception {
        cancel(newCaller("Anna"), UUID.randomUUID())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // --- helpers ---

    private record Caller(User user, String token) {
    }

    private Caller newCaller(String displayName) {
        User user = authService.register("user-" + UUID.randomUUID() + "@example.com", displayName, "tajne-haslo-1");
        return new Caller(user, jwtService.generateToken(user.getId()));
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, Caller caller) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + caller.token());
    }

    /** Valid request: base price 42, tiers from 5 (36) and from 10 (32), 3–20 participants. */
    private static Map<String, Object> validRequest() {
        Instant deadline = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("title", "Miód wielokwiatowy");
        request.put("description", "Miód z pasieki pod Wieliczką.");
        request.put("category", "FOOD");
        request.put("imageUrl", "https://example.com/miod.jpg");
        request.put("basePrice", "42.00");
        request.put("minParticipants", 3);
        request.put("maxParticipants", 20);
        request.put("priceTiers", new ArrayList<>(List.of(tier(5, "36.00"), tier(10, "32.00"))));
        request.put("deadline", deadline.toString());
        request.put("pickupTime", deadline.plus(2, ChronoUnit.DAYS).toString());
        request.put("pickup", Map.of("lat", LAT, "lng", LNG, "address", "ul. Królewska 57, Kraków"));
        return request;
    }

    private static Map<String, Object> tier(int minParticipants, String unitPrice) {
        return Map.of("minParticipants", minParticipants, "unitPrice", unitPrice);
    }

    private static Map<String, Object> withVersion(Map<String, Object> request, long version) {
        request.put("version", version);
        return request;
    }

    private String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    private ResultActions create(Caller caller, Map<String, Object> request) throws Exception {
        return mockMvc.perform(withToken(post("/api/campaigns"), caller)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(request)));
    }

    private UUID createCampaign(Caller caller, Map<String, Object> request) throws Exception {
        String body = create(caller, request).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private ResultActions update(Caller caller, UUID id, Map<String, Object> request) throws Exception {
        return mockMvc.perform(withToken(put("/api/campaigns/{id}", id), caller)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(request)));
    }

    private ResultActions cancel(Caller caller, UUID id) throws Exception {
        return mockMvc.perform(withToken(post("/api/campaigns/{id}/cancel", id), caller));
    }

    /** Participation as the join operation will store it (D23): the row and the counter together. */
    private void insertParticipation(UUID campaignId, Caller caller, String status, int participantCount) {
        jdbc.update("INSERT INTO participations (id, campaign_id, user_id, status, joined_at) VALUES (?, ?, ?, ?, now())",
                UUID.randomUUID(), campaignId, caller.user().getId(), status);
        setParticipantCount(campaignId, participantCount);
    }

    private void setParticipantCount(UUID campaignId, int participantCount) {
        jdbc.update("UPDATE campaigns SET participant_count = ? WHERE id = ?", participantCount, campaignId);
    }

    private static void expectValidationError(ResultActions result, String... fields) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        for (String field : fields) {
            result.andExpect(jsonPath("$.errors[*].field").value(hasItem(field)));
        }
    }

    private static void expectDetailsOfNewCampaign(ResultActions result, Caller organizer) throws Exception {
        result.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.title").value("Miód wielokwiatowy"))
                .andExpect(jsonPath("$.description").value("Miód z pasieki pod Wieliczką."))
                .andExpect(jsonPath("$.category").value("FOOD"))
                .andExpect(jsonPath("$.imageUrl").value("https://example.com/miod.jpg"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.basePrice").value(42.0))
                .andExpect(jsonPath("$.currentUnitPrice").value(42.0))
                .andExpect(jsonPath("$.participantCount").value(0))
                .andExpect(jsonPath("$.minParticipants").value(3))
                .andExpect(jsonPath("$.maxParticipants").value(20))
                .andExpect(jsonPath("$.priceTiers[0].minParticipants").value(5))
                .andExpect(jsonPath("$.priceTiers[0].unitPrice").value(36.0))
                .andExpect(jsonPath("$.priceTiers[1].minParticipants").value(10))
                .andExpect(jsonPath("$.priceTiers[1].unitPrice").value(32.0))
                .andExpect(jsonPath("$.nextTier.minParticipants").value(5))
                .andExpect(jsonPath("$.nextTier.unitPrice").value(36.0))
                .andExpect(jsonPath("$.nextTier.participantsNeeded").value(5))
                .andExpect(jsonPath("$.pickup.lat").value(LAT))
                .andExpect(jsonPath("$.pickup.lng").value(LNG))
                .andExpect(jsonPath("$.pickup.address").value("ul. Królewska 57, Kraków"))
                .andExpect(jsonPath("$.deadline").isString())
                .andExpect(jsonPath("$.pickupTime").isString())
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.organizer.id").value(organizer.user().getId().toString()))
                .andExpect(jsonPath("$.organizer.displayName").value(organizer.user().getDisplayName()))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.myParticipationStatus").isEmpty())
                .andExpect(jsonPath("$.isOrganizer").value(true))
                .andExpect(jsonPath("$.distanceKm").doesNotExist());
    }
}
