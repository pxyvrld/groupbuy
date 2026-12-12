package pl.groupbuy.bench;

/** Compared search methods (docs/benchmark.md, section 2). */
public enum Method {

    /** All active campaigns from the database, haversine distance, filter and sort in Java (D22). */
    M1,

    /** {@code ST_DWithin} on geography without the spatial index. */
    M2,

    /** The same query as M2, with the GiST index on {@code pickup_location} (D04). */
    M3
}
