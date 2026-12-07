package pl.groupbuy.campaign.web;

import java.math.BigDecimal;

/**
 * The next price tier not reached yet.
 *
 * @param participantsNeeded how many more participants are needed to reach it
 */
public record NextTierDto(int minParticipants, BigDecimal unitPrice, int participantsNeeded) {
}
