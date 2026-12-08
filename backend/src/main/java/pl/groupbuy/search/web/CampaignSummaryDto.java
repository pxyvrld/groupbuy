package pl.groupbuy.search.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.campaign.web.PickupDto;
import pl.groupbuy.search.persistence.CampaignSummary;

/**
 * Campaign on the search list and map (docs/api.md).
 *
 * @param currentUnitPrice price by the tiers reached (D15)
 * @param distanceKm       distance from the search point, not rounded; {@code null} outside the radius search
 */
public record CampaignSummaryDto(
        UUID id,
        String title,
        Category category,
        String imageUrl,
        BigDecimal currentUnitPrice,
        int participantCount,
        int minParticipants,
        int maxParticipants,
        Instant deadline,
        PickupDto pickup,
        Double distanceKm,
        CampaignStatus status) {

    public static CampaignSummaryDto of(CampaignSummary row, BigDecimal currentUnitPrice) {
        return new CampaignSummaryDto(
                row.getId(),
                row.getTitle(),
                row.getCategory(),
                row.getImageUrl(),
                currentUnitPrice,
                row.getParticipantCount(),
                row.getMinParticipants(),
                row.getMaxParticipants(),
                row.getDeadline(),
                new PickupDto(row.getPickupLat(), row.getPickupLng(), row.getPickupAddress()),
                row.getDistanceM() / 1000.0,
                row.getStatus());
    }

    /** Summary of a campaign without a search point ({@code distanceKm} = {@code null}), as in "my campaigns". */
    public static CampaignSummaryDto of(Campaign campaign, BigDecimal currentUnitPrice) {
        return new CampaignSummaryDto(
                campaign.getId(),
                campaign.getTitle(),
                campaign.getCategory(),
                campaign.getImageUrl(),
                currentUnitPrice,
                campaign.getParticipantCount(),
                campaign.getMinParticipants(),
                campaign.getMaxParticipants(),
                campaign.getDeadline(),
                PickupDto.of(campaign.getPickupLocation(), campaign.getPickupAddress()),
                null,
                campaign.getStatus());
    }
}
