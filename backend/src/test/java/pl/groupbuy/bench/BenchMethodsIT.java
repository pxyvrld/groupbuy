package pl.groupbuy.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import pl.groupbuy.bench.BenchData.PointKind;
import pl.groupbuy.bench.BenchData.QueryPoint;

/**
 * Methods and generator of the benchmark on small data. A database of its own, not the shared
 * context of the other integration tests: the tests empty the table campaigns and drop the
 * spatial index.
 */
@Testcontainers
class BenchMethodsIT {

    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));

    /** The generator, as the runner reads it (Maven runs the tests in backend/). */
    private static final Path SQL_DIR = Path.of("../bench/sql");

    private static final double[] RADII_KM = {1, 5, 20, 50};

    private static SingleConnectionDataSource dataSource;
    private static JdbcTemplate jdbc;
    private static BenchData data;
    private static SearchMethods methods;

    @BeforeAll
    static void setUp() {
        dataSource = new SingleConnectionDataSource(DB.getJdbcUrl(), DB.getUsername(), DB.getPassword(), true);
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        data = new BenchData(jdbc);
        methods = new SearchMethods(new NamedParameterJdbcTemplate(jdbc));
        data.install(SQL_DIR);
    }

    @AfterAll
    static void tearDown() {
        dataSource.destroy();
    }

    @AfterEach
    void restoreIndex() {
        data.createIndex();
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void spatialQueryGivesTheSameResultWithAndWithoutIndex(Scenario scenario) {
        data.load(scenario, 3000, 0.5);
        List<QueryPoint> points = data.queryPoints(scenario, PointKind.MEASURE, 5, 0.6);

        Map<String, List<Hit>> withIndex = new HashMap<>();
        for (double radiusKm : RADII_KM) {
            for (QueryPoint point : points) {
                withIndex.put(radiusKm + "/" + point.seq(), methods.search(Method.M3, point.lat(), point.lng(), radiusKm));
            }
        }
        assertThat(data.hasIndex()).isTrue();

        data.dropIndex();

        assertThat(data.hasIndex()).isFalse();
        int total = 0;
        for (double radiusKm : RADII_KM) {
            for (QueryPoint point : points) {
                List<Hit> m3 = withIndex.get(radiusKm + "/" + point.seq());
                List<Hit> m2 = methods.search(Method.M2, point.lat(), point.lng(), radiusKm);

                assertThat(m2).containsExactlyElementsOf(m3);
                assertThat(ResultFingerprint.of(m2)).isEqualTo(ResultFingerprint.of(m3));
                assertThat(m2).isSortedAccordingTo((a, b) -> Double.compare(a.distanceKm(), b.distanceKm()));
                assertThat(m2).allSatisfy(hit -> assertThat(hit.distanceKm()).isLessThanOrEqualTo(radiusKm));
                total += m2.size();
            }
        }
        assertThat(total).isPositive();
    }

    @Test
    void m3UsesTheGistIndexAndM2DoesNot() {
        data.load(Scenario.S1, 3000, 0.5);
        QueryPoint point = data.queryPoints(Scenario.S1, PointKind.MEASURE, 1, 0.6).getFirst();

        String withIndex = String.join("\n", methods.explainSpatial(point.lat(), point.lng(), 5));
        data.dropIndex();
        String withoutIndex = String.join("\n", methods.explainSpatial(point.lat(), point.lng(), 5));

        assertThat(withIndex).contains(BenchData.GIST_INDEX).contains("Buffers");
        assertThat(withoutIndex).doesNotContain(BenchData.GIST_INDEX).contains("Seq Scan");
    }

    @Test
    void m1DiffersFromTheSpatialQueryOnlyNearTheRadius() {
        data.load(Scenario.S2, 3000, 0.5);
        List<QueryPoint> points = data.queryPoints(Scenario.S2, PointKind.MEASURE, 5, 0.6);

        for (double radiusKm : new double[] {1, 5, 20}) {
            for (QueryPoint point : points) {
                List<Hit> m1 = methods.search(Method.M1, point.lat(), point.lng(), radiusKm);
                List<Hit> spatial = methods.search(Method.M3, point.lat(), point.lng(), radiusKm);
                Map<UUID, Double> spatialById = new HashMap<>();
                spatial.forEach(hit -> spatialById.put(hit.id(), hit.distanceKm()));

                assertThat(m1).isSortedAccordingTo((a, b) -> Double.compare(a.distanceKm(), b.distanceKm()));
                for (Hit hit : m1) {
                    Double ellipsoid = spatialById.remove(hit.id());
                    if (ellipsoid == null) {
                        // Only in M1: inside the radius on the sphere, just outside on the ellipsoid.
                        assertThat(hit.distanceKm()).isCloseTo(radiusKm, within(radiusKm * 0.005));
                    } else {
                        assertThat(hit.distanceKm()).isCloseTo(ellipsoid, within(ellipsoid * 0.005 + 1e-9));
                    }
                }
                // Only in M3: just outside the radius on the sphere.
                spatialById.values().forEach(distance ->
                        assertThat(distance).isCloseTo(radiusKm, within(radiusKm * 0.005)));
            }
        }
    }

    @Test
    void generatorIsRepeatableAndSmallerSetIsPrefixOfLargerOne() {
        data.load(Scenario.S2, 1000, 0.25);
        Map<UUID, String> first = locations();
        data.load(Scenario.S2, 1000, 0.25);
        Map<UUID, String> second = locations();
        data.load(Scenario.S2, 400, 0.25);
        Map<UUID, String> smaller = locations();
        data.load(Scenario.S2, 400, 0.75);
        Map<UUID, String> otherSeed = locations();

        assertThat(first).hasSize(1000).isEqualTo(second);
        assertThat(first).containsAllEntriesOf(smaller);
        assertThat(smaller).hasSize(400).isNotEqualTo(otherSeed);
        assertThat(data.countActive()).isEqualTo(400);
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void campaignsCoverTheAreaOfTheScenario(Scenario scenario) {
        data.load(scenario, 5000, 0.5);
        Map<String, Object> box = jdbc.queryForMap("SELECT min(ST_Y(CAST(pickup_location AS geometry))) AS min_lat,"
                + " max(ST_Y(CAST(pickup_location AS geometry))) AS max_lat,"
                + " min(ST_X(CAST(pickup_location AS geometry))) AS min_lng,"
                + " max(ST_X(CAST(pickup_location AS geometry))) AS max_lng FROM campaigns");
        double[] area = scenario == Scenario.S1
                ? new double[] {49.0, 54.8, 14.1, 24.1}
                : new double[] {49.9265, 50.1963, 19.7265, 20.1467};
        double margin = (area[1] - area[0]) * 0.02;

        assertThat((Double) box.get("min_lat")).isBetween(area[0], area[0] + margin);
        assertThat((Double) box.get("max_lat")).isBetween(area[1] - margin, area[1]);
        assertThat((Double) box.get("min_lng")).isBetween(area[2], area[2] + margin);
        assertThat((Double) box.get("max_lng")).isBetween(area[3] - margin, area[3]);
    }

    @Test
    void s1IsUniformOnTheSurfaceNotInDegrees() {
        data.load(Scenario.S1, 20000, 0.5);
        // Latitude with half of the area below it: sin(lat) halfway between sin(49.0) and sin(54.8).
        double halfArea = Math.toDegrees(Math.asin(
                (Math.sin(Math.toRadians(49.0)) + Math.sin(Math.toRadians(54.8))) / 2));
        Double below = jdbc.queryForObject("SELECT avg(CASE WHEN ST_Y(CAST(pickup_location AS geometry)) < ? THEN 1.0"
                + " ELSE 0.0 END) FROM campaigns", Double.class, halfArea);

        assertThat(halfArea).isLessThan((49.0 + 54.8) / 2);
        assertThat(below).isCloseTo(0.5, within(0.015));
    }

    @Test
    void queryPointsAreRepeatableAndWarmupPointsAreOthers() {
        List<QueryPoint> measure = data.queryPoints(Scenario.S2, PointKind.MEASURE, 10, 0.3);
        List<QueryPoint> again = data.queryPoints(Scenario.S2, PointKind.MEASURE, 10, 0.3);
        List<QueryPoint> fewer = data.queryPoints(Scenario.S2, PointKind.MEASURE, 4, 0.3);
        List<QueryPoint> warmup = data.queryPoints(Scenario.S2, PointKind.WARMUP, 10, 0.4);

        assertThat(again).isEqualTo(measure);
        assertThat(fewer).isEqualTo(measure.subList(0, 4));
        assertThat(warmup).hasSize(10).doesNotContainAnyElementsOf(measure);
        assertThat(measure).extracting(QueryPoint::seq).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
    }

    @Test
    void accuracyPairsLieAtTheNominalDistanceAndHaversineMeetsNfr02() {
        data.makeAccuracyPairs(300, 0.4);

        List<Map<String, Object>> rows = jdbc.queryForList("SELECT nominal_m, ST_Distance("
                + "CAST(ST_SetSRID(ST_MakePoint(lng1, lat1), 4326) AS geography),"
                + "CAST(ST_SetSRID(ST_MakePoint(lng2, lat2), 4326) AS geography)) AS d FROM bench_accuracy_pair");
        List<DistanceAccuracy.Pair> pairs = new DistanceAccuracy(jdbc).compute();
        DistanceAccuracy.Summary summary = DistanceAccuracy.summarize(pairs);

        assertThat(rows).hasSize(300).allSatisfy(row -> assertThat((Double) row.get("d"))
                .isCloseTo((Double) row.get("nominal_m"), within(0.01)));
        assertThat(pairs).extracting(DistanceAccuracy.Pair::ellipsoidM).allSatisfy(d -> assertThat(d)
                .isBetween(999.0, 20001.0));
        assertThat(summary.pairs()).isEqualTo(300);
        assertThat(summary.maxRelativeError()).isPositive().isLessThan(0.01);
        assertThat(summary.meanRelativeError()).isLessThan(summary.maxRelativeError());
    }

    private static Map<UUID, String> locations() {
        Map<UUID, String> locations = new HashMap<>();
        jdbc.query("SELECT id, ST_AsText(pickup_location) AS location FROM campaigns",
                rs -> {
                    locations.put(rs.getObject("id", UUID.class), rs.getString("location"));
                });
        return locations;
    }
}
