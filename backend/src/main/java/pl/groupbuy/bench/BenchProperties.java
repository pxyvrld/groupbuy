package pl.groupbuy.bench;

import java.nio.file.Path;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parameters of a benchmark run (docs/benchmark.md, 3–6); defaults in {@code application-bench.yml},
 * any of them can be overridden on the command line, e.g. {@code --bench.sizes=1000,10000}. They are
 * written to {@code results/parameters.txt} with the results.
 *
 * @param scenarios               scenarios to run, in order
 * @param sizes                   numbers of campaigns, in order
 * @param radiiKm                 search radii in kilometres
 * @param methods                 methods to run; the order of a size is always M3, M2, M1 (5.1)
 * @param warmup                  warm-up queries per (scenario, size, method, radius)
 * @param measurements            measured queries per (scenario, size, method, radius)
 * @param m1ReducedFromSize       from this size on M1 uses the reduced counts below (5.1)
 * @param m1ReducedWarmup         warm-up queries of M1 from {@code m1ReducedFromSize}
 * @param m1ReducedMeasurements   measured queries of M1 from {@code m1ReducedFromSize}
 * @param explainSizes            sizes with query plans of M2 and M3 (5.5)
 * @param explainRadiusKm         radius of the query plans
 * @param accuracy                whether to run the distance accuracy test (section 6)
 * @param accuracyPairs           number of pairs in the accuracy test
 * @param seeds                   seeds of the generator, in [-1, 1] as {@code setseed} requires
 * @param sqlDir                  directory of the SQL generator ({@code bench/sql})
 * @param outputDir               directory with {@code results/} and {@code plans/}
 */
@ConfigurationProperties("bench")
public record BenchProperties(
        List<Scenario> scenarios,
        List<Integer> sizes,
        List<Double> radiiKm,
        List<Method> methods,
        int warmup,
        int measurements,
        int m1ReducedFromSize,
        int m1ReducedWarmup,
        int m1ReducedMeasurements,
        List<Integer> explainSizes,
        double explainRadiusKm,
        boolean accuracy,
        int accuracyPairs,
        Seeds seeds,
        String sqlDir,
        String outputDir) {

    /**
     * Fixed seeds: data and query points of each scenario, accuracy pairs.
     *
     * @param dataS1      campaigns of S1
     * @param dataS2      campaigns of S2
     * @param warmupS1    warm-up points of S1
     * @param warmupS2    warm-up points of S2
     * @param measureS1   measured points of S1
     * @param measureS2   measured points of S2
     * @param accuracy    pairs of the accuracy test
     */
    public record Seeds(double dataS1, double dataS2, double warmupS1, double warmupS2, double measureS1,
            double measureS2, double accuracy) {

        public Seeds {
            for (double seed : new double[] {dataS1, dataS2, warmupS1, warmupS2, measureS1, measureS2, accuracy}) {
                if (seed < -1 || seed > 1) {
                    throw new IllegalArgumentException("bench.seeds: every seed must be in [-1, 1], got " + seed);
                }
            }
        }

        public double data(Scenario scenario) {
            return scenario == Scenario.S1 ? dataS1 : dataS2;
        }

        public double warmup(Scenario scenario) {
            return scenario == Scenario.S1 ? warmupS1 : warmupS2;
        }

        public double measure(Scenario scenario) {
            return scenario == Scenario.S1 ? measureS1 : measureS2;
        }
    }

    public BenchProperties {
        scenarios = required("scenarios", scenarios);
        sizes = required("sizes", sizes);
        radiiKm = required("radii-km", radiiKm);
        methods = required("methods", methods);
        explainSizes = explainSizes == null ? List.of() : List.copyOf(explainSizes);
        if (sizes.stream().anyMatch(size -> size <= 0)) {
            throw new IllegalArgumentException("bench.sizes must be positive: " + sizes);
        }
        if (radiiKm.stream().anyMatch(radius -> radius <= 0)) {
            throw new IllegalArgumentException("bench.radii-km must be positive: " + radiiKm);
        }
        if (warmup < 0 || m1ReducedWarmup < 0) {
            throw new IllegalArgumentException("bench.warmup and bench.m1-reduced-warmup cannot be negative");
        }
        if (measurements <= 0 || m1ReducedMeasurements <= 0) {
            throw new IllegalArgumentException("bench.measurements and bench.m1-reduced-measurements must be positive");
        }
        if (accuracy && accuracyPairs <= 0) {
            throw new IllegalArgumentException("bench.accuracy-pairs must be positive");
        }
        if (seeds == null || sqlDir == null || sqlDir.isBlank() || outputDir == null || outputDir.isBlank()) {
            throw new IllegalArgumentException("bench.seeds, bench.sql-dir and bench.output-dir must be set");
        }
    }

    /** Warm-up queries of one combination: fewer for M1 on the largest sets (5.1). */
    public int warmupFor(Method method, int size) {
        return isM1Reduced(method, size) ? Math.min(warmup, m1ReducedWarmup) : warmup;
    }

    /** Measured queries of one combination: fewer for M1 on the largest sets (5.1). */
    public int measurementsFor(Method method, int size) {
        return isM1Reduced(method, size) ? Math.min(measurements, m1ReducedMeasurements) : measurements;
    }

    public Path sqlPath() {
        return Path.of(sqlDir);
    }

    public Path outputPath() {
        return Path.of(outputDir);
    }

    public Path resultsDir() {
        return outputPath().resolve("results");
    }

    public Path plansDir() {
        return outputPath().resolve("plans");
    }

    private boolean isM1Reduced(Method method, int size) {
        return method == Method.M1 && size >= m1ReducedFromSize;
    }

    private static <T> List<T> required(String name, List<T> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("bench." + name + " must not be empty");
        }
        return List.copyOf(values);
    }
}
