package com.college.doccategorization.repository;

import com.college.doccategorization.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for the User entity.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /** Find user by email (used for login and duplicate-email check). */
    Optional<User> findByEmail(String email);

    /** Find user by username (used for login and duplicate-username check). */
    Optional<User> findByUsername(String username);

    /** Check whether an email is already registered. */
    boolean existsByEmail(String email);

    /** Check whether a username is already taken. */
    boolean existsByUsername(String username);

    /** Find user by Google provider ID (used in OAuth2 flow). */
    Optional<User> findByProviderId(String providerId);
}
