package pl.groupbuy.campaign.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.participation.persistence.Participation;
import pl.groupbuy.participation.persistence.ParticipationStatus;

/**
 * Group-buying campaign (table {@code campaigns}, class diagram 03a). State transitions and the
 * invariants from the OCL note of 03a live here (D07); services only coordinate.
 *
 * <p>{@code participantCount} counts ACTIVE and PICKED_UP participations (D23); it changes only
 * in {@link #join} and {@link #leave}, which the services call with the campaign row locked
 * ({@code SELECT ... FOR UPDATE}, D05). {@code version} is used for optimistic locking of edits (D05).
 */
@Entity
@Table(name = "campaigns")
public class Campaign {

    private static final Set<CampaignStatus> CANCELLABLE =
            EnumSet.of(CampaignStatus.OPEN, CampaignStatus.THRESHOLD_REACHED, CampaignStatus.CLOSED);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false, updatable = false)
    private User organizer;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Category category;

    /** Uploaded photo (table {@code images}, D39); {@code null} when the campaign has none. */
    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "base_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal basePrice;

    @Column(name = "min_participants", nullable = false)
    private int minParticipants;

    @Column(name = "max_participants", nullable = false)
    private int maxParticipants;

    @Column(name = "participant_count", nullable = false)
    private int participantCount;

    @Column(nullable = false)
    private Instant deadline;

    @Column(name = "pickup_address", nullable = false, length = 255)
    private String pickupAddress;

    /** WGS 84 point; JTS order (x = longitude, y = latitude), column {@code geography(Point,4326)} (D04). */
    @JdbcTypeCode(SqlTypes.GEOGRAPHY)
    @Column(name = "pickup_location", nullable = false)
    private Point pickupLocation;

    @Column(name = "pickup_time", nullable = false)
    private Instant pickupTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CampaignStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "campaign", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("minParticipants ASC")
    private List<PriceTier> priceTiers = new ArrayList<>();

    protected Campaign() {
    }

    /**
     * New campaign in state OPEN without participants.
     *
     * @throws IllegalArgumentException if the data break an invariant of diagram 03a
     */
    public Campaign(User organizer, CampaignData data, Instant createdAt) {
        checkInvariants(data);
        this.organizer = organizer;
        this.createdAt = createdAt;
        this.status = CampaignStatus.OPEN;
        this.participantCount = 0;
        apply(data);
    }

    /**
     * Checks the invariants of 03a that depend only on the data set by the organizer:
     * {@code minimumWLimicie}, {@code progWLimicie}, {@code progiMalejace},
     * {@code progiPonizejBazowej}, {@code kolejnoscTerminow} and at least one tier.
     *
     * @throws IllegalArgumentException if any of them is broken
     */
    static void checkInvariants(CampaignData data) {
        require(data.minParticipants() > 0, "minParticipants must be positive");
        require(data.minParticipants() <= data.maxParticipants(), "minParticipants must not exceed maxParticipants");
        require(data.basePrice().signum() > 0, "basePrice must be positive");
        require(data.pickupTime().isAfter(data.deadline()), "pickupTime must be after deadline");
        require(!data.priceTiers().isEmpty(), "at least one price tier is required");
        CampaignData.Tier previous = null;
        for (CampaignData.Tier tier : data.priceTiers()) {
            require(tier.minParticipants() > 0, "tier minParticipants must be positive");
            require(tier.minParticipants() <= data.maxParticipants(), "tier minParticipants must not exceed maxParticipants");
            require(tier.unitPrice().signum() > 0, "tier unitPrice must be positive");
            require(tier.unitPrice().compareTo(data.basePrice()) < 0, "tier unitPrice must be lower than basePrice");
            if (previous != null) {
                require(tier.minParticipants() > previous.minParticipants(), "tiers must be ascending by minParticipants");
                require(tier.unitPrice().compareTo(previous.unitPrice()) < 0, "tier prices must be descending");
            }
            previous = tier;
        }
    }

    /** Unit price for {@code participants} participants of this campaign. */
    public BigDecimal unitPriceFor(int participants) {
        return unitPriceFor(basePrice, priceTiers, participants);
    }

    /**
     * The pricing rule of 03a: the price of the highest tier reached (largest {@code minParticipants}
     * not above {@code participants}), otherwise the base price. Static, so that search can price a
     * page of campaigns from tiers loaded in one query (D15) with the same rule.
     *
     * @param tiers the campaign's tiers in any order
     */
    public static BigDecimal unitPriceFor(BigDecimal basePrice, Collection<PriceTier> tiers, int participants) {
        return tiers.stream()
                .filter(tier -> tier.getMinParticipants() <= participants)
                .max(Comparator.comparingInt(PriceTier::getMinParticipants))
                .map(PriceTier::getUnitPrice)
                .orElse(basePrice);
    }

    /** Derived attribute {@code /currentUnitPrice} of 03a (D15). */
    public BigDecimal currentUnitPrice() {
        return unitPriceFor(participantCount);
    }

    /** The first tier not reached yet; empty when the last tier is reached. */
    public Optional<PriceTier> nextTier() {
        return nextTierFor(priceTiers, participantCount);
    }

    /**
     * The first tier not reached by {@code participants} (smallest {@code minParticipants} above it);
     * empty when the last tier is reached. Static for the same reason as
     * {@link #unitPriceFor(BigDecimal, Collection, int)}.
     *
     * @param tiers the campaign's tiers in any order
     */
    public static Optional<PriceTier> nextTierFor(Collection<PriceTier> tiers, int participants) {
        return tiers.stream()
                .filter(tier -> tier.getMinParticipants() > participants)
                .min(Comparator.comparingInt(PriceTier::getMinParticipants));
    }

    /**
     * Edit is possible only in state OPEN without active participations (D16). With no
     * participants a campaign is either OPEN or CANCELLED, so this also rules out editing a
     * cancelled campaign.
     */
    public boolean isEditable() {
        return status == CampaignStatus.OPEN && participantCount == 0;
    }

    /**
     * Replaces the organizer's data. Tiers are merged by {@code minParticipants}: an existing
     * threshold keeps its row and gets the new price, a missing one is removed, a new one added, so
     * the unique constraint {@code (campaign_id, min_participants)} holds whatever the order of SQL
     * statements is.
     *
     * @throws IllegalStateException    if the campaign is not editable
     * @throws IllegalArgumentException if the data break an invariant of diagram 03a
     */
    public void update(CampaignData data) {
        if (!isEditable()) {
            throw new IllegalStateException("Campaign " + id + " is not editable");
        }
        checkInvariants(data);
        apply(data);
    }

    /** Cancellation is possible from the composite state "Aktywna" and from CLOSED (diagram 05). */
    public boolean canCancel() {
        return CANCELLABLE.contains(status);
    }

    /** @throws IllegalStateException if the campaign is COMPLETED or already CANCELLED */
    public void cancel() {
        if (!canCancel()) {
            throw new IllegalStateException("Campaign " + id + " cannot be cancelled in state " + status);
        }
        status = CampaignStatus.CANCELLED;
    }

    /**
     * Joins the campaign (UC07, diagrams 05 and 06b). Checks, in this order: the state, the
     * deadline, an existing active participation, a free place. A cancelled participation is
     * reactivated (D06), otherwise a new one is created. OPEN changes to THRESHOLD_REACHED when the
     * minimum is reached.
     *
     * @param existing the user's participation in this campaign, {@code null} if there is none
     * @return the new or reactivated participation, to be saved by the caller
     * @throws CampaignRuleException {@link CampaignRule#CAMPAIGN_NOT_ACTIVE}, {@link CampaignRule#DEADLINE_PASSED},
     *                               {@link CampaignRule#ALREADY_JOINED} or {@link CampaignRule#CAMPAIGN_FULL}
     */
    public Participation join(User user, Instant now, Participation existing) {
        requireActiveBeforeDeadline(now);
        if (existing != null && existing.getStatus() != ParticipationStatus.CANCELLED) {
            throw new CampaignRuleException(CampaignRule.ALREADY_JOINED);
        }
        if (participantCount >= maxParticipants) {
            throw new CampaignRuleException(CampaignRule.CAMPAIGN_FULL);
        }
        Participation participation;
        if (existing != null) {
            existing.reactivate(now);
            participation = existing;
        } else {
            participation = new Participation(this, user, now);
        }
        participantCount++;
        if (status == CampaignStatus.OPEN && participantCount >= minParticipants) {
            status = CampaignStatus.THRESHOLD_REACHED;
        }
        return participation;
    }

    /**
     * Leaves the campaign (UC08): only OPEN or THRESHOLD_REACHED before the deadline (D18). The
     * participation becomes CANCELLED (D06); THRESHOLD_REACHED changes back to OPEN when the count
     * drops below the minimum.
     *
     * @param existing the user's participation in this campaign, {@code null} if there is none
     * @throws CampaignRuleException {@link CampaignRule#CAMPAIGN_NOT_ACTIVE}, {@link CampaignRule#DEADLINE_PASSED}
     *                               or {@link CampaignRule#NOT_PARTICIPATING}
     */
    public void leave(Instant now, Participation existing) {
        requireActiveBeforeDeadline(now);
        if (existing == null || existing.getStatus() != ParticipationStatus.ACTIVE) {
            throw new CampaignRuleException(CampaignRule.NOT_PARTICIPATING);
        }
        existing.cancel();
        participantCount--;
        if (status == CampaignStatus.THRESHOLD_REACHED && participantCount < minParticipants) {
            status = CampaignStatus.OPEN;
        }
    }

    /**
     * Closes the campaign after its deadline (UC16, diagram 06d): CLOSED when the minimum is reached,
     * otherwise CANCELLED. Participations are not changed (D32).
     *
     * @throws IllegalStateException if the campaign is not OPEN or THRESHOLD_REACHED
     */
    public void closeAfterDeadline() {
        if (!CampaignStatus.ACTIVE.contains(status)) {
            throw new IllegalStateException("Campaign " + id + " cannot be closed in state " + status);
        }
        status = participantCount >= minParticipants ? CampaignStatus.CLOSED : CampaignStatus.CANCELLED;
    }

    /**
     * Completes the campaign (UC17): only from CLOSED; pick-up by every participant is not required (D17).
     *
     * @throws CampaignRuleException {@link CampaignRule#CAMPAIGN_NOT_CLOSED} in any other state
     */
    public void complete() {
        if (status != CampaignStatus.CLOSED) {
            throw new CampaignRuleException(CampaignRule.CAMPAIGN_NOT_CLOSED);
        }
        status = CampaignStatus.COMPLETED;
    }

    private void requireActiveBeforeDeadline(Instant now) {
        if (!CampaignStatus.ACTIVE.contains(status)) {
            throw new CampaignRuleException(CampaignRule.CAMPAIGN_NOT_ACTIVE);
        }
        if (!now.isBefore(deadline)) {
            throw new CampaignRuleException(CampaignRule.DEADLINE_PASSED);
        }
    }

    public boolean isOrganizedBy(UUID userId) {
        return userId != null && userId.equals(organizer.getId());
    }

    private void apply(CampaignData data) {
        this.title = data.title();
        this.description = data.description();
        this.category = data.category();
        this.imageId = data.imageId();
        this.basePrice = data.basePrice();
        this.minParticipants = data.minParticipants();
        this.maxParticipants = data.maxParticipants();
        this.deadline = data.deadline();
        this.pickupAddress = data.pickupAddress();
        this.pickupLocation = data.pickupLocation();
        this.pickupTime = data.pickupTime();
        mergeTiers(data.priceTiers());
    }

    private void mergeTiers(List<CampaignData.Tier> tiers) {
        Map<Integer, CampaignData.Tier> wanted = tiers.stream()
                .collect(Collectors.toMap(CampaignData.Tier::minParticipants, Function.identity()));
        priceTiers.removeIf(tier -> !wanted.containsKey(tier.getMinParticipants()));
        for (PriceTier tier : priceTiers) {
            tier.changeUnitPrice(wanted.remove(tier.getMinParticipants()).unitPrice());
        }
        for (CampaignData.Tier tier : wanted.values()) {
            priceTiers.add(new PriceTier(this, tier.minParticipants(), tier.unitPrice()));
        }
        priceTiers.sort(Comparator.comparingInt(PriceTier::getMinParticipants));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    public UUID getId() {
        return id;
    }

    public User getOrganizer() {
        return organizer;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public UUID getImageId() {
        return imageId;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public int getMinParticipants() {
        return minParticipants;
    }

    public int getMaxParticipants() {
        return maxParticipants;
    }

    public int getParticipantCount() {
        return participantCount;
    }

    public Instant getDeadline() {
        return deadline;
    }

    public String getPickupAddress() {
        return pickupAddress;
    }

    public Point getPickupLocation() {
        return pickupLocation;
    }

    public Instant getPickupTime() {
        return pickupTime;
    }

    public CampaignStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Tiers ascending by {@code minParticipants} ({ordered by minParticipants} in 03a). */
    public List<PriceTier> getPriceTiers() {
        return Collections.unmodifiableList(priceTiers);
    }
}
