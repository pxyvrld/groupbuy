package pl.groupbuy.auth.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** @param email normalized e-mail ({@link User#normalizeEmail(String)}) */
    Optional<User> findByEmail(String email);

    /** @param email normalized e-mail ({@link User#normalizeEmail(String)}) */
    boolean existsByEmail(String email);
}
