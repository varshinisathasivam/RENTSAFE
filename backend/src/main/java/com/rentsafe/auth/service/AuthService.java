package com.rentsafe.auth.service;

import com.rentsafe.audit.model.AuditEntityType;
import com.rentsafe.audit.service.AuditLogService;
import com.rentsafe.auth.dto.AuthResponse;
import com.rentsafe.auth.dto.ForgotPasswordRequest;
import com.rentsafe.auth.dto.LoginRequest;
import com.rentsafe.auth.dto.RegisterRequest;
import com.rentsafe.auth.dto.ResetPasswordRequest;
import com.rentsafe.auth.dto.UserDto;
import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.UserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.auth.security.JwtService;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ConflictException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.UnauthorizedException;
import com.rentsafe.common.util.TextSanitizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;
    private final AuditLogService auditLogService;
    private final long resetExpirationMinutes;
    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, PasswordResetEntry> resetTokens = new ConcurrentHashMap<>();

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenRevocationService tokenRevocationService,
            long resetExpirationMinutes) {
        this(userRepository, passwordEncoder, jwtService, tokenRevocationService, null, resetExpirationMinutes);
    }

    @Autowired
    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenRevocationService tokenRevocationService,
            AuditLogService auditLogService,
            @Value("${app.security.password-reset.expiration-minutes:30}") long resetExpirationMinutes) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenRevocationService = tokenRevocationService;
        this.auditLogService = auditLogService;
        this.resetExpirationMinutes = resetExpirationMinutes;
    }

    public AuthResponse register(RegisterRequest request) {
        String cleanName = TextSanitizer.sanitize(request.name(), 120);
        if (cleanName.isBlank()) {
            throw new BadRequestException("Full name is required.");
        }

        UserRole role = request.role() == null ? UserRole.TENANT : request.role();
        if (role == UserRole.ADMIN) {
            throw new ForbiddenException("Self-registration as admin is not allowed.");
        }

        String normalizedEmail = TextSanitizer.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User(
                "usr-" + UUID.randomUUID(),
                cleanName,
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                role,
                TextSanitizer.sanitize(request.phoneCountryCode(), 4).toUpperCase(Locale.ROOT),
                TextSanitizer.sanitize(request.phoneCallingCode(), 8),
                TextSanitizer.sanitize(request.phone(), 32),
                null,
                "",
                Instant.now(),
                NotificationPreferences.defaults(),
                PrivacySettings.defaults()
        );

        userRepository.save(user);
        recordAudit(user.id(), user.name(), user.role(), "Registered account (" + user.role().getValue() + ")", user.id());
        JwtService.IssuedToken issued = jwtService.generateToken(user);
        return AuthResponse.bearer(issued.token(), issued.expiresInSeconds(), UserDto.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = TextSanitizer.normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(u -> passwordEncoder.matches(request.password(), u.passwordHash()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        JwtService.IssuedToken issued = jwtService.generateToken(user);
        recordAudit(user.id(), user.name(), user.role(), "Signed in", user.id());
        return AuthResponse.bearer(issued.token(), issued.expiresInSeconds(), UserDto.from(user));
    }

    public void logout(AuthenticatedUser principal) {
        if (principal != null) {
            tokenRevocationService.revoke(principal.tokenId(), principal.tokenExpiration());
            String actorName = userRepository.findById(principal.id()).map(User::name).orElse(principal.email());
            recordAudit(principal.id(), actorName, principal.role(), "Signed out", principal.id());
        }
    }

    /**
     * Generates a single-use password reset token if the account exists.
     * Always returns a generic response to callers to prevent email enumeration.
     * Email delivery is intentionally deferred until an SMTP/notification provider is approved.
     */
    public Optional<String> initiatePasswordReset(ForgotPasswordRequest request) {
        cleanupExpiredResetTokens();
        String normalizedEmail = TextSanitizer.normalizeEmail(request.email());
        Optional<User> match = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (match.isEmpty()) {
            return Optional.empty();
        }

        String userId = match.get().id();
        // Invalidate any previously issued reset tokens for this user so only the latest token is valid.
        invalidateResetTokensForUser(userId);

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String hashedToken = sha256Hex(rawToken);
        Instant expiresAt = Instant.now().plusSeconds(resetExpirationMinutes * 60);

        resetTokens.put(hashedToken, new PasswordResetEntry(userId, expiresAt));
        return Optional.of(rawToken);
    }

    public void resetPassword(ResetPasswordRequest request) {
        cleanupExpiredResetTokens();
        String hashedToken = sha256Hex(request.token().trim());
        PasswordResetEntry entry = resetTokens.remove(hashedToken);

        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("Invalid or expired password reset token.");
        }

        User user = userRepository.findById(entry.userId())
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token."));

        userRepository.save(user.withPasswordHash(passwordEncoder.encode(request.newPassword())));
        invalidateResetTokensForUser(user.id());
        recordAudit(user.id(), user.name(), user.role(), "Completed password reset", user.id());
    }

    private void invalidateResetTokensForUser(String userId) {
        resetTokens.entrySet().removeIf(e -> userId.equals(e.getValue().userId()));
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.AUTH, entityId);
        }
    }

    private void cleanupExpiredResetTokens() {
        Instant now = Instant.now();
        resetTokens.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", ex);
        }
    }

    private record PasswordResetEntry(String userId, Instant expiresAt) {
    }
}
