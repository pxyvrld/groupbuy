package pl.groupbuy.campaign.persistence;

import java.math.BigDecimal;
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

/**
 * Price tier of a campaign (table {@code price_tiers}): from {@link #getMinParticipants()}
 * participants the unit price is {@link #getUnitPrice()}. Part of the {@link Campaign} aggregate,
 * changed only through it.
 */
@Entity
@Table(name = "price_tiers")
public class PriceTier {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false, updatable = false)
    private Campaign campaign;

    @Column(name = "min_participants", nullable = false)
    private int minParticipants;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    protected PriceTier() {
    }

    PriceTier(Campaign campaign, int minParticipants, BigDecimal unitPrice) {
        this.campaign = campaign;
        this.minParticipants = minParticipants;
        this.unitPrice = unitPrice;
    }

    public UUID getId() {
        return id;
    }

    /** Id of the owning campaign; reading it does not load the campaign. */
    public UUID getCampaignId() {
        return campaign.getId();
    }

    public int getMinParticipants() {
        return minParticipants;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    void changeUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
}
