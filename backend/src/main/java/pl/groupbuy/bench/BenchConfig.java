package pl.groupbuy.bench;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Beans of the benchmark; none of them exists outside the {@code bench} profile. */
@Configuration(proxyBeanMethods = false)
@Profile("bench")
@EnableConfigurationProperties(BenchProperties.class)
public class BenchConfig {

    @Bean
    SearchMethods searchMethods(NamedParameterJdbcTemplate jdbc) {
        return new SearchMethods(jdbc);
    }

    @Bean
    BenchData benchData(JdbcTemplate jdbc) {
        return new BenchData(jdbc);
    }

    @Bean
    DistanceAccuracy distanceAccuracy(JdbcTemplate jdbc) {
        return new DistanceAccuracy(jdbc);
    }

    @Bean
    EnvironmentReport environmentReport(JdbcTemplate jdbc) {
        return new EnvironmentReport(jdbc);
    }
}
