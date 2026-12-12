package pl.groupbuy.campaign.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CampaignRepository extends JpaRepository<Campaign, UUID> {

    /** Campaign with its organizer and price tiers, as needed for campaign details. */
    @EntityGraph(attributePaths = {"organizer", "priceTiers"})
    Optional<Campaign> findDetailsById(UUID id);

    /**
     * Campaign with its row locked until the end of the transaction ({@code SELECT ... FOR UPDATE}):
     * serializes joins, leaves and the organizer's state changes of one campaign (D05, 06b).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Campaign c WHERE c.id = :id")
    Optional<Campaign> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Up to {@code limit} campaigns still OPEN or THRESHOLD_REACHED whose deadline has passed, locked
     * for the scheduler (D10, 06d). {@code SKIP LOCKED} leaves out campaigns locked by a running join
     * instead of waiting for them; the next run picks them up.
     */
    @Query(value = "SELECT * FROM campaigns"
            + " WHERE status IN ('OPEN', 'THRESHOLD_REACHED') AND deadline <= :now"
            + " ORDER BY deadline, id"
            + " LIMIT :limit FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<Campaign> findExpiredBatch(@Param("now") Instant now, @Param("limit") int limit);

    /** Whether another campaign than {@code campaignId} uses the photo (one photo, one campaign; D39). */
    boolean existsByImageIdAndIdNot(UUID imageId, UUID campaignId);

    boolean existsByImageId(UUID imageId);

    /** The organizer's campaigns in every state (FR17). */
    Page<Campaign> findByOrganizerId(UUID organizerId, Pageable pageable);
}
