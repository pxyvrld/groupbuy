package pl.groupbuy.campaign.web;

import java.math.BigDecimal;

import pl.groupbuy.campaign.persistence.PriceTier;

/**
 * The next price tier not reached yet.
 *
 * @param participantsNeeded how many more participants are needed to reach it
 */
public record NextTierDto(int minParticipants, BigDecimal unitPrice, int participantsNeeded) {

    public static NextTierDto of(PriceTier tier, int participantCount) {
        return new NextTierDto(tier.getMinParticipants(), tier.getUnitPrice(),
                tier.getMinParticipants() - participantCount);
    }
}
