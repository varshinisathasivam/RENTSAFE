package com.rentsafe.auth.service;

import com.rentsafe.auth.dto.ChangePasswordRequest;
import com.rentsafe.auth.dto.UpdateProfileRequest;
import com.rentsafe.auth.dto.UserDto;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.UserRepository;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.common.util.TextSanitizer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserDto getProfile(String userId) {
        return UserDto.from(requireUser(userId));
    }

    public UserDto updateProfile(String userId, UpdateProfileRequest request) {
        User existing = requireUser(userId);

        String nextName = existing.name();
        if (request.name() != null) {
            String sanitized = TextSanitizer.sanitize(request.name(), 120);
            if (!sanitized.isBlank()) {
                nextName = sanitized;
            }
        }

        String nextCountryCode = request.phoneCountryCode() != null
                ? TextSanitizer.sanitize(request.phoneCountryCode(), 4).toUpperCase(Locale.ROOT)
                : existing.phoneCountryCode();

        String nextCallingCode = request.phoneCallingCode() != null
                ? TextSanitizer.sanitize(request.phoneCallingCode(), 8)
                : existing.phoneCallingCode();

        String nextPhone = request.phone() != null
                ? TextSanitizer.sanitize(request.phone(), 32)
                : existing.phone();

        String nextAvatarUrl = request.avatarUrl() != null
                ? validateAvatarUrl(request.avatarUrl())
                : existing.avatarUrl();

        String nextBio = request.bio() != null
                ? TextSanitizer.sanitize(request.bio(), 500)
                : existing.bio();

        User updated = existing.withProfileUpdates(
                nextName,
                nextCountryCode,
                nextCallingCode,
                nextPhone,
                nextAvatarUrl,
                nextBio,
                request.notificationPreferences() != null
                        ? request.notificationPreferences()
                        : existing.notificationPreferences(),
                request.privacySettings() != null
                        ? request.privacySettings()
                        : existing.privacySettings()
        );

        return UserDto.from(userRepository.save(updated));
    }

    public void changePassword(String userId, ChangePasswordRequest request) {
        User existing = requireUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), existing.passwordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw new BadRequestException("New password must be different from your current password.");
        }
        userRepository.save(existing.withPasswordHash(passwordEncoder.encode(request.newPassword())));
    }

    public List<UserDto> listUsers(UserRole role) {
        List<User> users = role == null
                ? userRepository.findAll()
                : userRepository.findByRole(role);
        return users.stream().map(UserDto::from).toList();
    }

    private User requireUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private String validateAvatarUrl(String rawUrl) {
        String cleaned = TextSanitizer.sanitize(rawUrl, 501);
        if (cleaned.isEmpty()) {
            return "";
        }
        if (cleaned.length() > 500) {
            throw new BadRequestException("Avatar URL must not exceed 500 characters.");
        }
        try {
            URI uri = new URI(cleaned);
            String scheme = uri.getScheme();
            if (scheme == null
                    || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null
                    || uri.getHost().isBlank()) {
                throw new BadRequestException("Avatar URL must be a valid http or https URL.");
            }
            return cleaned;
        } catch (URISyntaxException ex) {
            throw new BadRequestException("Avatar URL must be a valid http or https URL.");
        }
    }
}
