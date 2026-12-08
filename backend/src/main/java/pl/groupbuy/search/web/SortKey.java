package pl.groupbuy.search.web;

/** Order of search results ({@code sort} parameter of {@code /api/campaigns/nearby}, D14). */
public enum SortKey {

    /** Nearest first. */
    DISTANCE,

    /** Earliest deadline first, then nearest. */
    DEADLINE,

    /** Most recently created first, then nearest. */
    NEWEST
}
