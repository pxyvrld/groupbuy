package pl.groupbuy.bench;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringBootVersion;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Software part of {@code results/environment.txt} (docs/benchmark.md, section 7): database, its
 * settings in the measuring session, JVM, Spring Boot, JDBC driver. The hardware part (processor,
 * RAM, disk, system, Docker, WSL) is written before by {@code bench/run.ps1}.
 */
class EnvironmentReport {

    static final String MARKER = "## Oprogramowanie (runner)";

    /** Settings that matter for the measurement (5.3); read in the measuring session. */
    private static final List<String> SETTINGS = List.of("shared_buffers", "work_mem", "effective_cache_size",
            "max_parallel_workers_per_gather", "jit", "plan_cache_mode", "random_page_cost");

    private final JdbcTemplate jdbc;

    EnvironmentReport(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<String> lines() {
        List<String> lines = new ArrayList<>();
        lines.add("PostgreSQL: " + jdbc.queryForObject("SELECT version()", String.class));
        lines.add("PostGIS: " + jdbc.queryForObject("SELECT postgis_full_version()", String.class));
        lines.add("Baza: " + jdbc.queryForObject("SELECT current_database()", String.class));
        for (String name : SETTINGS) {
            Map<String, Object> setting = jdbc.queryForMap(
                    "SELECT setting, coalesce(unit, '') AS unit FROM pg_settings WHERE name = ?", name);
            lines.add(("  " + name + " = " + setting.get("setting") + " " + setting.get("unit")).stripTrailing());
        }
        String driver = jdbc.execute((ConnectionCallback<String>) connection ->
                connection.getMetaData().getDriverName() + " " + connection.getMetaData().getDriverVersion());
        lines.add("Sterownik JDBC: " + driver);
        lines.add("Java: " + System.getProperty("java.vm.vendor") + " " + System.getProperty("java.vm.name") + " "
                + Runtime.version());
        lines.add("JVM: heap max " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB, procesory "
                + Runtime.getRuntime().availableProcessors());
        lines.add("Spring Boot: " + SpringBootVersion.getVersion());
        lines.add("System (JVM): " + System.getProperty("os.name") + " " + System.getProperty("os.version") + " "
                + System.getProperty("os.arch"));
        return lines;
    }

    void write(Path file) {
        BenchFiles.replaceSection(file, MARKER, lines());
    }
}
