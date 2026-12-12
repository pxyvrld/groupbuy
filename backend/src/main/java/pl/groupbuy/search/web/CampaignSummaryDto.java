package pl.groupbuy.search.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.campaign.persistence.PriceTier;
import pl.groupbuy.campaign.web.NextTierDto;
import pl.groupbuy.campaign.web.PickupDto;
import pl.groupbuy.campaign.web.PriceTierDto;
import pl.groupbuy.image.web.ImageDto;
import pl.groupbuy.search.persistence.CampaignSummary;

/**
 * Campaign on the search list and map (docs/api.md). Carries the tiers, the next tier and the
 * pickup time, so that a card shows the price thresholds without fetching the details (D33).
 *
 * @param image            the uploaded photo with the paths of both versions; {@code null} without one (D39)
 * @param currentUnitPrice price by the tiers reached (D15)
 * @param priceTiers       tiers ascending by {@code minParticipants}
 * @param nextTier         the next tier not reached yet; {@code null} when the last tier is reached
 * @param distanceKm       distance from the search point, not rounded; {@code null} outside the radius search
 * @param createdAt        when the organizer created the campaign (the "Nowa" badge, D37)
 */
public record CampaignSummaryDto(
        UUID id,
        String title,
        Category category,
        ImageDto image,
        BigDecimal basePrice,
        BigDecimal currentUnitPrice,
        List<PriceTierDto> priceTiers,
        NextTierDto nextTier,
        int participantCount,
        int minParticipants,
        int maxParticipants,
        Instant deadline,
        Instant pickupTime,
        PickupDto pickup,
        Double distanceKm,
        CampaignStatus status,
        Instant createdAt) {

    /**
     * Summary of a search row.
     *
     * @param tiers the campaign's tiers in any order, loaded for the whole page in one query (D15)
     */
    public static CampaignSummaryDto of(CampaignSummary row, Collection<PriceTier> tiers) {
        int participants = row.getParticipantCount();
        return new CampaignSummaryDto(
                row.getId(),
                row.getTitle(),
                row.getCategory(),
                ImageDto.of(row.getImageId()),
                row.getBasePrice(),
                Campaign.unitPriceFor(row.getBasePrice(), tiers, participants),
                tierDtos(tiers),
                nextTierDto(tiers, participants),
                participants,
                row.getMinParticipants(),
                row.getMaxParticipants(),
                row.getDeadline(),
                row.getPickupTime(),
                new PickupDto(row.getPickupLat(), row.getPickupLng(), row.getPickupAddress()),
                row.getDistanceM() / 1000.0,
                row.getStatus(),
                row.getCreatedAt());
    }

    /**
     * Summary of a campaign without a search point ({@code distanceKm} = {@code null}), as in "my campaigns".
     *
     * @param tiers the campaign's tiers in any order, loaded for the whole page in one query (D15)
     */
    public static CampaignSummaryDto of(Campaign campaign, Collection<PriceTier> tiers) {
        int participants = campaign.getParticipantCount();
        return new CampaignSummaryDto(
                campaign.getId(),
                campaign.getTitle(),
                campaign.getCategory(),
                ImageDto.of(campaign.getImageId()),
                campaign.getBasePrice(),
                Campaign.unitPriceFor(campaign.getBasePrice(), tiers, participants),
                tierDtos(tiers),
                nextTierDto(tiers, participants),
                participants,
                campaign.getMinParticipants(),
                campaign.getMaxParticipants(),
                campaign.getDeadline(),
                campaign.getPickupTime(),
                PickupDto.of(campaign.getPickupLocation(), campaign.getPickupAddress()),
                null,
                campaign.getStatus(),
                campaign.getCreatedAt());
    }

    private static List<PriceTierDto> tierDtos(Collection<PriceTier> tiers) {
        return tiers.stream()
                .sorted(Comparator.comparingInt(PriceTier::getMinParticipants))
                .map(PriceTierDto::of)
                .toList();
    }

    private static NextTierDto nextTierDto(Collection<PriceTier> tiers, int participants) {
        return Campaign.nextTierFor(tiers, participants)
                .map(tier -> NextTierDto.of(tier, participants))
                .orElse(null);
    }
}
