package pl.groupbuy.participation.web;

import java.math.BigDecimal;

/**
 * What the caller saved by buying together (docs/api.md, D38).
 *
 * @param totalSaved     sum over the counted participations of the base price minus the final price,
 *                       in zł with two decimal places
 * @param campaignsCount the counted participations: ACTIVE or PICKED_UP in a CLOSED or COMPLETED
 *                       campaign, also those that saved nothing
 */
public record SavingsDto(BigDecimal totalSaved, int campaignsCount) {
}
