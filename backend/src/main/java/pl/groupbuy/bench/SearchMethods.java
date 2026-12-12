package pl.groupbuy.bench;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import pl.groupbuy.search.persistence.CampaignSearchRepository;

/**
 * Methods M1–M3 with one contract (docs/benchmark.md, section 2): every active campaign whose
 * pick-up point lies within the radius, as (id, distance in km), sorted by distance ascending,
 * without paging. Native SQL through {@link NamedParameterJdbcTemplate} (a
 * {@code PreparedStatement} with parameters), without JPA entities, so the mapping costs the same
 * in every method. Filters {@code q} and {@code category} and the price are not part of the
 * measurement (D14, D15).
 */
public class SearchMethods {

    /** Active campaigns, as in {@link CampaignSearchRepository}. */
    static final String ACTIVE = "c.status IN ('OPEN', 'THRESHOLD_REACHED')";

    /**
     * M2 and M3: one text for both, the methods differ only in the existence of the GiST index.
     * The search point and the spatial condition are those of the application
     * ({@link CampaignSearchRepository#SEARCH_POINT}, PostGIS order {@code :lng, :lat}).
     */
    public static final String SPATIAL_SQL = "SELECT c.id AS id,"
            + " ST_Distance(c.pickup_location, " + CampaignSearchRepository.SEARCH_POINT + ") / 1000.0 AS distance_km"
            + " FROM campaigns c"
            + " WHERE " + ACTIVE
            + " AND ST_DWithin(c.pickup_location, " + CampaignSearchRepository.SEARCH_POINT + ", :radiusM)"
            + " ORDER BY distance_km";

    /** M1: every active campaign with its coordinates; no spatial condition, no bounding box (D22). */
    static final String ALL_ACTIVE_SQL = "SELECT c.id AS id,"
            + " ST_Y(CAST(c.pickup_location AS geometry)) AS lat,"
            + " ST_X(CAST(c.pickup_location AS geometry)) AS lng"
            + " FROM campaigns c"
            + " WHERE " + ACTIVE;

    private static final Comparator<Hit> BY_DISTANCE = Comparator.comparingDouble(Hit::distanceKm);

    private final NamedParameterJdbcTemplate jdbc;

    public SearchMethods(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Hit> search(Method method, double lat, double lng, double radiusKm) {
        return switch (method) {
            case M1 -> m1(lat, lng, radiusKm);
            case M2, M3 -> spatial(lat, lng, radiusKm);
        };
    }

    /** Campaign with its coordinates as read by M1. */
    private record Location(UUID id, double lat, double lng) {
    }

    /** M1: the whole set of active campaigns to the application, haversine, filter, sort. */
    List<Hit> m1(double lat, double lng, double radiusKm) {
        List<Location> all = jdbc.query(ALL_ACTIVE_SQL, Map.of(), (rs, row) ->
                new Location(rs.getObject("id", UUID.class), rs.getDouble("lat"), rs.getDouble("lng")));
        List<Hit> hits = new ArrayList<>();
        for (Location location : all) {
            double distanceKm = Haversine.distanceKm(lat, lng, location.lat(), location.lng());
            if (distanceKm <= radiusKm) {
                hits.add(new Hit(location.id(), distanceKm));
            }
        }
        hits.sort(BY_DISTANCE);
        return hits;
    }

    /** M2 / M3: {@code ST_DWithin} and {@code ST_Distance} on the WGS 84 ellipsoid, sorted in the database. */
    List<Hit> spatial(double lat, double lng, double radiusKm) {
        return jdbc.query(SPATIAL_SQL, parameters(lat, lng, radiusKm), (rs, row) ->
                new Hit(rs.getObject("id", UUID.class), rs.getDouble("distance_km")));
    }

    /** Plan of the M2 / M3 query with the same parameters, run with {@code EXPLAIN (ANALYZE, BUFFERS)}. */
    List<String> explainSpatial(double lat, double lng, double radiusKm) {
        return jdbc.queryForList("EXPLAIN (ANALYZE, BUFFERS) " + SPATIAL_SQL, parameters(lat, lng, radiusKm),
                String.class);
    }

    private static Map<String, Object> parameters(double lat, double lng, double radiusKm) {
        return Map.of("lat", lat, "lng", lng, "radiusM", radiusKm * 1000.0);
    }
}
