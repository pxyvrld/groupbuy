package pl.groupbuy.participation.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignRule;
import pl.groupbuy.campaign.persistence.CampaignRuleException;
import pl.groupbuy.campaign.persistence.CampaignStatus;

/**
 * Participation of a user in a campaign (table {@code participations}), the association class of
 * diagram 03a: one per (user, campaign) pair, one unit of goods (D19). Created and reactivated by
 * {@link Campaign#join}, cancelled by {@link Campaign#leave}: those also keep the campaign's
 * {@code participantCount} (D23). Leaving sets CANCELLED and joining again reactivates the same
 * row (D06). Cancelling the campaign does not change its participations (D32).
 */
@Entity
@Table(name = "participations")
public class Participation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false, updatable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParticipationStatus status;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    protected Participation() {
    }

    /** New ACTIVE participation; created only by {@link Campaign#join}. */
    public Participation(Campaign campaign, User user, Instant joinedAt) {
        this.campaign = campaign;
        this.user = user;
        this.status = ParticipationStatus.ACTIVE;
        this.joinedAt = joinedAt;
    }

    /**
     * Joining again after leaving (D06): ACTIVE with the new join time.
     *
     * @throws IllegalStateException if the participation is not CANCELLED
     */
    public void reactivate(Instant now) {
        if (status != ParticipationStatus.CANCELLED) {
            throw new IllegalStateException("Participation " + id + " cannot be reactivated in state " + status);
        }
        status = ParticipationStatus.ACTIVE;
        joinedAt = now;
    }

    /**
     * Leaving the campaign (D06); called by {@link Campaign#leave}, which checks the campaign rules.
     *
     * @throws IllegalStateException if the participation is not ACTIVE
     */
    public void cancel() {
        if (status != ParticipationStatus.ACTIVE) {
            throw new IllegalStateException("Participation " + id + " cannot be cancelled in state " + status);
        }
        status = ParticipationStatus.CANCELLED;
    }

    /**
     * Pick-up marked by the organizer (UC15, D17): only in a CLOSED campaign and only for an ACTIVE
     * participation. The campaign's {@code participantCount} does not change, since it counts
     * PICKED_UP as well (D23).
     *
     * @throws CampaignRuleException {@link CampaignRule#CAMPAIGN_NOT_CLOSED} or {@link CampaignRule#PARTICIPATION_NOT_ACTIVE}
     */
    public void markPickedUp() {
        if (campaign.getStatus() != CampaignStatus.CLOSED) {
            throw new CampaignRuleException(CampaignRule.CAMPAIGN_NOT_CLOSED);
        }
        if (status != ParticipationStatus.ACTIVE) {
            throw new CampaignRuleException(CampaignRule.PARTICIPATION_NOT_ACTIVE);
        }
        status = ParticipationStatus.PICKED_UP;
    }

    public UUID getId() {
        return id;
    }

    public Campaign getCampaign() {
        return campaign;
    }

    public User getUser() {
        return user;
    }

    public ParticipationStatus getStatus() {
        return status;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}
