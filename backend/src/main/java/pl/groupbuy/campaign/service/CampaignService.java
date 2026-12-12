package pl.groupbuy.campaign.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignData;
import pl.groupbuy.campaign.persistence.CampaignRepository;
import pl.groupbuy.campaign.persistence.CampaignRuleException;
import pl.groupbuy.campaign.web.CampaignDetailsDto;
import pl.groupbuy.image.service.ImageNotUsableException;
import pl.groupbuy.image.service.ImageService;
import pl.groupbuy.participation.persistence.Participation;
import pl.groupbuy.participation.persistence.ParticipationRepository;
import pl.groupbuy.participation.persistence.ParticipationStatus;

/**
 * Campaign operations of the organizer and campaign details (diagram 03b). Domain rules are in
 * {@link Campaign} (D07); this service handles transactions, lookups and authorization.
 */
@Service
public class CampaignService {

    private final CampaignRepository campaigns;
    private final ParticipationRepository participations;
    private final AuthService authService;
    private final ImageService imageService;
    private final EntityManager entityManager;
    private final Clock clock;

    public CampaignService(CampaignRepository campaigns, ParticipationRepository participations,
            AuthService authService, ImageService imageService, EntityManager entityManager, Clock clock) {
        this.campaigns = campaigns;
        this.participations = participations;
        this.authService = authService;
        this.imageService = imageService;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    /**
     * Details with the caller's context (D25).
     *
     * @param viewerId the caller; {@code null} for a guest
     * @throws CampaignNotFoundException if the campaign does not exist
     */
    @Transactional(readOnly = true)
    public CampaignDetailsDto getDetails(UUID id, UUID viewerId) {
        Campaign campaign = campaigns.findDetailsById(id).orElseThrow(CampaignNotFoundException::new);
        ParticipationStatus myStatus = viewerId == null ? null
                : participations.findByCampaignIdAndUserId(id, viewerId).map(Participation::getStatus).orElse(null);
        boolean organizer = campaign.isOrganizedBy(viewerId);
        // Only the organizer may edit (D16); the flag tells the frontend whether to offer "Edytuj".
        return CampaignDetailsDto.of(campaign, myStatus, organizer, organizer && campaign.isEditable());
    }

    /**
     * Creates a campaign in state OPEN (UC10); the caller becomes its organizer.
     *
     * @throws ImageNotUsableException if the caller may not use the photo (D39)
     */
    @Transactional
    public Campaign create(CampaignData data, UUID organizerId) {
        requireUsableImage(data, organizerId, null);
        User organizer = authService.getUser(organizerId);
        // Microseconds: the precision of timestamptz, so the response matches what is stored.
        Campaign campaign = new Campaign(organizer, data, clock.instant().truncatedTo(ChronoUnit.MICROS));
        return campaigns.save(campaign);
    }

    /**
     * Edits a campaign (UC12). Editability is checked before the version: a campaign that is not
     * editable stays so after reloading, so a version conflict would only mislead the client.
     * Every successful edit increments {@code version} by exactly one.
     *
     * @param expectedVersion the {@code version} the organizer's form is based on (D05)
     * @throws ImageNotUsableException           if the caller may not use the photo (D39); checked
     *                                           first, with the other validation of the request
     * @throws CampaignNotFoundException         if the campaign does not exist
     * @throws NotCampaignOrganizerException     if the caller is not the organizer
     * @throws CampaignNotEditableException      if the campaign has active participations or is not OPEN (D16)
     * @throws CampaignVersionConflictException  if the campaign changed since {@code expectedVersion}
     */
    @Transactional
    public Campaign update(UUID id, CampaignData data, long expectedVersion, UUID organizerId) {
        requireUsableImage(data, organizerId, id);
        Campaign campaign = campaigns.findById(id).orElseThrow(CampaignNotFoundException::new);
        requireOrganizer(campaign, organizerId);
        if (!campaign.isEditable()) {
            throw new CampaignNotEditableException();
        }
        if (campaign.getVersion() != expectedVersion) {
            throw new CampaignVersionConflictException();
        }
        campaign.update(data);
        campaigns.flush();
        if (campaign.getVersion() == expectedVersion) {
            // Only price tiers changed (separate rows) or nothing: the campaign row was not updated,
            // so its version is incremented at commit, still checked against expectedVersion.
            entityManager.lock(campaign, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        }
        // A concurrent edit fails the version check at flush or at commit: 409 VERSION_CONFLICT.
        return campaign;
    }

    /**
     * Cancels a campaign (UC13) from OPEN, THRESHOLD_REACHED or CLOSED (diagram 05). Participations
     * are not changed (D32).
     *
     * @throws CampaignNotFoundException       if the campaign does not exist
     * @throws NotCampaignOrganizerException   if the caller is not the organizer
     * @throws CampaignNotCancellableException if the campaign is COMPLETED or CANCELLED
     */
    @Transactional
    public void cancel(UUID id, UUID requesterId) {
        // Row lock as for joins (D05): a concurrent join waits instead of failing the version check.
        Campaign campaign = campaigns.findByIdForUpdate(id).orElseThrow(CampaignNotFoundException::new);
        requireOrganizer(campaign, requesterId);
        if (!campaign.canCancel()) {
            throw new CampaignNotCancellableException();
        }
        campaign.cancel();
    }

    /**
     * Completes a campaign (UC17): only from CLOSED, without requiring every pick-up (D17).
     *
     * @throws CampaignNotFoundException       if the campaign does not exist
     * @throws NotCampaignOrganizerException   if the caller is not the organizer
     * @throws CampaignStateConflictException  {@code CAMPAIGN_NOT_CLOSED} if the campaign is not CLOSED
     */
    @Transactional
    public void complete(UUID id, UUID requesterId) {
        Campaign campaign = campaigns.findByIdForUpdate(id).orElseThrow(CampaignNotFoundException::new);
        requireOrganizer(campaign, requesterId);
        try {
            campaign.complete();
        } catch (CampaignRuleException ex) {
            throw new CampaignStateConflictException(ex);
        }
    }

    /**
     * Closes one batch of campaigns whose deadline has passed (UC16, diagram 06d), in its own
     * transaction (D10): CLOSED when the minimum is reached, otherwise CANCELLED.
     *
     * @param limit the largest number of campaigns to close
     * @return the number of campaigns closed; 0 when none is left (except those locked by joins)
     */
    @Transactional
    public int closeExpiredBatch(Instant now, int limit) {
        List<Campaign> expired = campaigns.findExpiredBatch(now, limit);
        expired.forEach(Campaign::closeAfterDeadline);
        return expired.size();
    }

    /**
     * The photo of the request, if any, was uploaded by the caller and is not used by another
     * campaign; it stays locked until the campaign is saved, so the cleanup cannot remove it (D39).
     *
     * @param campaignId the edited campaign, which may keep its photo; {@code null} when creating
     */
    private void requireUsableImage(CampaignData data, UUID userId, UUID campaignId) {
        UUID imageId = data.imageId();
        if (imageId == null) {
            return;
        }
        imageService.lockOwnedBy(imageId, userId);
        boolean usedElsewhere = campaignId == null
                ? campaigns.existsByImageId(imageId)
                : campaigns.existsByImageIdAndIdNot(imageId, campaignId);
        if (usedElsewhere) {
            throw new ImageNotUsableException();
        }
    }

    private static void requireOrganizer(Campaign campaign, UUID userId) {
        if (!campaign.isOrganizedBy(userId)) {
            throw new NotCampaignOrganizerException();
        }
    }
}
