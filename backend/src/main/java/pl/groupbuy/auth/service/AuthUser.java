package pl.groupbuy.auth.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import pl.groupbuy.auth.persistence.User;

/**
 * User as seen by Spring Security during login. Every user has the fixed role {@code ROLE_USER}
 * (D03, D21).
 */
public record AuthUser(UUID id, String email, String passwordHash) implements UserDetails {

    public static final List<GrantedAuthority> AUTHORITIES = List.of(new SimpleGrantedAuthority("ROLE_USER"));

    static AuthUser of(User user) {
        return new AuthUser(user.getId(), user.getEmail(), user.getPasswordHash());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return AUTHORITIES;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String toString() {
        return "AuthUser[id=" + id + "]";
    }
}
