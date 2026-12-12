package pl.groupbuy.image.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ImageRepository extends JpaRepository<Image, UUID> {

    /**
     * Photo with its row locked until the end of the transaction: a campaign that attaches it holds
     * the lock, so the cleanup ({@code SKIP LOCKED}) cannot delete it meanwhile (D39).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Image i WHERE i.id = :id")
    Optional<Image> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Up to {@code limit} photos uploaded before {@code cutoff} and not attached to any campaign,
     * locked for the cleanup. Photos locked by a campaign being saved are skipped.
     */
    @Query(value = "SELECT * FROM images i"
            + " WHERE i.created_at < :cutoff"
            + " AND NOT EXISTS (SELECT 1 FROM campaigns c WHERE c.image_id = i.id)"
            + " ORDER BY i.created_at, i.id"
            + " LIMIT :limit FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<Image> findOrphansForUpdate(@Param("cutoff") Instant cutoff, @Param("limit") int limit);
}
