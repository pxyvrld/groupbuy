package pl.groupbuy.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final JwtProperties PROPERTIES =
            new JwtProperties(Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));
    private static final JwtProperties OTHER_PROPERTIES =
            new JwtProperties(Base64.getEncoder().encodeToString("fedcba9876543210fedcba9876543210".getBytes()));
    private static final Instant ISSUED_AT = Instant.parse("2026-12-07T10:00:00Z");

    private final MutableClock clock = new MutableClock(ISSUED_AT);
    private final JwtService jwtService = new JwtService(PROPERTIES, clock);

    @Test
    void validTokenGivesUserId() {
        UUID userId = UUID.randomUUID();

        assertThat(jwtService.validate(jwtService.generateToken(userId))).isEqualTo(userId);
    }

    @Test
    void tokenIsHs256WithSubjectAndOneHourExpiry() {
        String[] parts = jwtService.generateToken(UUID.randomUUID()).split("\\.");

        assertThat(decode(parts[0])).contains("\"alg\":\"HS256\"");
        assertThat(decode(parts[1]))
                .contains("\"iat\":" + ISSUED_AT.getEpochSecond())
                .contains("\"exp\":" + ISSUED_AT.plus(Duration.ofHours(1)).getEpochSecond());
    }

    @Test
    void tokenIsValidUntilExpiryAndInvalidAfter() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId);

        clock.set(ISSUED_AT.plus(JwtService.TOKEN_TTL).minusSeconds(1));
        assertThat(jwtService.validate(token)).isEqualTo(userId);

        clock.set(ISSUED_AT.plus(JwtService.TOKEN_TTL).plusSeconds(1));
        assertThatThrownBy(() -> jwtService.validate(token)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsInvalid() {
        String foreign = new JwtService(OTHER_PROPERTIES, clock).generateToken(UUID.randomUUID());

        assertThatThrownBy(() -> jwtService.validate(foreign)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void tamperedPayloadIsInvalid() {
        String[] parts = jwtService.generateToken(UUID.randomUUID()).split("\\.");
        String otherPayload = encode(decode(parts[1]).replaceFirst("\"sub\":\"[^\"]+\"",
                "\"sub\":\"" + UUID.randomUUID() + "\""));
        String tampered = parts[0] + "." + otherPayload + "." + parts[2];

        assertThatThrownBy(() -> jwtService.validate(tampered)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void unsignedTokenIsInvalid() {
        long exp = ISSUED_AT.plus(Duration.ofHours(1)).getEpochSecond();
        String unsigned = encode("{\"alg\":\"none\"}") + "."
                + encode("{\"sub\":\"" + UUID.randomUUID() + "\",\"exp\":" + exp + "}") + ".";

        assertThatThrownBy(() -> jwtService.validate(unsigned)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void garbageIsInvalid() {
        assertThatThrownBy(() -> jwtService.validate("not.a.jwt")).isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> jwtService.validate("")).isInstanceOf(InvalidTokenException.class);
    }

    private static String decode(String part) {
        return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
    }

    private static String encode(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    /** Test clock that can be moved (D11). */
    static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void set(Instant now) {
            this.now = now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
