package pl.groupbuy.search.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import pl.groupbuy.campaign.persistence.Category;

/**
 * Query parameters of {@code GET /api/campaigns/nearby} without paging (rules in docs/api.md, D27).
 *
 * @param q    phrase in the title; optional
 * @param sort {@link SortKey#DISTANCE} when not given
 */
public record NearbyQuery(
        @NotNull(message = REQUIRED) @DecimalMin("-90") @DecimalMax("90") Double lat,
        @NotNull(message = REQUIRED) @DecimalMin("-180") @DecimalMax("180") Double lng,
        @NotNull(message = REQUIRED) @DecimalMin("0.5") @DecimalMax("50") Double radiusKm,
        String q,
        Category category,
        SortKey sort) {

    /** Same message as for a missing {@code @RequestParam}. */
    static final String REQUIRED = "Parametr jest wymagany.";

    public NearbyQuery {
        if (sort == null) {
            sort = SortKey.DISTANCE;
        }
    }
}
