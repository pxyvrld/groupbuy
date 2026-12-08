package pl.groupbuy.participation.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.web.PickupDto;
import pl.groupbuy.participation.persistence.Participation;
import pl.groupbuy.participation.persistence.ParticipationStatus;

/**
 * Participation with its campaign (docs/api.md): the result of joining and an item of "my
 * participations". {@code campaignStatus} shows a cancelled campaign whatever the participation's
 * status is (D32).
 *
 * @param joinedAt         after reactivation the time of joining again (D06)
 * @param currentUnitPrice price by the tiers reached (D15)
 * @param participantCount the campaign's ACTIVE and PICKED_UP participations after the operation (D23)
 */
public record ParticipationDto(
        UUID id,
        ParticipationStatus status,
        Instant joinedAt,
        UUID campaignId,
        String campaignTitle,
        CampaignStatus campaignStatus,
        BigDecimal currentUnitPrice,
        int participantCount,
        int maxParticipants,
        Instant deadline,
        Instant pickupTime,
        PickupDto pickup) {

    public static ParticipationDto of(Participation participation, BigDecimal currentUnitPrice) {
        Campaign campaign = participation.getCampaign();
        return new ParticipationDto(
                participation.getId(),
                participation.getStatus(),
                participation.getJoinedAt(),
                campaign.getId(),
                campaign.getTitle(),
                campaign.getStatus(),
                currentUnitPrice,
                campaign.getParticipantCount(),
                campaign.getMaxParticipants(),
                campaign.getDeadline(),
                campaign.getPickupTime(),
                PickupDto.of(campaign.getPickupLocation(), campaign.getPickupAddress()));
    }
}
