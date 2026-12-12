package pl.groupbuy.campaign.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.image.web.ImageDto;
import pl.groupbuy.participation.persistence.ParticipationStatus;

/**
 * Campaign details (docs/api.md): the fields of the campaign summary without {@code distanceKm},
 * plus the details and the caller's context (D25).
 *
 * @param image                the uploaded photo with the paths of both versions; {@code null} without one (D39)
 * @param nextTier             the next tier not reached yet; {@code null} when the last tier is reached
 * @param myParticipationStatus the caller's participation; {@code null} for a guest and a user without one
 * @param isOrganizer          whether the caller is the organizer; {@code false} for a guest
 * @param isEditable           whether the caller may edit the campaign now: the organizer of an editable
 *                             campaign (D16); {@code false} for a guest and other users
 */
public record CampaignDetailsDto(
        UUID id,
        String title,
        Category category,
        ImageDto image,
        BigDecimal currentUnitPrice,
        int participantCount,
        int minParticipants,
        int maxParticipants,
        Instant deadline,
        PickupDto pickup,
        CampaignStatus status,
        String description,
        BigDecimal basePrice,
        List<PriceTierDto> priceTiers,
        NextTierDto nextTier,
        Instant pickupTime,
        OrganizerDto organizer,
        Instant createdAt,
        long version,
        ParticipationStatus myParticipationStatus,
        @JsonProperty("isOrganizer") boolean isOrganizer,
        @JsonProperty("isEditable") boolean isEditable) {

    public static CampaignDetailsDto of(Campaign campaign, ParticipationStatus myParticipationStatus,
            boolean isOrganizer, boolean isEditable) {
        User organizer = campaign.getOrganizer();
        NextTierDto nextTier = campaign.nextTier()
                .map(tier -> NextTierDto.of(tier, campaign.getParticipantCount()))
                .orElse(null);
        return new CampaignDetailsDto(
                campaign.getId(),
                campaign.getTitle(),
                campaign.getCategory(),
                ImageDto.of(campaign.getImageId()),
                campaign.currentUnitPrice(),
                campaign.getParticipantCount(),
                campaign.getMinParticipants(),
                campaign.getMaxParticipants(),
                campaign.getDeadline(),
                PickupDto.of(campaign.getPickupLocation(), campaign.getPickupAddress()),
                campaign.getStatus(),
                campaign.getDescription(),
                campaign.getBasePrice(),
                campaign.getPriceTiers().stream()
                        .map(PriceTierDto::of)
                        .toList(),
                nextTier,
                campaign.getPickupTime(),
                new OrganizerDto(organizer.getId(), organizer.getDisplayName()),
                campaign.getCreatedAt(),
                campaign.getVersion(),
                myParticipationStatus,
                isOrganizer,
                isEditable);
    }
}
