package pl.groupbuy.campaign.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.hibernate.validator.constraints.URL;

import pl.groupbuy.campaign.persistence.CampaignData;
import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.common.persistence.GeoPoints;

/**
 * Body of {@code POST /api/campaigns} and {@code PUT /api/campaigns/{id}} (rules in docs/api.md).
 * Field rules are annotations; rules between fields are checked by {@link ValidCampaignRequest}.
 *
 * @param version required only when editing ({@link OnUpdate}), ignored when creating
 */
@ValidCampaignRequest
public record CampaignRequest(
        @NotBlank @Size(max = 150) String title,
        @Size(max = 5000) String description,
        @NotNull Category category,
        @Size(max = 500) @URL(regexp = "^(?i)https?://.*", message = "musi być adresem URL http lub https")
        String imageUrl,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2) BigDecimal basePrice,
        @NotNull @Min(1) Integer minParticipants,
        @NotNull @Min(1) Integer maxParticipants,
        @NotNull @Size(min = 1, max = MAX_TIERS) List<@NotNull @Valid PriceTierRequest> priceTiers,
        @NotNull Instant deadline,
        @NotNull Instant pickupTime,
        @NotNull @Valid PickupRequest pickup,
        @NotNull(groups = OnUpdate.class) @PositiveOrZero Long version) {

    /** Upper limit of price tiers in one campaign (D31). */
    public static final int MAX_TIERS = 10;

    /** Validation group of the edit request: {@code version} is required. */
    public interface OnUpdate {
    }

    public record PriceTierRequest(
            @NotNull @Min(1) Integer minParticipants,
            @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2)
            BigDecimal unitPrice) {
    }

    public record PickupRequest(
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
            @NotBlank @Size(max = 255) String address) {
    }

    /** Domain data of a validated request; texts trimmed, empty optional texts become {@code null}. */
    CampaignData toData() {
        return new CampaignData(
                title.strip(),
                blankToNull(description),
                category,
                blankToNull(imageUrl),
                basePrice,
                minParticipants,
                maxParticipants,
                deadline,
                pickup.address().strip(),
                GeoPoints.of(pickup.lat(), pickup.lng()),
                pickupTime,
                priceTiers.stream()
                        .map(tier -> new CampaignData.Tier(tier.minParticipants(), tier.unitPrice()))
                        .toList());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
