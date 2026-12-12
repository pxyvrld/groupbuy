package pl.groupbuy.bench;

/**
 * Great-circle distance on a sphere (docs/benchmark.md, section 2): the distance of method M1 and
 * the value examined by the accuracy test (section 6).
 *
 * <p>d = 2 · R · asin(√(sin²(Δφ/2) + cos φ₁ · cos φ₂ · sin²(Δλ/2))), φ latitude, λ longitude.
 */
public final class Haversine {

    /** Mean radius of the Earth according to IUGG, in kilometres. */
    public static final double EARTH_RADIUS_KM = 6371.0088;

    private Haversine() {
    }

    /** Distance in kilometres between two points given in degrees (WGS 84 latitude, longitude). */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double sinHalfDeltaPhi = Math.sin((phi2 - phi1) / 2);
        double sinHalfDeltaLambda = Math.sin(Math.toRadians(lng2 - lng1) / 2);
        double h = sinHalfDeltaPhi * sinHalfDeltaPhi
                + Math.cos(phi1) * Math.cos(phi2) * sinHalfDeltaLambda * sinHalfDeltaLambda;
        // Rounding can push h slightly above 1 for antipodal points.
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.min(1.0, h)));
    }
}
