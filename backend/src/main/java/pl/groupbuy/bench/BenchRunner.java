package pl.groupbuy.bench;

import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import pl.groupbuy.bench.BenchData.PointKind;
import pl.groupbuy.bench.BenchData.QueryPoint;

/**
 * Runs the benchmark after startup with the {@code bench} profile (docs/benchmark.md, section 5).
 *
 * <p>For every scenario and size: fresh load with the GiST index, measurements of M3, {@code DROP
 * INDEX}, M2, M1, {@code CREATE INDEX}. Every method and radius starts with warm-up queries,
 * followed by the measured ones; the time is {@link System#nanoTime()} right before the call of
 * the method and right after it returns the full list. Everything else (checks, comparison with
 * M3, writing) happens outside the measured section. All queries run sequentially in this thread
 * through the single connection of the pool, where {@code jit} is off.
 *
 * <p>A result of M2 different from M3 for the same query stops the run with an error: it means a
 * fault in the implementation, not a difference of the methods. Differences of M1 (sphere against
 * ellipsoid) are counted and reported.
 */
@Component
@Profile("bench")
public class BenchRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BenchRunner.class);

    private final BenchProperties properties;
    private final BenchData data;
    private final SearchMethods methods;
    private final DistanceAccuracy accuracy;
    private final EnvironmentReport environmentReport;
    private final JdbcTemplate jdbc;
    private final Environment environment;
    private final ConfigurableApplicationContext context;

    public BenchRunner(BenchProperties properties, BenchData data, SearchMethods methods, DistanceAccuracy accuracy,
            EnvironmentReport environmentReport, JdbcTemplate jdbc, Environment environment,
            ConfigurableApplicationContext context) {
        this.properties = properties;
        this.data = data;
        this.methods = methods;
        this.accuracy = accuracy;
        this.environmentReport = environmentReport;
        this.jdbc = jdbc;
        this.environment = environment;
        this.context = context;
    }

    /** Result fingerprint of M3 for one query, compared with M2. */
    private record QueryKey(double radiusKm, int iteration) {
    }

    /** One (scenario, size) set with its query points and the M3 fingerprints. */
    private record SetContext(Scenario scenario, int n, List<QueryPoint> warmupPoints, List<QueryPoint> measurePoints,
            Map<QueryKey, ResultFingerprint> m3Results, RawResultWriter writer) {
    }

    @Override
    public void run(String... args) {
        checkSession();
        long start = System.nanoTime();
        data.install(properties.sqlPath());
        writeParameters();
        environmentReport.write(properties.resultsDir().resolve("environment.txt"));
        log.info("Benchmark: scenarios {}, sizes {}, radii {} km, methods {}, warm-up {}, measured {}, output {}",
                properties.scenarios(), properties.sizes(), properties.radiiKm(), properties.methods(),
                properties.warmup(), properties.measurements(), properties.outputPath().toAbsolutePath().normalize());

        if (properties.accuracy()) {
            runAccuracy();
        }
        for (Scenario scenario : properties.scenarios()) {
            runScenario(scenario);
        }
        log.info("Benchmark finished in {}", format(Duration.ofNanos(System.nanoTime() - start)));

        // The security configuration needs a web application context, whose server threads keep the
        // JVM alive even without a port (server.port=-1); the run is over, so the process ends here.
        // A failure above ends it with an error code through Spring Boot instead.
        System.exit(SpringApplication.exit(context));
    }

    /**
     * Refuses to run where it would destroy data or measure something else: with the demo data,
     * outside a benchmark database ({@code TRUNCATE campaigns}) or with JIT on (5.3).
     */
    private void checkSession() {
        if (environment.matchesProfiles("demo")) {
            throw new IllegalStateException("The bench profile cannot run together with the demo profile");
        }
        String database = jdbc.queryForObject("SELECT current_database()", String.class);
        if (database == null || !database.contains("bench")) {
            throw new IllegalStateException("Refusing to run the benchmark in database '" + database
                    + "': it empties the table campaigns; use the groupbuy_bench database");
        }
        String jit = jdbc.queryForObject("SHOW jit", String.class);
        if (!"off".equals(jit)) {
            throw new IllegalStateException("JIT must be off in the measuring session (docs/benchmark.md, 5.3), is "
                    + jit + "; check spring.datasource.hikari.connection-init-sql");
        }
    }

    private void runAccuracy() {
        long start = System.nanoTime();
        data.makeAccuracyPairs(properties.accuracyPairs(), properties.seeds().accuracy());
        List<DistanceAccuracy.Pair> pairs = accuracy.compute();
        BenchFiles.writeAccuracy(properties.resultsDir().resolve("accuracy.csv"), pairs);
        DistanceAccuracy.Summary summary = DistanceAccuracy.summarize(pairs);
        log.info(String.format(Locale.ROOT, "Accuracy: %d pairs, mean relative error %.4f%%, max %.4f%%, "
                        + "max absolute error %.1f m, pairs deciding differently at 1/5/20 km: %d (%s)",
                summary.pairs(), summary.meanRelativeError() * 100, summary.maxRelativeError() * 100,
                summary.maxAbsoluteErrorM(), summary.boundaryPairs(),
                format(Duration.ofNanos(System.nanoTime() - start))));
    }

    private void runScenario(Scenario scenario) {
        BenchProperties.Seeds seeds = properties.seeds();
        List<QueryPoint> warmupPoints = properties.warmup() == 0 ? List.of()
                : data.queryPoints(scenario, PointKind.WARMUP, properties.warmup(), seeds.warmup(scenario));
        List<QueryPoint> measurePoints = data.queryPoints(scenario, PointKind.MEASURE, properties.measurements(),
                seeds.measure(scenario));
        Path rawFile = properties.resultsDir().resolve("raw_" + scenario + ".csv");
        try (RawResultWriter writer = new RawResultWriter(rawFile)) {
            for (int n : properties.sizes()) {
                runSet(new SetContext(scenario, n, warmupPoints, measurePoints, new HashMap<>(), writer));
            }
        }
    }

    /** Steps 1–6 of 5.1 for one (scenario, size). */
    private void runSet(SetContext set) {
        long start = System.nanoTime();
        data.load(set.scenario(), set.n(), properties.seeds().data(set.scenario()));
        long active = data.countActive();
        if (active != set.n()) {
            throw new IllegalStateException("Loaded " + active + " active campaigns instead of " + set.n());
        }
        log.info("{} n={}: loaded in {}", set.scenario(), set.n(), format(Duration.ofNanos(System.nanoTime() - start)));
        try {
            if (properties.methods().contains(Method.M3)) {
                measureAllRadii(set, Method.M3);
            }
            data.dropIndex();
            if (properties.methods().contains(Method.M2)) {
                measureAllRadii(set, Method.M2);
            }
            if (properties.methods().contains(Method.M1)) {
                measureAllRadii(set, Method.M1);
            }
        } finally {
            data.createIndex();
        }
        log.info("{} n={}: done in {}", set.scenario(), set.n(), format(Duration.ofNanos(System.nanoTime() - start)));
    }

    private void measureAllRadii(SetContext set, Method method) {
        for (double radiusKm : properties.radiiKm()) {
            measure(set, method, radiusKm);
        }
    }

    private void measure(SetContext set, Method method, double radiusKm) {
        long start = System.nanoTime();
        int warmup = properties.warmupFor(method, set.n());
        int measurements = properties.measurementsFor(method, set.n());
        for (int i = 0; i < warmup; i++) {
            QueryPoint point = set.warmupPoints().get(i % set.warmupPoints().size());
            methods.search(method, point.lat(), point.lng(), radiusKm);
        }

        long[] elapsed = new long[measurements];
        long results = 0;
        long onlyM1Total = 0;
        long onlyM3Total = 0;
        for (int i = 0; i < measurements; i++) {
            QueryPoint point = set.measurePoints().get(i);

            long before = System.nanoTime();
            List<Hit> hits = methods.search(method, point.lat(), point.lng(), radiusKm);
            elapsed[i] = System.nanoTime() - before;

            results += hits.size();
            Integer onlyM1 = null;
            Integer onlyM3 = null;
            QueryKey key = new QueryKey(radiusKm, i);
            switch (method) {
                case M3 -> set.m3Results().put(key, ResultFingerprint.of(hits));
                case M2 -> checkSameAsM3(set, key, hits, point, radiusKm);
                case M1 -> {
                    int[] diff = differenceFromSpatial(hits, point, radiusKm);
                    onlyM1 = diff[0];
                    onlyM3 = diff[1];
                    onlyM1Total += onlyM1;
                    onlyM3Total += onlyM3;
                    if (onlyM1 + onlyM3 > 0) {
                        log.debug("{} n={} M1 r={} query {}: only M1 {}, only M3 {}", set.scenario(), set.n(),
                                BenchFiles.number(radiusKm), point.seq(), onlyM1, onlyM3);
                    }
                }
            }
            set.writer().write(new RawResultWriter.Row(set.scenario(), set.n(), method, radiusKm, i + 1, point.seq(),
                    point.lat(), point.lng(), elapsed[i], hits.size(), onlyM1, onlyM3));
        }
        set.writer().flush();

        if (method != Method.M1 && radiusKm == properties.explainRadiusKm()
                && properties.explainSizes().contains(set.n())) {
            writePlan(set, method, radiusKm, set.measurePoints().getFirst());
        }

        String m1Note = method == Method.M1
                ? String.format(Locale.ROOT, ", only M1 %d, only M3 %d", onlyM1Total, onlyM3Total) : "";
        log.info(String.format(Locale.ROOT, "%s n=%d %s r=%s km: median %.3f ms, p95 %.3f ms, mean results %.1f%s"
                        + " (%d + %d queries, %s)",
                set.scenario(), set.n(), method, BenchFiles.number(radiusKm), percentileMs(elapsed, 0.5),
                percentileMs(elapsed, 0.95), (double) results / measurements, m1Note, warmup, measurements,
                format(Duration.ofNanos(System.nanoTime() - start))));
    }

    private static void checkSameAsM3(SetContext set, QueryKey key, List<Hit> hits, QueryPoint point, double radiusKm) {
        ResultFingerprint expected = set.m3Results().get(key);
        if (expected == null) {
            return;
        }
        ResultFingerprint actual = ResultFingerprint.of(hits);
        if (!expected.equals(actual)) {
            throw new IllegalStateException(String.format(Locale.ROOT,
                    "M2 and M3 differ: %s n=%d r=%s km query %d (%.6f, %.6f): M3 %d results, M2 %d results",
                    set.scenario(), set.n(), BenchFiles.number(radiusKm), point.seq(), point.lat(), point.lng(),
                    expected.count(), actual.count()));
        }
    }

    /**
     * Campaigns only in the result of M1 and only in the result of the spatial query (= M3), for one
     * query. The spatial result is fetched here, outside the measured section.
     */
    private int[] differenceFromSpatial(List<Hit> m1Hits, QueryPoint point, double radiusKm) {
        Set<UUID> spatial = new HashSet<>();
        for (Hit hit : methods.spatial(point.lat(), point.lng(), radiusKm)) {
            spatial.add(hit.id());
        }
        int onlyM1 = 0;
        for (Hit hit : m1Hits) {
            if (!spatial.contains(hit.id())) {
                onlyM1++;
            }
        }
        int common = m1Hits.size() - onlyM1;
        return new int[] {onlyM1, spatial.size() - common};
    }

    private void writePlan(SetContext set, Method method, double radiusKm, QueryPoint point) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "-- %s, n = %d, %s, r = %s km, punkt pomiarowy %d (lat %.6f, lng %.6f)",
                set.scenario(), set.n(), method, BenchFiles.number(radiusKm), point.seq(), point.lat(), point.lng()));
        lines.add("-- indeks GiST: " + (data.hasIndex() ? "jest" : "brak") + ", jit = "
                + jdbc.queryForObject("SHOW jit", String.class));
        lines.add("-- EXPLAIN (ANALYZE, BUFFERS) " + SearchMethods.SPATIAL_SQL);
        lines.add("");
        lines.addAll(methods.explainSpatial(point.lat(), point.lng(), radiusKm));
        BenchFiles.write(BenchFiles.planFile(properties.plansDir(), set.scenario(), set.n(), method, radiusKm), lines);
    }

    private void writeParameters() {
        List<String> lines = new ArrayList<>();
        lines.add("Start: " + OffsetDateTime.now());
        lines.add("Połączenie: " + environment.getProperty("spring.datasource.url"));
        lines.add("jit (sesja): " + jdbc.queryForObject("SHOW jit", String.class));
        lines.add("scenarios = " + properties.scenarios());
        lines.add("sizes = " + properties.sizes());
        lines.add("radii-km = " + properties.radiiKm());
        lines.add("methods = " + properties.methods());
        lines.add("warmup = " + properties.warmup() + ", measurements = " + properties.measurements());
        lines.add("M1 from n = " + properties.m1ReducedFromSize() + ": warmup = " + properties.m1ReducedWarmup()
                + ", measurements = " + properties.m1ReducedMeasurements());
        lines.add("explain-sizes = " + properties.explainSizes() + ", explain-radius-km = "
                + BenchFiles.number(properties.explainRadiusKm()));
        lines.add("accuracy = " + properties.accuracy() + ", accuracy-pairs = " + properties.accuracyPairs());
        lines.add("seeds = " + properties.seeds());
        BenchFiles.write(properties.resultsDir().resolve("parameters.txt"), lines);
    }

    /** Nearest-rank percentile in milliseconds (5.4); only for the log, the summary is computed from the CSV. */
    static double percentileMs(long[] elapsedNs, double p) {
        long[] sorted = elapsedNs.clone();
        Arrays.sort(sorted);
        int rank = (int) Math.ceil(p * sorted.length);
        return sorted[Math.max(rank, 1) - 1] / 1_000_000.0;
    }

    private static String format(Duration duration) {
        long seconds = duration.toSeconds();
        if (seconds < 60) {
            return String.format(Locale.ROOT, "%.1f s", duration.toMillis() / 1000.0);
        }
        return String.format(Locale.ROOT, "%d min %02d s", seconds / 60, seconds % 60);
    }
}
