package pl.groupbuy;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for integration tests: full application context against PostGIS in Testcontainers,
 * with the {@code test} profile (default JWT secret, D30). Test classes extending it are named
 * {@code *IT} and run by maven-failsafe-plugin.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {
}
