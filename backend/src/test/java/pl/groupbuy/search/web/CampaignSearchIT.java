package pl.groupbuy.search.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.hamcrest.Matcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.auth.service.JwtService;
import pl.groupbuy.search.persistence.CampaignSearchRepository;

/**
 * Radius search against PostGIS. Every test runs in a transaction that is rolled back; campaigns
 * left by other test classes are deleted inside it, so only the data set below is visible.
 *
 * <p>Data set around Kraków, Rynek Główny (C). Offsets from the WGS 84 ellipsoid at latitude 50°:
 * 1° of latitude ≈ 111 229 m, 1° of longitude ≈ 71 697 m.
 */
@AutoConfigureMockMvc
@Transactional
class CampaignSearchIT extends IntegrationTest {

    private static final String NEARBY = "/api/campaigns/nearby";

    /** Kraków, Rynek Główny; latitude differs from longitude, so a swapped order is detected. */
    private static final double LAT = 50.0614;
    private static final double LNG = 19.9366;

    private static final double M_PER_DEG_LAT = 111_229;
    private static final double M_PER_DEG_LNG = 71_697;

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private NamedParameterJdbcTemplate namedJdbc;

    @Autowired
    private JwtService jwtService;

    private UUID organizerId;

    /** 0.9 km north of C. FOOD, tiers 10 → 36, 20 → 32, 12 participants. */
    private UUID north09;
    /** 1.1 km north of C. HOME, no tier reached. */
    private UUID north11;
    /** 3 km east of C. FOOD, the earliest deadline. */
    private UUID east30;
    /** 4.5 km south of C. SPORT, the newest. */
    private UUID south45;
    /** At C with latitude and longitude swapped (lat 19.9366, lng 50.0614). */
    private UUID swapped;

    @BeforeEach
    void insertDataSet() {
        jdbc.update("DELETE FROM campaigns");
        organizerId = insertUser();

        north09 = insert(campaign("Miód wielokwiatowy", "FOOD", north(900), LNG)
                .participants(12).deadlineInDays(5).createdDaysAgo(4));
        insertTier(north09, 10, "36.00");
        insertTier(north09, 20, "32.00");
        north11 = insert(campaign("Pościel bawełniana", "HOME", north(1100), LNG)
                .participants(3).deadlineInDays(6).createdDaysAgo(3));
        insertTier(north11, 5, "80.00");
        east30 = insert(campaign("Kawa ziarnista", "FOOD", LAT, east(3000))
                .deadlineInDays(1).createdDaysAgo(2));
        insertTier(east30, 10, "50.00");
        south45 = insert(campaign("Piłka do siatkówki", "SPORT", north(-4500), LNG)
                .status("THRESHOLD_REACHED").deadlineInDays(3).createdDaysAgo(1));
        insertTier(south45, 10, "70.00");

        for (String status : List.of("CLOSED", "CANCELLED", "COMPLETED")) {
            insert(campaign("Miód " + status, "FOOD", north(500), LNG).status(status));
        }
        swapped = insert(campaign("Daktyle", "FOOD", LNG, LAT));
    }

    // --- radius and distance ---

    @Test
    void radiusIncludesPointAt900MetresButNotAt1100() throws Exception {
        search("radiusKm", "1")
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[*].id").value(contains(north09.toString())))
                .andExpect(jsonPath("$.content[0].distanceKm").value(closeTo(0.9, 0.005)))
                .andExpect(jsonPath("$.totalElements").value(1));

        search("radiusKm", "1.2")
                .andExpect(jsonPath("$.content[*].id").value(contains(north09.toString(), north11.toString())))
                .andExpect(jsonPath("$.content[1].distanceKm").value(closeTo(1.1, 0.005)));
    }

    @Test
    void summaryHasAllFields() throws Exception {
        search("radiusKm", "1")
                .andExpect(jsonPath("$.content[0].id").value(north09.toString()))
                .andExpect(jsonPath("$.content[0].title").value("Miód wielokwiatowy"))
                .andExpect(jsonPath("$.content[0].category").value("FOOD"))
                .andExpect(jsonPath("$.content[0].image.imageId").value(imageIdOf(north09).toString()))
                .andExpect(jsonPath("$.content[0].image.url").value("/api/images/" + imageIdOf(north09)))
                .andExpect(jsonPath("$.content[0].image.thumbnailUrl")
                        .value("/api/images/" + imageIdOf(north09) + "/thumb"))
                .andExpect(jsonPath("$.content[0].basePrice").value(100.00))
                .andExpect(jsonPath("$.content[0].currentUnitPrice").value(36.00))
                .andExpect(jsonPath("$.content[0].priceTiers[*].minParticipants").value(contains(10, 20)))
                .andExpect(jsonPath("$.content[0].priceTiers[*].unitPrice").value(contains(36.0, 32.0)))
                .andExpect(jsonPath("$.content[0].nextTier.minParticipants").value(20))
                .andExpect(jsonPath("$.content[0].nextTier.unitPrice").value(32.00))
                .andExpect(jsonPath("$.content[0].nextTier.participantsNeeded").value(8))
                .andExpect(jsonPath("$.content[0].participantCount").value(12))
                .andExpect(jsonPath("$.content[0].minParticipants").value(10))
                .andExpect(jsonPath("$.content[0].maxParticipants").value(30))
                .andExpect(jsonPath("$.content[0].deadline").value(NOW.plus(5, ChronoUnit.DAYS).toString()))
                .andExpect(jsonPath("$.content[0].pickupTime").value(NOW.plus(7, ChronoUnit.DAYS).toString()))
                .andExpect(jsonPath("$.content[0].pickup.lat").value(closeTo(north(900), 1e-9)))
                .andExpect(jsonPath("$.content[0].pickup.lng").value(closeTo(LNG, 1e-9)))
                .andExpect(jsonPath("$.content[0].pickup.address").value("ul. Testowa 1, Kraków"))
                .andExpect(jsonPath("$.content[0].status").value("OPEN"))
                .andExpect(jsonPath("$.content[0].createdAt").value(NOW.minus(4, ChronoUnit.DAYS).toString()))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void currentPriceFollowsTiersReached() throws Exception {
        search("radiusKm", "5")
                .andExpect(jsonPath("$.content[0].currentUnitPrice").value(36.00))
                .andExpect(jsonPath("$.content[1].currentUnitPrice").value(100.00))
                .andExpect(jsonPath("$.content[2].currentUnitPrice").value(100.00));
    }

    @Test
    void nextTierIsNullAfterTheLastTier() throws Exception {
        jdbc.update("UPDATE campaigns SET participant_count = 20 WHERE id = ?", north09);

        search("radiusKm", "1")
                .andExpect(jsonPath("$.content[0].currentUnitPrice").value(32.00))
                .andExpect(jsonPath("$.content[0].nextTier").isEmpty());
    }

    @Test
    void campaignWithoutTierReachedPointsToItsFirstTier() throws Exception {
        search("radiusKm", "1.2")
                .andExpect(jsonPath("$.content[1].id").value(north11.toString()))
                .andExpect(jsonPath("$.content[1].nextTier.minParticipants").value(5))
                .andExpect(jsonPath("$.content[1].nextTier.participantsNeeded").value(2));
    }

    @Test
    void closedCancelledAndCompletedCampaignsAreSkipped() throws Exception {
        search("radiusKm", "5")
                .andExpect(jsonPath("$.content[*].id").value(contains(north09.toString(), north11.toString(),
                        east30.toString(), south45.toString())))
                .andExpect(jsonPath("$.content[*].status").value(contains("OPEN", "OPEN", "OPEN", "THRESHOLD_REACHED")))
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void longitudeAndLatitudeAreNotSwapped() throws Exception {
        // From C the campaign at the swapped point is thousands of kilometres away; from the swapped
        // point it is the only result, at distance 0. A swapped order would invert both results.
        search("radiusKm", "50")
                .andExpect(jsonPath("$.content[*].id").value(not(hasItem(swapped.toString()))))
                .andExpect(jsonPath("$.totalElements").value(4));

        mockMvc.perform(get(NEARBY).param("lat", String.valueOf(LNG)).param("lng", String.valueOf(LAT))
                        .param("radiusKm", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id").value(contains(swapped.toString())))
                .andExpect(jsonPath("$.content[0].distanceKm").value(closeTo(0, 1e-6)))
                .andExpect(jsonPath("$.content[0].pickup.lat").value(closeTo(LNG, 1e-9)))
                .andExpect(jsonPath("$.content[0].pickup.lng").value(closeTo(LAT, 1e-9)));
    }

    // --- sorting ---

    @Test
    void sortsByDistanceByDefault() throws Exception {
        Matcher<Iterable<? extends String>> nearestFirst = ids(north09, north11, east30, south45);
        search("radiusKm", "5").andExpect(jsonPath("$.content[*].id").value(nearestFirst));
        search("radiusKm", "5", "sort", "distance").andExpect(jsonPath("$.content[*].id").value(nearestFirst));
    }

    @Test
    void sortsByDeadline() throws Exception {
        search("radiusKm", "5", "sort", "deadline")
                .andExpect(jsonPath("$.content[*].id").value(ids(east30, south45, north09, north11)));
    }

    @Test
    void sortsByNewest() throws Exception {
        search("radiusKm", "5", "sort", "newest")
                .andExpect(jsonPath("$.content[*].id").value(ids(south45, east30, north11, north09)));
    }

    @Test
    void equalSortValuesAreOrderedByDistance() throws Exception {
        jdbc.update("UPDATE campaigns SET deadline = ?, created_at = ? WHERE id IN (?, ?, ?, ?)",
                Timestamp.from(NOW.plus(2, ChronoUnit.DAYS)), Timestamp.from(NOW),
                north09, north11, east30, south45);
        Matcher<Iterable<? extends String>> nearestFirst = ids(north09, north11, east30, south45);

        search("radiusKm", "5", "sort", "deadline").andExpect(jsonPath("$.content[*].id").value(nearestFirst));
        search("radiusKm", "5", "sort", "newest").andExpect(jsonPath("$.content[*].id").value(nearestFirst));
    }

    // --- filters ---

    @Test
    void filtersByPhraseInTitleIgnoringCase() throws Exception {
        search("radiusKm", "5", "q", "MIÓD")
                .andExpect(jsonPath("$.content[*].id").value(contains(north09.toString())))
                .andExpect(jsonPath("$.totalElements").value(1));
        search("radiusKm", "5", "q", "  ")
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void wildcardsInPhraseAreLiteral() throws Exception {
        UUID percent = insert(campaign("Rabat 50% na kawę", "FOOD", LAT, LNG));
        insert(campaign("Rabat 500 zł na kawę", "FOOD", LAT, LNG));
        UUID underscore = insert(campaign("Kabel usb_c", "ELECTRONICS", LAT, LNG));
        insert(campaign("Kabel usb-c", "ELECTRONICS", LAT, LNG));
        UUID backslash = insert(campaign("Ścieżka C:\\dane", "OTHER", LAT, LNG));

        search("radiusKm", "1", "q", "50%")
                .andExpect(jsonPath("$.content[*].id").value(contains(percent.toString())));
        search("radiusKm", "1", "q", "usb_c")
                .andExpect(jsonPath("$.content[*].id").value(contains(underscore.toString())));
        search("radiusKm", "1", "q", "C:\\dane")
                .andExpect(jsonPath("$.content[*].id").value(contains(backslash.toString())));
    }

    @Test
    void filtersByCategory() throws Exception {
        search("radiusKm", "5", "category", "FOOD")
                .andExpect(jsonPath("$.content[*].id").value(ids(north09, east30)))
                .andExpect(jsonPath("$.totalElements").value(2));
        search("radiusKm", "5", "category", "FOOD", "q", "kawa")
                .andExpect(jsonPath("$.content[*].id").value(ids(east30)));
    }

    // --- paging ---

    @Test
    void pagesShareTotalElements() throws Exception {
        search("radiusKm", "5", "size", "3")
                .andExpect(jsonPath("$.content[*].id").value(ids(north09, north11, east30)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(4));
        search("radiusKm", "5", "size", "3", "page", "1")
                .andExpect(jsonPath("$.content[*].id").value(ids(south45)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(4));
        search("radiusKm", "5", "size", "3", "page", "2")
                .andExpect(jsonPath("$.content").value(hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void noResultsGiveEmptyPage() throws Exception {
        mockMvc.perform(get(NEARBY).param("lat", "54.35").param("lng", "18.65").param("radiusKm", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value(hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // --- access ---

    @Test
    void guestAndLoggedInUserGetTheSameResult() throws Exception {
        String asGuest = search("radiusKm", "5").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String asUser = mockMvc.perform(nearby("radiusKm", "5")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(organizerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(asUser).isEqualTo(asGuest);
    }

    // --- validation ---

    @ParameterizedTest
    @CsvSource({"0.5", "50"})
    void radiusAtTheLimitsIsAccepted(String radiusKm) throws Exception {
        search("radiusKm", radiusKm).andExpect(status().isOk());
    }

    @Test
    void radiusAboveLimitGivesValidationError() throws Exception {
        expectValidationError(search("radiusKm", "80"), "radiusKm")
                .andExpect(jsonPath("$.errors[0].message").value("musi być równe lub mniejsze od 50"))
                .andExpect(jsonPath("$.instance").value(NEARBY));
    }

    @ParameterizedTest
    @CsvSource({
            "radiusKm, 0.4", "radiusKm, 50.01", "radiusKm, abc",
            "lat, 90.1", "lat, -91", "lat, abc", "lat, NaN",
            "lng, 180.5", "lng, -181",
            "page, -1", "page, x", "size, 0", "size, 51",
            "sort, price", "category, FOO"})
    void invalidParameterGivesValidationErrorForIt(String parameter, String value) throws Exception {
        expectValidationError(search(parameter, value), parameter);
    }

    @Test
    void wrongTypeHasFormatMessage() throws Exception {
        expectValidationError(search("lat", "abc"), "lat")
                .andExpect(jsonPath("$.errors[0].message").value("Nieprawidłowy format wartości."));
    }

    @Test
    void missingRequiredParametersGiveValidationErrors() throws Exception {
        expectValidationError(mockMvc.perform(get(NEARBY)), "lat", "lng", "radiusKm")
                .andExpect(jsonPath("$.errors[0].message").value("Parametr jest wymagany."));
    }

    // --- query plan ---

    @Test
    void plannerUsesGistIndexForRadiusSearch() {
        jdbc.queryForObject("SELECT setseed(0.42)", Object.class);
        jdbc.update("""
                INSERT INTO campaigns (id, organizer_id, title, category, base_price, min_participants,
                    max_participants, deadline, pickup_address, pickup_location, pickup_time)
                SELECT gen_random_uuid(), ?, 'Kampania ' || i, 'OTHER', 10, 1, 10,
                       now() + interval '3 days', 'Kraków',
                       CAST(ST_SetSRID(ST_MakePoint(19.44 + random(), 49.56 + random()), 4326) AS geography),
                       now() + interval '5 days'
                FROM generate_series(1, 5000) AS i""", organizerId);
        jdbc.execute("ANALYZE campaigns");

        Map<String, Object> params = new HashMap<>();
        params.put("lng", LNG);
        params.put("lat", LAT);
        params.put("radiusM", 1000.0);
        params.put("category", null);
        params.put("titlePattern", null);
        params.put("sort", "DISTANCE");
        params.put("limit", 20);
        params.put("offset", 0L);

        String findPlan = plan(CampaignSearchRepository.FIND_SQL, params);
        String countPlan = plan(CampaignSearchRepository.COUNT_SQL, params);

        assertThat(findPlan).contains("idx_campaigns_pickup_location_gist");
        assertThat(countPlan).contains("idx_campaigns_pickup_location_gist");
    }

    // --- helpers ---

    private String plan(String sql, Map<String, Object> params) {
        return String.join("\n", namedJdbc.queryForList("EXPLAIN " + sql, params, String.class));
    }

    private ResultActions search(String... extraParams) throws Exception {
        return mockMvc.perform(nearby(extraParams));
    }

    /** Search around C with the given extra parameters (name, value, ...); later values override. */
    private static MockHttpServletRequestBuilder nearby(String... extraParams) {
        MockHttpServletRequestBuilder request = get(NEARBY);
        Map<String, String> params = new LinkedHashMap<>();
        params.put("lat", String.valueOf(LAT));
        params.put("lng", String.valueOf(LNG));
        params.put("radiusKm", "5");
        for (int i = 0; i < extraParams.length; i += 2) {
            params.put(extraParams[i], extraParams[i + 1]);
        }
        params.forEach(request::param);
        return request;
    }

    private static ResultActions expectValidationError(ResultActions result, String... fields) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        for (String field : fields) {
            result.andExpect(jsonPath("$.errors[*].field").value(hasItem(field)));
        }
        return result;
    }

    /** Matches the list of campaign ids in exactly this order. */
    private static Matcher<Iterable<? extends String>> ids(UUID... ids) {
        return contains(Arrays.stream(ids).map(UUID::toString).toArray(String[]::new));
    }

    private static double north(double metres) {
        return LAT + metres / M_PER_DEG_LAT;
    }

    private static double east(double metres) {
        return LNG + metres / M_PER_DEG_LNG;
    }

    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, display_name) VALUES (?, ?, ?, ?)",
                id, "org-" + id + "@example.com", "x", "Organizator");
        return id;
    }

    private UUID imageIdOf(UUID campaignId) {
        return jdbc.queryForObject("SELECT image_id FROM campaigns WHERE id = ?", UUID.class, campaignId);
    }

    private void insertTier(UUID campaignId, int minParticipants, String unitPrice) {
        jdbc.update("INSERT INTO price_tiers (id, campaign_id, min_participants, unit_price) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), campaignId, minParticipants, new BigDecimal(unitPrice));
    }

    /** A campaign with its own photo (one photo per campaign, D39). */
    private UUID insert(CampaignRow row) {
        UUID id = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        jdbc.update("INSERT INTO images (id, owner_id) VALUES (?, ?)", imageId, organizerId);
        jdbc.update("""
                INSERT INTO campaigns (id, organizer_id, title, category, image_id, base_price, min_participants,
                    max_participants, participant_count, deadline, pickup_address, pickup_location, pickup_time,
                    status, created_at)
                VALUES (?, ?, ?, ?, ?, 100.00, 10, 30, ?, ?, 'ul. Testowa 1, Kraków',
                    CAST(ST_SetSRID(ST_MakePoint(?, ?), 4326) AS geography), ?, ?, ?)""",
                id, organizerId, row.title, row.category, imageId, row.participants,
                Timestamp.from(NOW.plus(row.deadlineInDays, ChronoUnit.DAYS)),
                row.lng, row.lat,
                Timestamp.from(NOW.plus(row.deadlineInDays + 2, ChronoUnit.DAYS)),
                row.status,
                Timestamp.from(NOW.minus(row.createdDaysAgo, ChronoUnit.DAYS)));
        return id;
    }

    private static CampaignRow campaign(String title, String category, double lat, double lng) {
        return new CampaignRow(title, category, lat, lng);
    }

    /** Campaign row to insert; the price of a campaign without own tiers is the base price 100.00. */
    private static final class CampaignRow {
        private final String title;
        private final String category;
        private final double lat;
        private final double lng;
        private int participants;
        private int deadlineInDays = 7;
        private int createdDaysAgo = 10;
        private String status = "OPEN";

        private CampaignRow(String title, String category, double lat, double lng) {
            this.title = title;
            this.category = category;
            this.lat = lat;
            this.lng = lng;
        }

        CampaignRow participants(int count) {
            this.participants = count;
            return this;
        }

        CampaignRow deadlineInDays(int days) {
            this.deadlineInDays = days;
            return this;
        }

        CampaignRow createdDaysAgo(int days) {
            this.createdDaysAgo = days;
            return this;
        }

        CampaignRow status(String status) {
            this.status = status;
            return this;
        }
    }
}
