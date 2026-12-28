package com.rentsafe.auth.repository;

import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory {@link UserRepository} used until the shared relational database schema
 * is finalized with Teammate 2.
 */
@Repository
public class InMemoryUserRepository implements UserRepository {

    private final ConcurrentHashMap<String, User> usersById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> userIdByEmail = new ConcurrentHashMap<>();

    @Override
    public User save(User user) {
        String emailKey = normalizeEmail(user.email());
        User existing = usersById.put(user.id(), user);
        if (existing != null) {
            userIdByEmail.remove(normalizeEmail(existing.email()), existing.id());
        }
        userIdByEmail.put(emailKey, user.id());
        return user;
    }

    @Override
    public Optional<User> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(usersById.get(id));
    }

    @Override
    public Optional<User> findByEmailIgnoreCase(String email) {
        if (email == null) {
            return Optional.empty();
        }
        String id = userIdByEmail.get(normalizeEmail(email));
        return id == null ? Optional.empty() : findById(id);
    }

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        return email != null && userIdByEmail.containsKey(normalizeEmail(email));
    }

    @Override
    public List<User> findAll() {
        List<User> list = new ArrayList<>(usersById.values());
        list.sort(Comparator.comparing(User::createdAt));
        return list;
    }

    @Override
    public List<User> findByRole(UserRole role) {
        return usersById.values().stream()
                .filter(user -> user.role() == role)
                .sorted(Comparator.comparing(User::createdAt))
                .toList();
    }

    public void clear() {
        usersById.clear();
        userIdByEmail.clear();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
