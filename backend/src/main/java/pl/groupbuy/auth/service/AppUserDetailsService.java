package pl.groupbuy.auth.service;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.persistence.UserRepository;

/**
 * Loads users for login by e-mail (06c). Being a {@link UserDetailsService} bean, it also replaces
 * Spring Boot's in-memory user with a generated password.
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(User.normalizeEmail(email))
                .map(AuthUser::of)
                .orElseThrow(() -> new UsernameNotFoundException("No user with the given e-mail"));
    }
}
