package pl.groupbuy.participation.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipationRepository extends JpaRepository<Participation, UUID> {

    /** The participation of a user in a campaign; at most one (UNIQUE (campaign_id, user_id)). */
    Optional<Participation> findByCampaignIdAndUserId(UUID campaignId, UUID userId);
}
