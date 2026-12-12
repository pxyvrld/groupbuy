package pl.groupbuy.participation.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import pl.groupbuy.campaign.persistence.CampaignStatus;

public interface ParticipationRepository extends JpaRepository<Participation, UUID> {

    /** The participation of a user in a campaign; at most one (UNIQUE (campaign_id, user_id)). */
    Optional<Participation> findByCampaignIdAndUserId(UUID campaignId, UUID userId);

    /** A participation only if it belongs to the given campaign. */
    Optional<Participation> findByIdAndCampaignId(UUID id, UUID campaignId);

    /** Participations of a campaign in the given states, with their users (list of participants, UC14). */
    @EntityGraph(attributePaths = "user")
    List<Participation> findByCampaignIdAndStatusIn(UUID campaignId, Collection<ParticipationStatus> statuses,
            Sort sort);

    /** The user's participations in every state, with their campaigns (UC09, FR16). */
    @EntityGraph(attributePaths = "campaign")
    Page<Participation> findByUserId(UUID userId, Pageable pageable);

    /** The user's participations in the given states and campaign states, with their campaigns (D38). */
    @EntityGraph(attributePaths = "campaign")
    List<Participation> findByUserIdAndStatusInAndCampaignStatusIn(UUID userId,
            Collection<ParticipationStatus> statuses, Collection<CampaignStatus> campaignStatuses);
}
