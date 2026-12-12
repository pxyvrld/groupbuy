package pl.groupbuy.participation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignRepository;
import pl.groupbuy.campaign.persistence.CampaignRuleException;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.PriceTier;
import pl.groupbuy.campaign.persistence.PriceTierRepository;
import pl.groupbuy.campaign.service.CampaignNotFoundException;
import pl.groupbuy.campaign.service.CampaignStateConflictException;
import pl.groupbuy.campaign.service.NotCampaignOrganizerException;
import pl.groupbuy.common.web.PageDto;
import pl.groupbuy.participation.persistence.Participation;
import pl.groupbuy.participation.persistence.ParticipationRepository;
import pl.groupbuy.participation.persistence.ParticipationStatus;
import pl.groupbuy.participation.web.ParticipantDto;
import pl.groupbuy.participation.web.ParticipationDto;
import pl.groupbuy.participation.web.SavingsDto;

/**
 * Joining, leaving and pick-up (diagrams 03b, 06b). The rules are in {@link Campaign} and
 * {@link Participation} (D07); this service opens the transaction, locks the campaign row for the
 * whole of it ({@code SELECT ... FOR UPDATE}, D05) and checks the organizer.
 */
@Service
public class ParticipationService {

    /** Participations counted in {@code participant_count} (D23); shown on the organizer's list. */
    private static final Set<ParticipationStatus> COUNTED =
            EnumSet.of(ParticipationStatus.ACTIVE, ParticipationStatus.PICKED_UP);

    /** Campaigns whose collection is over and whose price is final (D38). */
    private static final Set<CampaignStatus> FINISHED = EnumSet.of(CampaignStatus.CLOSED, CampaignStatus.COMPLETED);

    private final CampaignRepository campaigns;
    private final ParticipationRepository participations;
    private final PriceTierRepository priceTiers;
    private final AuthService authService;
    private final Clock clock;

    public ParticipationService(CampaignRepository campaigns, ParticipationRepository participations,
            PriceTierRepository priceTiers, AuthService authService, Clock clock) {
        this.campaigns = campaigns;
        this.participations = participations;
        this.priceTiers = priceTiers;
        this.authService = authService;
        this.clock = clock;
    }

    /**
     * Joins a campaign (UC07, diagram 06b); reactivates a cancelled participation (D06).
     *
     * @throws CampaignNotFoundException      if the campaign does not exist
     * @throws CampaignStateConflictException if the state, deadline, an active participation or the
     *                                        limit of places rejects the join
     */
    @Transactional
    public ParticipationDto join(UUID campaignId, UUID userId) {
        User user = authService.getUser(userId);
        Campaign campaign = campaigns.findByIdForUpdate(campaignId).orElseThrow(CampaignNotFoundException::new);
        Participation existing = participations.findByCampaignIdAndUserId(campaignId, userId).orElse(null);
        Participation participation;
        try {
            participation = campaign.join(user, now(), existing);
        } catch (CampaignRuleException ex) {
            throw new CampaignStateConflictException(ex);
        }
        participations.save(participation);
        return ParticipationDto.of(participation, campaign.currentUnitPrice());
    }

    /**
     * Leaves a campaign (UC08): OPEN or THRESHOLD_REACHED before the deadline (D18).
     *
     * @throws CampaignNotFoundException      if the campaign does not exist
     * @throws CampaignStateConflictException if the state or deadline rejects leaving, or the caller
     *                                        has no active participation
     */
    @Transactional
    public void leave(UUID campaignId, UUID userId) {
        Campaign campaign = campaigns.findByIdForUpdate(campaignId).orElseThrow(CampaignNotFoundException::new);
        Participation existing = participations.findByCampaignIdAndUserId(campaignId, userId).orElse(null);
        try {
            campaign.leave(now(), existing);
        } catch (CampaignRuleException ex) {
            throw new CampaignStateConflictException(ex);
        }
    }

    /**
     * Marks pick-up of a participation (UC15, D17). The campaign row is locked, so a concurrent
     * cancellation or completion cannot change its state in between.
     *
     * @throws CampaignNotFoundException      if the campaign does not exist
     * @throws NotCampaignOrganizerException  if the caller is not the organizer
     * @throws ParticipationNotFoundException if the participation does not belong to the campaign
     * @throws CampaignStateConflictException if the campaign is not CLOSED or the participation not ACTIVE
     */
    @Transactional
    public ParticipantDto markPickedUp(UUID campaignId, UUID participationId, UUID organizerId) {
        Campaign campaign = campaigns.findByIdForUpdate(campaignId).orElseThrow(CampaignNotFoundException::new);
        requireOrganizer(campaign, organizerId);
        Participation participation = participations.findByIdAndCampaignId(participationId, campaignId)
                .orElseThrow(ParticipationNotFoundException::new);
        try {
            participation.markPickedUp();
        } catch (CampaignRuleException ex) {
            throw new CampaignStateConflictException(ex);
        }
        return ParticipantDto.of(participation);
    }

    /**
     * Participants of a campaign (UC14): ACTIVE and PICKED_UP, in order of joining.
     *
     * @throws CampaignNotFoundException     if the campaign does not exist
     * @throws NotCampaignOrganizerException if the caller is not the organizer
     */
    @Transactional(readOnly = true)
    public List<ParticipantDto> listParticipants(UUID campaignId, UUID organizerId) {
        Campaign campaign = campaigns.findById(campaignId).orElseThrow(CampaignNotFoundException::new);
        requireOrganizer(campaign, organizerId);
        return participations.findByCampaignIdAndStatusIn(campaignId, COUNTED, Sort.by("joinedAt", "id")).stream()
                .map(ParticipantDto::of)
                .toList();
    }

    /**
     * The caller's participations in every state (UC09), most recently joined first. Tiers of the
     * whole page come from one query (D15).
     */
    @Transactional(readOnly = true)
    public PageDto<ParticipationDto> myParticipations(UUID userId, int page, int size) {
        Page<Participation> result = participations.findByUserId(userId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "joinedAt", "id")));
        Map<UUID, List<PriceTier>> tiers = tiersOf(result.getContent());
        List<ParticipationDto> content = result.getContent().stream()
                .map(participation -> ParticipationDto.of(participation,
                        priceOf(participation.getCampaign(), tiers)))
                .toList();
        return new PageDto<>(content, page, size, result.getTotalElements());
    }

    /**
     * What the caller saved (D38): for every ACTIVE or PICKED_UP participation in a CLOSED or
     * COMPLETED campaign, the base price minus the final price (one unit, D19). The count does not
     * change after closing, so the price by the tiers reached is final. Resignations, cancelled
     * campaigns and campaigns still collecting are left out. Tiers come from one query (D15).
     */
    @Transactional(readOnly = true)
    public SavingsDto mySavings(UUID userId) {
        List<Participation> counted =
                participations.findByUserIdAndStatusInAndCampaignStatusIn(userId, COUNTED, FINISHED);
        Map<UUID, List<PriceTier>> tiers = tiersOf(counted);
        BigDecimal total = counted.stream()
                .map(Participation::getCampaign)
                .map(campaign -> campaign.getBasePrice().subtract(priceOf(campaign, tiers)))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        return new SavingsDto(total, counted.size());
    }

    private Map<UUID, List<PriceTier>> tiersOf(List<Participation> page) {
        if (page.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = page.stream().map(participation -> participation.getCampaign().getId()).distinct().toList();
        return priceTiers.findByCampaignIdIn(ids).stream().collect(Collectors.groupingBy(PriceTier::getCampaignId));
    }

    private static BigDecimal priceOf(Campaign campaign, Map<UUID, List<PriceTier>> tiers) {
        return Campaign.unitPriceFor(campaign.getBasePrice(), tiers.getOrDefault(campaign.getId(), List.of()),
                campaign.getParticipantCount());
    }

    /** Microseconds: the precision of timestamptz, so the response matches what is stored. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static void requireOrganizer(Campaign campaign, UUID userId) {
        if (!campaign.isOrganizedBy(userId)) {
            throw new NotCampaignOrganizerException();
        }
    }
}
