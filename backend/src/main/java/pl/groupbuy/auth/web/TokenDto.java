package pl.groupbuy.auth.web;

/**
 * Result of a successful login.
 *
 * @param token     JWT to send as {@code Authorization: Bearer <token>}
 * @param expiresIn validity in seconds (3600)
 */
public record TokenDto(String token, long expiresIn) {
}
