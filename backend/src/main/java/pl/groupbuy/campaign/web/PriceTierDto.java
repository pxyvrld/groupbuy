package pl.groupbuy.campaign.web;

import java.math.BigDecimal;

/** Price tier: from {@code minParticipants} participants every participant pays {@code unitPrice}. */
public record PriceTierDto(int minParticipants, BigDecimal unitPrice) {
}
