package pl.groupbuy.bench;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Raw measurements of one scenario, one row per measured query ({@code results/raw_S1.csv},
 * {@code raw_S2.csv}; docs/benchmark.md, 5.4). The file is created anew at the start of the
 * scenario and flushed after every combination, so an interrupted run keeps what it measured.
 */
public class RawResultWriter implements Closeable {

    static final String HEADER = "scenario,n,method,radius_km,iteration,query_id,query_lat,query_lng,"
            + "elapsed_ns,result_count,only_m1,only_m3";

    /** One measured query; {@code onlyM1} and {@code onlyM3} are {@code null} outside M1. */
    public record Row(Scenario scenario, int n, Method method, double radiusKm, int iteration, int queryId,
            double queryLat, double queryLng, long elapsedNs, int resultCount, Integer onlyM1, Integer onlyM3) {
    }

    private final BufferedWriter out;

    public RawResultWriter(Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            out = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
            out.write(HEADER);
            out.newLine();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot write " + file.toAbsolutePath(), ex);
        }
    }

    public void write(Row row) {
        try {
            out.write(String.format(Locale.ROOT, "%s,%d,%s,%s,%d,%d,%.6f,%.6f,%d,%d,%s,%s",
                    row.scenario(), row.n(), row.method(), BenchFiles.number(row.radiusKm()), row.iteration(),
                    row.queryId(), row.queryLat(), row.queryLng(), row.elapsedNs(), row.resultCount(),
                    row.onlyM1() == null ? "" : row.onlyM1(), row.onlyM3() == null ? "" : row.onlyM3()));
            out.newLine();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot write a raw result", ex);
        }
    }

    public void flush() {
        try {
            out.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot write raw results", ex);
        }
    }

    @Override
    public void close() {
        try {
            out.close();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot close raw results", ex);
        }
    }
}
