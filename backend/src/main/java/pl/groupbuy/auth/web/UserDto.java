package pl.groupbuy.auth.web;

import java.time.Instant;
import java.util.UUID;

import pl.groupbuy.auth.persistence.User;

/** User account as returned by the API (never the password hash). */
public record UserDto(UUID id, String email, String displayName, Instant createdAt) {

    static UserDto from(User user) {
        return new UserDto(user.getId(), user.getEmail(), user.getDisplayName(), user.getCreatedAt());
    }
}
