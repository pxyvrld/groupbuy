package pl.groupbuy.bench;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Accuracy of the haversine distance (docs/benchmark.md, section 6, NFR02): pairs of points from
 * {@code bench_accuracy_pair}, reference d<sub>e</sub> = {@code ST_Distance} on geography (WGS 84
 * ellipsoid), examined value d<sub>h</sub> = {@link Haversine} (the implementation of M1).
 */
public class DistanceAccuracy {

    /** Radii at which a different "within the radius" decision is counted, in kilometres. */
    static final double[] BOUNDARY_RADII_KM = {1, 5, 20};

    private static final String PAIRS_SQL = "SELECT pair_id, lat1, lng1, lat2, lng2, azimuth_deg,"
            + " ST_Distance(CAST(ST_SetSRID(ST_MakePoint(lng1, lat1), 4326) AS geography),"
            + " CAST(ST_SetSRID(ST_MakePoint(lng2, lat2), 4326) AS geography)) AS d_ellipsoid_m"
            + " FROM bench_accuracy_pair ORDER BY pair_id";

    /** One pair with both distances; a row of {@code accuracy.csv}. */
    public record Pair(int pairId, double lat1, double lng1, double lat2, double lng2, double azimuthDeg,
            double ellipsoidM, double haversineM) {

        public double relativeError() {
            return Math.abs(haversineM - ellipsoidM) / ellipsoidM;
        }

        public double absoluteErrorM() {
            return Math.abs(haversineM - ellipsoidM);
        }

        /** Whether the two distances lie on different sides of one of {@link #BOUNDARY_RADII_KM}. */
        public boolean crossesBoundary() {
            for (double radiusKm : BOUNDARY_RADII_KM) {
                double radiusM = radiusKm * 1000.0;
                if ((haversineM <= radiusM) != (ellipsoidM <= radiusM)) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Summary reported in the thesis: mean and maximum relative error, maximum absolute error. */
    public record Summary(int pairs, double meanRelativeError, double maxRelativeError, double maxAbsoluteErrorM,
            long boundaryPairs) {

        static Summary of(List<Pair> pairs) {
            return new Summary(pairs.size(),
                    pairs.stream().mapToDouble(Pair::relativeError).average().orElse(Double.NaN),
                    pairs.stream().mapToDouble(Pair::relativeError).max().orElse(Double.NaN),
                    pairs.stream().mapToDouble(Pair::absoluteErrorM).max().orElse(Double.NaN),
                    pairs.stream().filter(Pair::crossesBoundary).count());
        }
    }

    private final JdbcTemplate jdbc;

    public DistanceAccuracy(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Reads the generated pairs and computes both distances. */
    public List<Pair> compute() {
        return jdbc.query(PAIRS_SQL, (rs, row) -> {
            double lat1 = rs.getDouble("lat1");
            double lng1 = rs.getDouble("lng1");
            double lat2 = rs.getDouble("lat2");
            double lng2 = rs.getDouble("lng2");
            return new Pair(rs.getInt("pair_id"), lat1, lng1, lat2, lng2, rs.getDouble("azimuth_deg"),
                    rs.getDouble("d_ellipsoid_m"), Haversine.distanceKm(lat1, lng1, lat2, lng2) * 1000.0);
        });
    }

    public static Summary summarize(List<Pair> pairs) {
        return Summary.of(pairs);
    }
}
