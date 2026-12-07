package pl.groupbuy.auth.service;

import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT signing settings (D30). {@code secret} is the Base64-encoded HMAC key, at least 256 bits
 * after decoding, taken from the {@code JWT_SECRET} environment variable. Only the {@code dev}
 * and {@code test} profiles have a default; anywhere else a missing or too short secret stops the
 * application at startup.
 *
 * @param secret Base64-encoded HS256 key
 */
@ConfigurationProperties("groupbuy.jwt")
public record JwtProperties(String secret) {

    /** HS256 needs a key of at least 256 bits (RFC 7518, section 3.2). */
    public static final int MIN_KEY_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret is not set: provide the JWT_SECRET environment "
                    + "variable (Base64 of at least " + MIN_KEY_BYTES + " random bytes, e.g. openssl rand -base64 32)");
        }
        byte[] key = decode(secret);
        if (key.length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("JWT secret (JWT_SECRET) is too short: " + key.length * 8
                    + " bits after Base64 decoding, at least " + MIN_KEY_BYTES * 8 + " bits required");
        }
    }

    public SecretKey secretKey() {
        return new SecretKeySpec(decode(secret), "HmacSHA256");
    }

    /** Never prints the secret. */
    @Override
    public String toString() {
        return "JwtProperties[secret=***]";
    }

    private static byte[] decode(String secret) {
        try {
            return Base64.getDecoder().decode(secret.strip());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("JWT secret (JWT_SECRET) is not valid Base64", ex);
        }
    }
}
