package pl.groupbuy.bench;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Output files of a run besides the raw measurements (docs/benchmark.md, 5.4, 5.5, 6, 7). */
final class BenchFiles {

    static final String ACCURACY_HEADER = "pair_id,lat1,lng1,lat2,lng2,azimuth_deg,d_ellipsoid_m,d_haversine_m,rel_error";

    private BenchFiles() {
    }

    /** Number without trailing zeros, with a dot: 5 for 5.0, 0.5 for 0.5. */
    static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    /** Size in file names: 1k, 10k, 100k, 1M; other values as they are. */
    static String sizeLabel(int n) {
        if (n >= 1_000_000 && n % 1_000_000 == 0) {
            return n / 1_000_000 + "M";
        }
        if (n >= 1_000 && n % 1_000 == 0) {
            return n / 1_000 + "k";
        }
        return Integer.toString(n);
    }

    /** {@code plans/S1_100k_M3_r5.txt} and so on. */
    static Path planFile(Path plansDir, Scenario scenario, int n, Method method, double radiusKm) {
        return plansDir.resolve(scenario + "_" + sizeLabel(n) + "_" + method + "_r" + number(radiusKm) + ".txt");
    }

    static void writeAccuracy(Path file, List<DistanceAccuracy.Pair> pairs) {
        List<String> lines = new ArrayList<>(pairs.size() + 1);
        lines.add(ACCURACY_HEADER);
        for (DistanceAccuracy.Pair pair : pairs) {
            lines.add(String.format(Locale.ROOT, "%d,%.7f,%.7f,%.7f,%.7f,%.4f,%.4f,%.4f,%.9e",
                    pair.pairId(), pair.lat1(), pair.lng1(), pair.lat2(), pair.lng2(), pair.azimuthDeg(),
                    pair.ellipsoidM(), pair.haversineM(), pair.relativeError()));
        }
        write(file, lines);
    }

    static void write(Path file, List<String> lines) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot write " + file.toAbsolutePath(), ex);
        }
    }

    /**
     * Replaces the section starting with {@code marker} (to the end of the file) with {@code lines};
     * what is before it, the hardware written by {@code bench/run.ps1}, stays.
     */
    static void replaceSection(Path file, String marker, List<String> lines) {
        List<String> kept = new ArrayList<>();
        try {
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    if (line.equals(marker)) {
                        break;
                    }
                    kept.add(line);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot read " + file.toAbsolutePath(), ex);
        }
        if (!kept.isEmpty() && !kept.getLast().isBlank()) {
            kept.add("");
        }
        kept.add(marker);
        kept.addAll(lines);
        write(file, kept);
    }
}
