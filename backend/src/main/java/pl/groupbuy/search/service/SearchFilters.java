package pl.groupbuy.search.service;

import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.search.web.SortKey;

/**
 * Filters and order of the radius search (D14).
 *
 * @param q        phrase in the title; {@code null} or blank means no filter
 * @param category {@code null} means any category
 */
public record SearchFilters(String q, Category category, SortKey sort) {
}
