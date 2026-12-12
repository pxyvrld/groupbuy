package pl.groupbuy.search.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import pl.groupbuy.campaign.persistence.Campaign;

/**
 * Radius search (diagram 06a, D04, D14): native PostGIS queries on {@code geography(Point,4326)}.
 * {@code ST_DWithin} selects the campaigns through the GiST index, {@code ST_Distance} gives the
 * distance for sorting and for the response. Both are computed on the WGS 84 ellipsoid.
 *
 * <p>The search point is built from {@code :lng, :lat} (PostGIS order). Optional filters are
 * {@code null}: {@code :category} is a {@code Category} name, {@code :titlePattern} an
 * {@code ILIKE} pattern with {@code \} as the escape character. {@code :sort} is a
 * {@code SortKey} name; ties are broken by distance and then by id, so pages are stable.
 */
public interface CampaignSearchRepository extends Repository<Campaign, UUID> {

    /** Search point as {@code geography}; parameters in PostGIS order (longitude, latitude). */
    String SEARCH_POINT = "CAST(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) AS geography)";

    /** Spatial condition and filters, shared by the page and the count query. */
    String FROM_WHERE = " FROM campaigns c"
            + " WHERE c.status IN ('OPEN', 'THRESHOLD_REACHED')"
            + " AND ST_DWithin(c.pickup_location, " + SEARCH_POINT + ", :radiusM)"
            + " AND (CAST(:category AS varchar) IS NULL OR c.category = CAST(:category AS varchar))"
            + " AND (CAST(:titlePattern AS text) IS NULL"
            + " OR c.title ILIKE CAST(:titlePattern AS text) ESCAPE '\\')";

    /**
     * One page of results; the query measured as M3 in docs/benchmark.md plus filters, paging and
     * the columns of the summary (D33). Extra columns of the same row do not change the plan.
     */
    String FIND_SQL = "SELECT c.id AS \"id\", c.title AS \"title\", c.category AS \"category\","
            + " c.image_url AS \"imageUrl\", c.base_price AS \"basePrice\","
            + " c.participant_count AS \"participantCount\", c.min_participants AS \"minParticipants\","
            + " c.max_participants AS \"maxParticipants\", c.deadline AS \"deadline\","
            + " c.pickup_time AS \"pickupTime\","
            + " c.pickup_address AS \"pickupAddress\","
            + " ST_Y(CAST(c.pickup_location AS geometry)) AS \"pickupLat\","
            + " ST_X(CAST(c.pickup_location AS geometry)) AS \"pickupLng\","
            + " c.status AS \"status\", c.created_at AS \"createdAt\","
            + " ST_Distance(c.pickup_location, " + SEARCH_POINT + ") AS \"distanceM\""
            + FROM_WHERE
            + " ORDER BY CASE WHEN :sort = 'DEADLINE' THEN c.deadline END,"
            + " CASE WHEN :sort = 'NEWEST' THEN c.created_at END DESC,"
            + " \"distanceM\", c.id"
            + " LIMIT :limit OFFSET :offset";

    /** Number of all results, with the same condition as {@link #FIND_SQL}. */
    String COUNT_SQL = "SELECT count(*)" + FROM_WHERE;

    @Query(value = FIND_SQL, nativeQuery = true)
    List<CampaignSummary> findWithinRadius(@Param("lng") double lng, @Param("lat") double lat,
            @Param("radiusM") double radiusM, @Param("category") String category,
            @Param("titlePattern") String titlePattern, @Param("sort") String sort,
            @Param("limit") int limit, @Param("offset") long offset);

    @Query(value = COUNT_SQL, nativeQuery = true)
    long countWithinRadius(@Param("lng") double lng, @Param("lat") double lat,
            @Param("radiusM") double radiusM, @Param("category") String category,
            @Param("titlePattern") String titlePattern);
}
