package pl.groupbuy.participation.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * {@code GET /api/me/savings} (D38): only ACTIVE and PICKED_UP participations in CLOSED and
 * COMPLETED campaigns count, each with the base price minus the final price. Campaigns of
 * {@link ParticipationItSupport#createCampaign}: base price 42, tiers from {@code min} (36) and from
 * {@code max} (32).
 */
class MySavingsIT extends ParticipationItSupport {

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

    @Test
    void sumsFinalPricesOfFinishedCampaignsOnly() throws Exception {
        Caller organizer = caller("Pasieka");
        Caller jan = caller("Jan");
        Caller ewa = caller("Ewa");

        // Closed at the first tier: 42 - 36 = 6.
        UUID closed = createCampaign(organizer, 1, 10);
        joined(jan, closed);
        setStatus(closed, "CLOSED");

        // Completed at the last tier, picked up: 42 - 32 = 10.
        UUID completed = createCampaign(organizer, 1, 2);
        UUID janInCompleted = joined(jan, completed);
        joined(ewa, completed);
        setStatus(completed, "CLOSED");
        pickedUp(organizer, completed, janInCompleted).andExpect(status().isOk());
        complete(organizer, completed).andExpect(status().isOk());

        // Closed below the first tier (minimum 1, first tier from 3): counted, saved 0.
        UUID belowTier = createCampaign(organizer, 3, 10);
        jdbc.update("UPDATE campaigns SET min_participants = 1 WHERE id = ?", belowTier);
        joined(jan, belowTier);
        setStatus(belowTier, "CLOSED");

        // Resigned before closing: left out.
        UUID resigned = createCampaign(organizer, 1, 10);
        joined(jan, resigned);
        leave(jan, resigned).andExpect(status().isNoContent());
        joined(ewa, resigned);
        setStatus(resigned, "CLOSED");

        // Cancelled campaign: nothing was bought, left out.
        UUID cancelled = createCampaign(organizer, 1, 10);
        joined(jan, cancelled);
        cancel(organizer, cancelled).andExpect(status().isOk());

        // Still collecting: the price is not final, left out.
        UUID open = createCampaign(organizer, 1, 10);
        joined(jan, open);

        mockMvc.perform(withToken(get("/api/me/savings"), jan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSaved").value(16.0))
                .andExpect(jsonPath("$.campaignsCount").value(3));

        // Ewa: the completed campaign (10) and the closed one she joined after Jan left (6).
        mockMvc.perform(withToken(get("/api/me/savings"), ewa))
                .andExpect(jsonPath("$.totalSaved").value(16.0))
                .andExpect(jsonPath("$.campaignsCount").value(2));
    }

    @Test
    void zeroWithoutParticipations() throws Exception {
        Caller jan = caller("Jan");

        mockMvc.perform(withToken(get("/api/me/savings"), jan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSaved").value(0.0))
                .andExpect(jsonPath("$.campaignsCount").value(0));
    }

    @Test
    void requiresToken() throws Exception {
        mockMvc.perform(get("/api/me/savings")).andExpect(status().isUnauthorized());
    }
}
