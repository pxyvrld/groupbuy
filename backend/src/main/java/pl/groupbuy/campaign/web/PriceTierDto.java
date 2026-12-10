package pl.groupbuy.campaign.web;

import java.math.BigDecimal;

import pl.groupbuy.campaign.persistence.PriceTier;

/** Price tier: from {@code minParticipants} participants every participant pays {@code unitPrice}. */
public record PriceTierDto(int minParticipants, BigDecimal unitPrice) {

    public static PriceTierDto of(PriceTier tier) {
        return new PriceTierDto(tier.getMinParticipants(), tier.getUnitPrice());
    }
}
