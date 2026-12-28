package com.rentsafe.auth.controller;

import com.rentsafe.auth.dto.ChangePasswordRequest;
import com.rentsafe.auth.dto.UpdateProfileRequest;
import com.rentsafe.auth.dto.UserDto;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.auth.service.UserService;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.exception.BadRequestException;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserDto> getCurrentUser(@AuthenticationPrincipal AuthenticatedUser principal) {
        return ApiResponse.ok(userService.getProfile(principal.id()));
    }

    @PatchMapping("/me")
    public ApiResponse<UserDto> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok(
                userService.updateProfile(principal.id(), request),
                "Profile updated successfully."
        );
    }

    @PostMapping("/me/change-password")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(principal.id(), request);
        return ApiResponse.ok(null, "Password updated successfully.");
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ADMIN')")
    public ApiResponse<List<UserDto>> listUsers(@RequestParam(required = false) String role) {
        UserRole parsedRole = null;
        if (role != null && !role.isBlank()) {
            try {
                parsedRole = UserRole.fromValue(role);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Unsupported user role: " + role);
            }
        }
        return ApiResponse.ok(userService.listUsers(parsedRole));
    }
}
