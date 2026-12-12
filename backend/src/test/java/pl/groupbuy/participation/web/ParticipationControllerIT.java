package pl.groupbuy.participation.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

/**
 * Joining, leaving, pick-up, completion and the "my" lists through the API (UC07–UC09, UC14,
 * UC15, UC17). Every scenario ends with the check of D23: {@code participant_count} equals the
 * number of ACTIVE and PICKED_UP participations.
 */
class ParticipationControllerIT extends ParticipationItSupport {

    private final List<Caller> callers = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        deleteUsers(callers);
        callers.clear();
    }

    private Caller caller(String displayName) {
        Caller caller = newCaller(displayName);
        callers.add(caller);
        return caller;
    }

    // --- POST /api/campaigns/{id}/participations ---

    @Test
    void joinReturnsParticipationWithCampaignAndPrice() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        UUID id = createCampaign(organizer, 2, 10);

        join(jan, id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.joinedAt").isString())
                .andExpect(jsonPath("$.campaignId").value(id.toString()))
                .andExpect(jsonPath("$.campaignTitle").value("Miód wielokwiatowy"))
                .andExpect(jsonPath("$.campaignStatus").value("OPEN"))
                .andExpect(jsonPath("$.currentUnitPrice").value(42.0))
                .andExpect(jsonPath("$.participantCount").value(1))
                .andExpect(jsonPath("$.maxParticipants").value(10))
                .andExpect(jsonPath("$.deadline").isString())
                .andExpect(jsonPath("$.pickupTime").isString())
                .andExpect(jsonPath("$.pickup.lat").value(LAT))
                .andExpect(jsonPath("$.pickup.lng").value(LNG))
                .andExpect(jsonPath("$.pickup.address").value("ul. Królewska 57, Kraków"));

        assertParticipantCountConsistent(id);
    }

    @Test
    void joinReachingMinimumChangesStatusAndPrice() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID id = createCampaign(organizer, 2, 10);
        joined(caller("Jan"), id);

        join(caller("Ewa"), id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.campaignStatus").value("THRESHOLD_REACHED"))
                .andExpect(jsonPath("$.currentUnitPrice").value(36.0))
                .andExpect(jsonPath("$.participantCount").value(2));

        mockMvc.perform(get("/api/campaigns/{id}", id))
                .andExpect(jsonPath("$.status").value("THRESHOLD_REACHED"))
                .andExpect(jsonPath("$.participantCount").value(2));
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinTwiceGivesAlreadyJoined() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 2, 10);
        joined(jan, id);

        expectConflict(join(jan, id), "ALREADY_JOINED");

        assertThat(participantCount(id)).isEqualTo(1);
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinFullCampaignGivesCampaignFull() throws Exception {
        UUID id = createCampaign(caller("Pasieka"), 1, 2);
        joined(caller("Jan"), id);
        joined(caller("Ewa"), id);

        expectConflict(join(caller("Adam"), id), "CAMPAIGN_FULL");

        assertThat(participantCount(id)).isEqualTo(2);
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinAfterDeadlineGivesDeadlinePassed() throws Exception {
        UUID id = createCampaign(caller("Pasieka"), 2, 10);
        expireDeadline(id);

        expectConflict(join(caller("Jan"), id), "DEADLINE_PASSED");

        assertThat(participantCount(id)).isZero();
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinClosedCampaignGivesCampaignNotActive() throws Exception {
        UUID id = createCampaign(caller("Pasieka"), 2, 10);
        setStatus(id, "CLOSED");

        expectConflict(join(caller("Jan"), id), "CAMPAIGN_NOT_ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinAgainAfterLeavingReactivatesSameRecord() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 2, 10);
        UUID first = joined(jan, id);
        Instant firstJoinedAt = joinedAt(first);
        leave(jan, id).andExpect(status().isNoContent());
        assertParticipantCountConsistent(id);

        String body = join(jan, id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.participantCount").value(1))
                .andReturn().getResponse().getContentAsString();

        assertThat(UUID.fromString(JsonPath.read(body, "$.id"))).isEqualTo(first);
        assertThat(Instant.parse(JsonPath.read(body, "$.joinedAt"))).isAfter(firstJoinedAt).isEqualTo(joinedAt(first));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations WHERE campaign_id = ?", Integer.class, id))
                .isEqualTo(1);
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinCancelledCampaignAgainGivesCampaignNotActive() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        UUID id = createCampaign(organizer, 2, 10);
        joined(jan, id);
        leave(jan, id).andExpect(status().isNoContent());
        cancel(organizer, id).andExpect(status().isOk());

        expectConflict(join(jan, id), "CAMPAIGN_NOT_ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void joinUnknownCampaignGivesNotFound() throws Exception {
        join(caller("Jan"), UUID.randomUUID()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void joinAsGuestGivesUnauthorized() throws Exception {
        UUID id = createCampaign(caller("Pasieka"), 2, 10);

        mockMvc.perform(post("/api/campaigns/{id}/participations", id)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // --- DELETE /api/campaigns/{id}/participations/me ---

    @Test
    void leaveBelowMinimumReturnsToOpen() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 2, 10);
        joined(jan, id);
        joined(caller("Ewa"), id);
        assertThat(campaignStatus(id)).isEqualTo("THRESHOLD_REACHED");

        leave(jan, id).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(campaignStatus(id)).isEqualTo("OPEN");
        assertThat(participantCount(id)).isEqualTo(1);
        mockMvc.perform(withToken(get("/api/campaigns/{id}", id), jan))
                .andExpect(jsonPath("$.myParticipationStatus").value("CANCELLED"));
        assertParticipantCountConsistent(id);
    }

    @Test
    void leaveAfterDeadlineGivesDeadlinePassed() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 2, 10);
        joined(jan, id);
        expireDeadline(id);

        expectConflict(leave(jan, id), "DEADLINE_PASSED");

        assertThat(participationStatus(id, jan)).isEqualTo("ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void leaveClosedCampaignGivesCampaignNotActive() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 1, 10);
        joined(jan, id);
        setStatus(id, "CLOSED");

        expectConflict(leave(jan, id), "CAMPAIGN_NOT_ACTIVE");

        assertThat(participationStatus(id, jan)).isEqualTo("ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void leaveWithoutParticipationGivesNotParticipating() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 2, 10);

        expectConflict(leave(jan, id), "NOT_PARTICIPATING");

        joined(jan, id);
        leave(jan, id).andExpect(status().isNoContent());
        expectConflict(leave(jan, id), "NOT_PARTICIPATING");
        assertParticipantCountConsistent(id);
    }

    @Test
    void leaveAsGuestGivesUnauthorized() throws Exception {
        UUID id = createCampaign(caller("Pasieka"), 2, 10);

        mockMvc.perform(delete("/api/campaigns/{id}/participations/me", id)).andExpect(status().isUnauthorized());
    }

    // --- cancelling the campaign (D32) ---

    @Test
    void cancellingCampaignKeepsParticipations() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        UUID id = createCampaign(organizer, 2, 10);
        joined(jan, id);

        cancel(organizer, id).andExpect(status().isOk());

        assertThat(participationStatus(id, jan)).isEqualTo("ACTIVE");
        assertThat(participantCount(id)).isEqualTo(1);
        mockMvc.perform(withToken(get("/api/me/participations"), jan))
                .andExpect(jsonPath("$.content[0].campaignId").value(id.toString()))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].campaignStatus").value("CANCELLED"));
        assertParticipantCountConsistent(id);
    }

    // --- POST /api/campaigns/{id}/participations/{pid}/picked-up ---

    @Test
    void organizerMarksPickUpInClosedCampaign() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        UUID id = createCampaign(organizer, 1, 10);
        UUID pid = joined(jan, id);
        setStatus(id, "CLOSED");

        pickedUp(organizer, id, pid).andExpect(status().isOk())
                .andExpect(jsonPath("$.participationId").value(pid.toString()))
                .andExpect(jsonPath("$.userId").value(jan.id().toString()))
                .andExpect(jsonPath("$.displayName").value("Jan"))
                .andExpect(jsonPath("$.status").value("PICKED_UP"))
                .andExpect(jsonPath("$.joinedAt").isString());

        assertThat(participantCount(id)).isEqualTo(1);
        assertParticipantCountConsistent(id);
    }

    @Test
    void pickUpTwiceGivesParticipationNotActive() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID id = createCampaign(organizer, 1, 10);
        UUID pid = joined(caller("Jan"), id);
        setStatus(id, "CLOSED");
        pickedUp(organizer, id, pid).andExpect(status().isOk());

        expectConflict(pickedUp(organizer, id, pid), "PARTICIPATION_NOT_ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void pickUpOfCancelledParticipationGivesParticipationNotActive() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        UUID id = createCampaign(organizer, 1, 10);
        UUID pid = joined(jan, id);
        leave(jan, id).andExpect(status().isNoContent());
        joined(caller("Ewa"), id);
        setStatus(id, "CLOSED");

        expectConflict(pickedUp(organizer, id, pid), "PARTICIPATION_NOT_ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void pickUpOutsideClosedGivesCampaignNotClosed() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID id = createCampaign(organizer, 1, 10);
        UUID pid = joined(caller("Jan"), id);

        expectConflict(pickedUp(organizer, id, pid), "CAMPAIGN_NOT_CLOSED");

        setStatus(id, "COMPLETED");
        expectConflict(pickedUp(organizer, id, pid), "CAMPAIGN_NOT_CLOSED");
        assertParticipantCountConsistent(id);
    }

    @Test
    void pickUpOnlyByOrganizer() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        UUID id = createCampaign(organizer, 1, 10);
        UUID pid = joined(jan, id);
        setStatus(id, "CLOSED");

        pickedUp(jan, id, pid).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        pickedUp(caller("Obcy"), id, pid).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/campaigns/{id}/participations/{pid}/picked-up", id, pid))
                .andExpect(status().isUnauthorized());

        assertThat(participationStatus(id, jan)).isEqualTo("ACTIVE");
        assertParticipantCountConsistent(id);
    }

    @Test
    void pickUpOfParticipationFromOtherCampaignGivesNotFound() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID id = createCampaign(organizer, 1, 10);
        UUID other = createCampaign(caller("Inny"), 1, 10);
        UUID foreignPid = joined(caller("Jan"), other);
        setStatus(id, "CLOSED");

        pickedUp(organizer, id, foreignPid).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        pickedUp(organizer, UUID.randomUUID(), foreignPid).andExpect(status().isNotFound());
    }

    // --- GET /api/campaigns/{id}/participants ---

    @Test
    void participantsListedForOrganizerWithoutCancelled() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        Caller ewa = caller("Ewa");
        Caller adam = caller("Adam");
        UUID id = createCampaign(organizer, 1, 10);
        joined(jan, id);
        joined(ewa, id);
        joined(adam, id);
        leave(ewa, id).andExpect(status().isNoContent());

        participants(organizer, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].displayName", contains("Jan", "Adam")))
                .andExpect(jsonPath("$[*].status", contains("ACTIVE", "ACTIVE")))
                .andExpect(jsonPath("$[0].userId").value(jan.id().toString()))
                .andExpect(jsonPath("$[0].participationId").isString())
                .andExpect(jsonPath("$[0].joinedAt").isString());
        assertParticipantCountConsistent(id);
    }

    @Test
    void participantsOnlyForOrganizer() throws Exception {
        Caller jan = caller("Jan");
        UUID id = createCampaign(caller("Pasieka"), 1, 10);
        joined(jan, id);

        participants(jan, id).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/campaigns/{id}/participants", id)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        participants(jan, UUID.randomUUID()).andExpect(status().isNotFound());
    }

    // --- POST /api/campaigns/{id}/complete ---

    @Test
    void completeFromClosed() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID id = createCampaign(organizer, 1, 10);
        UUID pid = joined(caller("Jan"), id);
        joined(caller("Ewa"), id);
        setStatus(id, "CLOSED");
        pickedUp(organizer, id, pid).andExpect(status().isOk());

        complete(organizer, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.participantCount").value(2));

        assertThat(campaignStatus(id)).isEqualTo("COMPLETED");
        assertParticipantCountConsistent(id);
    }

    @Test
    void completeOutsideClosedGivesCampaignNotClosed() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID id = createCampaign(organizer, 1, 10);
        joined(caller("Jan"), id);

        for (String state : List.of("THRESHOLD_REACHED", "OPEN", "COMPLETED", "CANCELLED")) {
            setStatus(id, state);
            expectConflict(complete(organizer, id), "CAMPAIGN_NOT_CLOSED");
            assertThat(campaignStatus(id)).isEqualTo(state);
        }
        assertParticipantCountConsistent(id);
    }

    @Test
    void completeOnlyByOrganizer() throws Exception {
        UUID id = createCampaign(caller("Pasieka"), 1, 10);
        setStatus(id, "CLOSED");

        complete(caller("Jan"), id).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/campaigns/{id}/complete", id)).andExpect(status().isUnauthorized());
        complete(caller("Jan"), UUID.randomUUID()).andExpect(status().isNotFound());

        assertThat(campaignStatus(id)).isEqualTo("CLOSED");
    }

    // --- GET /api/me/participations, GET /api/me/campaigns ---

    @Test
    void myParticipationsInEveryStatusNewestFirst() throws Exception {
        Caller jan = caller("Jan");
        Caller organizer = caller("Pasieka");
        UUID left = createCampaign(organizer, 1, 10);
        UUID active = createCampaign(organizer, 1, 10);
        joined(jan, left);
        leave(jan, left).andExpect(status().isNoContent());
        joined(jan, active);

        mockMvc.perform(withToken(get("/api/me/participations"), jan)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content[*].campaignId", contains(active.toString(), left.toString())))
                .andExpect(jsonPath("$.content[*].status", contains("ACTIVE", "CANCELLED")))
                .andExpect(jsonPath("$.content[0].currentUnitPrice").value(36.0))
                .andExpect(jsonPath("$.content[1].currentUnitPrice").value(42.0));

        mockMvc.perform(withToken(get("/api/me/participations").param("size", "1").param("page", "1"), jan))
                .andExpect(jsonPath("$.content[*].campaignId", contains(left.toString())))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void myCampaignsInEveryStatusWithoutDistance() throws Exception {
        Caller organizer = caller("Pasieka");
        UUID open = createCampaign(organizer, 1, 10);
        UUID cancelled = createCampaign(organizer, 1, 10);
        cancel(organizer, cancelled).andExpect(status().isOk());
        createCampaign(caller("Inny"), 1, 10);

        mockMvc.perform(withToken(get("/api/me/campaigns"), organizer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(open.toString(), cancelled.toString())))
                .andExpect(jsonPath("$.content[*].status", containsInAnyOrder("OPEN", "CANCELLED")))
                .andExpect(jsonPath("$.content[0].distanceKm").isEmpty())
                .andExpect(jsonPath("$.content[0].currentUnitPrice").value(42.0))
                .andExpect(jsonPath("$.content[0].basePrice").value(42.0))
                .andExpect(jsonPath("$.content[0].priceTiers[*].minParticipants", contains(1, 10)))
                .andExpect(jsonPath("$.content[0].nextTier.participantsNeeded").value(1))
                .andExpect(jsonPath("$.content[0].pickupTime").isNotEmpty())
                .andExpect(jsonPath("$.content[0].createdAt").isString())
                .andExpect(jsonPath("$.content[0].pickup.lat").value(LAT));
    }

    @Test
    void myListsRequireTokenAndValidPaging() throws Exception {
        Caller jan = caller("Jan");

        mockMvc.perform(get("/api/me/participations")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me/campaigns")).andExpect(status().isUnauthorized());
        for (String path : List.of("/api/me/participations", "/api/me/campaigns")) {
            mockMvc.perform(withToken(get(path).param("size", "51").param("page", "-1"), jan))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("size", "page")));
        }
    }

    private Instant joinedAt(UUID participationId) {
        return jdbc.queryForObject("SELECT joined_at FROM participations WHERE id = ?", java.sql.Timestamp.class,
                participationId).toInstant();
    }

    private String participationStatus(UUID campaignId, Caller caller) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT status FROM participations WHERE campaign_id = ? AND user_id = ?", campaignId, caller.id());
        return (String) row.get("status");
    }
}
