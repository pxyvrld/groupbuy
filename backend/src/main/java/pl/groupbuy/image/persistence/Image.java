package pl.groupbuy.image.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import pl.groupbuy.auth.persistence.User;

/**
 * Uploaded photo (table {@code images}, D39). The files are named after {@link #getId()}; only the
 * owner may attach the photo to a campaign, at most to one.
 */
@Entity
@Table(name = "images")
public class Image {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Image() {
    }

    public Image(User owner, Instant createdAt) {
        this.owner = owner;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    /** Whether {@code userId} uploaded the photo; does not load the owner. */
    public boolean isOwnedBy(UUID userId) {
        return owner.getId().equals(userId);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
