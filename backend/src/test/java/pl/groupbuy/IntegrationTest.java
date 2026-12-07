package pl.groupbuy;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Base class for integration tests: full application context against PostGIS in Testcontainers.
 * Test classes extending it are named {@code *IT} and run by maven-failsafe-plugin.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {
}
