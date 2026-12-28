package com.rentsafe.auth.repository;

import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for users.
 * Replaced with a Spring Data JPA adapter once Teammate 2 finalizes the database engine and schema.
 */
public interface UserRepository {

    User save(User user);

    Optional<User> findById(String id);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findAll();

    List<User> findByRole(UserRole role);
}
