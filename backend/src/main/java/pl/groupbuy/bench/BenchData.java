package pl.groupbuy.bench;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Synthetic data in the benchmark database (docs/benchmark.md, section 3): the SQL generator from
 * {@code bench/sql}, loading of one (scenario, size) set, the spatial index of M3 and the query
 * points. The table {@code campaigns} comes from the Flyway migrations; the generator only adds
 * its functions and the helper tables {@code bench_query_point} and {@code bench_accuracy_pair}.
 */
public class BenchData {

    /** Name of the GiST index from {@code V1__init.sql}; dropped for M2 and created again after M1. */
    static final String GIST_INDEX = "idx_campaigns_pickup_location_gist";

    /** The definition of the index in the migration, word for word. */
    static final String CREATE_GIST_INDEX = "CREATE INDEX " + GIST_INDEX + " ON campaigns USING gist (pickup_location)";

    /** Point drawn by the generator. */
    public record QueryPoint(int seq, double lat, double lng) {
    }

    /** Kind of query points: warm-up or measured (docs/benchmark.md, 3.3). */
    public enum PointKind {
        WARMUP("warmup"), MEASURE("measure");

        private final String sqlName;

        PointKind(String sqlName) {
            this.sqlName = sqlName;
        }
    }

    private final JdbcTemplate jdbc;

    public BenchData(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Creates or replaces the generator functions and helper tables: every {@code *.sql} of the directory, in name order. */
    public void install(Path sqlDir) {
        List<Path> scripts;
        try (Stream<Path> files = Files.list(sqlDir)) {
            scripts = files.filter(file -> file.getFileName().toString().endsWith(".sql")).sorted().toList();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot list the SQL generator in " + sqlDir.toAbsolutePath(), ex);
        }
        if (scripts.isEmpty()) {
            throw new IllegalStateException("No SQL generator scripts in " + sqlDir.toAbsolutePath());
        }
        for (Path script : scripts) {
            try {
                // One script per call: the driver splits the statements and keeps the dollar-quoted bodies whole.
                jdbc.execute(Files.readString(script, StandardCharsets.UTF_8));
            } catch (IOException ex) {
                throw new UncheckedIOException("Cannot read " + script.toAbsolutePath(), ex);
            }
        }
    }

    /**
     * Loads a fresh set (docs/benchmark.md, 3.1 and 5.1, step 1): empty table, generated campaigns,
     * the GiST index built on the loaded data, then {@code VACUUM ANALYZE}. VACUUM sets the hint
     * bits and the visibility map and resets the insert counter, so neither the first reads of the
     * pages nor autovacuum fall into the measurement.
     */
    public void load(Scenario scenario, int n, double seed) {
        jdbc.execute("TRUNCATE campaigns CASCADE");
        jdbc.execute("DROP INDEX IF EXISTS " + GIST_INDEX);
        jdbc.query("SELECT bench_load_campaigns(?, ?, ?)", rs -> { }, scenario.name(), n, seed);
        jdbc.execute(CREATE_GIST_INDEX);
        // Without parallel workers: parallel vacuum keeps its memory in dynamic shared memory, which
        // does not fit into the 64 MB /dev/shm of a Docker container at 1 million rows.
        jdbc.execute("VACUUM (ANALYZE, PARALLEL 0) campaigns");
    }

    /** Step 3 of 5.1: the table without the spatial index, statistics refreshed. */
    public void dropIndex() {
        jdbc.execute("DROP INDEX IF EXISTS " + GIST_INDEX);
        jdbc.execute("ANALYZE campaigns");
    }

    /** Step 6 of 5.1: the index back, as after the migration. */
    public void createIndex() {
        if (!hasIndex()) {
            jdbc.execute(CREATE_GIST_INDEX);
            jdbc.execute("ANALYZE campaigns");
        }
    }

    public boolean hasIndex() {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM pg_indexes WHERE tablename = 'campaigns' AND indexname = ?", Integer.class,
                GIST_INDEX);
        return count != null && count > 0;
    }

    public long countActive() {
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM campaigns c WHERE " + SearchMethods.ACTIVE, Long.class);
        return count == null ? 0 : count;
    }

    /** Generates {@code count} points of one kind with the seed and returns them in order. */
    public List<QueryPoint> queryPoints(Scenario scenario, PointKind kind, int count, double seed) {
        jdbc.query("SELECT bench_make_query_points(?, ?, ?, ?)", rs -> { }, scenario.name(), kind.sqlName, count,
                seed);
        return jdbc.query("SELECT seq, lat, lng FROM bench_query_point WHERE scenario = ? AND kind = ? ORDER BY seq",
                (rs, row) -> new QueryPoint(rs.getInt("seq"), rs.getDouble("lat"), rs.getDouble("lng")),
                scenario.name(), kind.sqlName);
    }

    /** Generates the pairs of the accuracy test (docs/benchmark.md, section 6). */
    public void makeAccuracyPairs(int count, double seed) {
        jdbc.query("SELECT bench_make_accuracy_pairs(?, ?)", rs -> { }, count, seed);
    }
}
