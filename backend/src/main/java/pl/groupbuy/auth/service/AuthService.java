package pl.groupbuy.auth.service;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.persistence.UserRepository;

/** Registration and lookup of user accounts. */
@Service
public class AuthService {

    private static final String EMAIL_UNIQUE_CONSTRAINT = "uk_users_email";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /**
     * Creates an account. The e-mail is normalized (trimmed, lower case) and the display name trimmed.
     *
     * @throws EmailTakenException if an account with this e-mail already exists
     */
    @Transactional
    public User register(String email, String displayName, String rawPassword) {
        String normalizedEmail = User.normalizeEmail(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailTakenException();
        }
        // Microseconds: the precision of timestamptz, so the response matches what is stored.
        User user = new User(normalizedEmail, passwordEncoder.encode(rawPassword), displayName.strip(),
                clock.instant().truncatedTo(ChronoUnit.MICROS));
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent registration with the same e-mail passed the check above.
            if (isEmailUniqueViolation(ex)) {
                throw new EmailTakenException();
            }
            throw ex;
        }
    }

    /**
     * @throws InvalidTokenException if the user does not exist (the token outlived the account)
     */
    @Transactional(readOnly = true)
    public User getUser(UUID id) {
        return users.findById(id).orElseThrow(() -> new InvalidTokenException("Token refers to an unknown user"));
    }

    private static boolean isEmailUniqueViolation(DataIntegrityViolationException ex) {
        String message = ex.getMostSpecificCause().getMessage();
        return message != null && message.contains(EMAIL_UNIQUE_CONSTRAINT);
    }
}
