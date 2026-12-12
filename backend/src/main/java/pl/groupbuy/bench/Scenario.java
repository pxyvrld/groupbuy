package pl.groupbuy.bench;

/**
 * Density scenarios of the synthetic data (docs/benchmark.md, 3.2). The areas and the way points
 * are drawn are defined in {@code bench/sql/01_points.sql}.
 */
public enum Scenario {

    /** "Polska": uniform on the surface in 49.0–54.8 N, 14.1–24.1 E; low density. */
    S1,

    /** "Kraków": uniform in about 30 × 30 km around (50.0614, 19.9366); high density. */
    S2
}
