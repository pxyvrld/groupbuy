package pl.groupbuy.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtPropertiesTest {

    private static final String SECRET_256_BITS = base64Of(32);

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(JwtConfig.class);

    @Test
    void acceptsBase64KeyOfAtLeast256Bits() {
        assertThat(new JwtProperties(SECRET_256_BITS).secretKey().getEncoded()).hasSize(32);
        assertThat(new JwtProperties(base64Of(64)).secretKey().getEncoded()).hasSize(64);
    }

    @Test
    void rejectsMissingSecret() {
        assertThatThrownBy(() -> new JwtProperties(null)).hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> new JwtProperties("  ")).hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejectsKeyShorterThan256Bits() {
        assertThatThrownBy(() -> new JwtProperties(base64Of(31))).hasMessageContaining("too short");
    }

    @Test
    void rejectsSecretThatIsNotBase64() {
        assertThatThrownBy(() -> new JwtProperties("this is not base64!")).hasMessageContaining("Base64");
    }

    @Test
    void neverPrintsSecret() {
        assertThat(new JwtProperties(SECRET_256_BITS).toString()).doesNotContain(SECRET_256_BITS);
    }

    @Test
    void applicationDoesNotStartWithoutSecret() {
        contextRunner.run(context -> assertThat(context)
                .hasFailed()
                .getFailure().rootCause().hasMessageContaining("JWT_SECRET"));
    }

    @Test
    void applicationDoesNotStartWithEmptySecret() {
        contextRunner.withPropertyValues("groupbuy.jwt.secret=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void applicationStartsWithValidSecret() {
        contextRunner.withPropertyValues("groupbuy.jwt.secret=" + SECRET_256_BITS)
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(JwtProperties.class));
    }

    private static String base64Of(int bytes) {
        byte[] key = new byte[bytes];
        for (int i = 0; i < bytes; i++) {
            key[i] = (byte) i;
        }
        return Base64.getEncoder().encodeToString(key);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(JwtProperties.class)
    static class JwtConfig {
    }
}
