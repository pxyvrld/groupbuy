package pl.groupbuy.bench;

import java.util.UUID;

/**
 * One campaign in the result of a search method.
 *
 * @param id          campaign id
 * @param distanceKm  distance from the query point in kilometres
 */
public record Hit(UUID id, double distanceKm) {
}
