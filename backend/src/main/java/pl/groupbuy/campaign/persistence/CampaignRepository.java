package pl.groupbuy.campaign.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CampaignRepository extends JpaRepository<Campaign, UUID> {

    /** Campaign with its organizer and price tiers, as needed for campaign details. */
    @EntityGraph(attributePaths = {"organizer", "priceTiers"})
    Optional<Campaign> findDetailsById(UUID id);
}
