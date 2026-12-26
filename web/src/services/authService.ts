import { MOCK_USERS } from '../data/mockUsers';
import type { ApiResponse, User, UserRole } from '../types';
import { generateId, readStorage, removeStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { isValidEmail, sanitizeText, validatePassword } from '../utils/validation';
import { fail, logActivity, ok } from './apiClient';

function ensureUsersSeeded(): User[] {
  const existing = readStorage<User[] | null>(STORAGE_KEYS.USERS, null);
  if (!Array.isArray(existing) || existing.length === 0) {
    writeStorage(STORAGE_KEYS.USERS, MOCK_USERS);
    return MOCK_USERS;
  }
  return existing;
}

export const authService = {
  getAllUsers(): User[] {
    return ensureUsersSeeded();
  },

  getUsersByRole(role: UserRole): User[] {
    return ensureUsersSeeded().filter((u) => u.role === role);
  },

  getCurrentUser(): User | null {
    const sessionUserId = readStorage<string | null>(STORAGE_KEYS.SESSION, null);
    if (!sessionUserId || typeof sessionUserId !== 'string') return null;
    const users = ensureUsersSeeded();
    const match = users.find((u) => u.id === sessionUserId) ?? null;
    if (!match) {
      // Clean up stale or tampered session ID
      removeStorage(STORAGE_KEYS.SESSION);
    }
    return match;
  },

  login(email: string, password: string): ApiResponse<User | null> {
    if (!isValidEmail(email) || !password) {
      return fail('Please enter a valid email address and password.', null);
    }
    const users = ensureUsersSeeded();
    const normalized = email.trim().toLowerCase();
    const user = users.find((u) => u.email.toLowerCase() === normalized);

    if (!user || user.password !== password) {
      return fail('Invalid email or password. Try one of the demo accounts below.', null);
    }

    writeStorage(STORAGE_KEYS.SESSION, user.id);
    logActivity(`Signed in as ${user.name}`, 'auth', user.id, user.name, user.role);
    return ok(user, `Welcome back, ${user.name}!`);
  },

  loginAsDemoRole(role: UserRole): ApiResponse<User | null> {
    const users = ensureUsersSeeded();
    const user = users.find((u) => u.role === role);
    if (!user) return fail(`No demo user found for role ${role}`, null);
    writeStorage(STORAGE_KEYS.SESSION, user.id);
    logActivity(`Demo login as ${user.role}`, 'auth', user.id, user.name, user.role);
    return ok(user, `Signed in with demo ${role} account.`);
  },

  register(payload: {
    name: string;
    email: string;
    password: string;
    role: UserRole;
    phoneCountryCode: string;
    phoneCallingCode: string;
    phone: string;
  }): ApiResponse<User | null> {
    const cleanName = sanitizeText(payload.name, 120);
    if (!cleanName) {
      return fail('Full name is required.', null);
    }
    if (!isValidEmail(payload.email)) {
      return fail('Please enter a valid email address.', null);
    }
    const pwCheck = validatePassword(payload.password);
    if (!pwCheck.valid) {
      return fail(pwCheck.error || 'Invalid password.', null);
    }
    // Prevent self-registration as admin in demo mode
    const safeRole: UserRole =
      payload.role === 'owner' || payload.role === 'manager' ? payload.role : 'tenant';

    const users = ensureUsersSeeded();
    const normalized = payload.email.trim().toLowerCase();
    if (users.some((u) => u.email.toLowerCase() === normalized)) {
      return fail('An account with this email already exists in local demo storage.', null);
    }

    const newUser: User = {
      id: generateId('usr'),
      name: cleanName,
      email: normalized,
      password: payload.password,
      role: safeRole,
      phoneCountryCode: sanitizeText(payload.phoneCountryCode, 4).toUpperCase(),
      phoneCallingCode: sanitizeText(payload.phoneCallingCode, 8),
      phone: sanitizeText(payload.phone, 32),
      bio: '',
      createdAt: new Date().toISOString(),
      notificationPreferences: {
        inspectionReminders: true,
        maintenanceUpdates: true,
        rentalAlerts: true,
        acknowledgementAlerts: true,
      },
      privacySettings: {
        sharePhoneWithCounterparty: true,
        stripExifWarningAcknowledged: false,
        activityVisibility: 'team',
      },
    };

    writeStorage(STORAGE_KEYS.USERS, [...users, newUser]);
    writeStorage(STORAGE_KEYS.SESSION, newUser.id);
    logActivity(
      `Registered new demo account (${newUser.role})`,
      'auth',
      newUser.id,
      newUser.name,
      newUser.role
    );
    return ok(newUser, 'Demo account created and signed in.');
  },

  resetPasswordDemo(email: string, newPassword: string): ApiResponse<boolean> {
    if (!isValidEmail(email)) {
      return fail('Please enter a valid email address.', false);
    }
    const pwCheck = validatePassword(newPassword);
    if (!pwCheck.valid) {
      return fail(pwCheck.error || 'Invalid new password.', false);
    }
    const users = ensureUsersSeeded();
    const normalized = email.trim().toLowerCase();
    const idx = users.findIndex((u) => u.email.toLowerCase() === normalized);
    if (idx === -1) {
      return fail('No local demo account found for that email address.', false);
    }
    const updated = [...users];
    updated[idx] = { ...updated[idx], password: newPassword };
    writeStorage(STORAGE_KEYS.USERS, updated);
    return ok(true, 'Demo password updated in LocalStorage.');
  },

  changePassword(
    userId: string,
    currentPassword: string,
    newPassword: string
  ): ApiResponse<boolean> {
    const pwCheck = validatePassword(newPassword);
    if (!pwCheck.valid) {
      return fail(pwCheck.error || 'Invalid new password.', false);
    }
    if (currentPassword === newPassword) {
      return fail('New password must be different from your current password.', false);
    }
    const users = ensureUsersSeeded();
    const idx = users.findIndex((u) => u.id === userId);
    if (idx === -1) return fail('User not found.', false);
    if (users[idx].password !== currentPassword) {
      return fail('Current password is incorrect.', false);
    }
    const updated = [...users];
    updated[idx] = { ...updated[idx], password: newPassword };
    writeStorage(STORAGE_KEYS.USERS, updated);
    return ok(true, 'Password updated successfully.');
  },

  updateProfile(userId: string, patch: Partial<User>): ApiResponse<User | null> {
    const users = ensureUsersSeeded();
    const idx = users.findIndex((u) => u.id === userId);
    if (idx === -1) return fail('User not found.', null);

    const existing = users[idx];
    // Prevent privilege escalation and immutable field overwrites via profile updates
    const updatedUser: User = {
      ...existing,
      name: patch.name !== undefined ? sanitizeText(patch.name, 120) || existing.name : existing.name,
      phone: patch.phone !== undefined ? sanitizeText(patch.phone, 32) : existing.phone,
      phoneCountryCode:
        patch.phoneCountryCode !== undefined
          ? sanitizeText(patch.phoneCountryCode, 4).toUpperCase()
          : existing.phoneCountryCode,
      phoneCallingCode:
        patch.phoneCallingCode !== undefined
          ? sanitizeText(patch.phoneCallingCode, 8)
          : existing.phoneCallingCode,
      bio: patch.bio !== undefined ? sanitizeText(patch.bio, 500) : existing.bio,
      avatarUrl: patch.avatarUrl !== undefined ? patch.avatarUrl : existing.avatarUrl,
      notificationPreferences:
        patch.notificationPreferences ?? existing.notificationPreferences,
      privacySettings: patch.privacySettings ?? existing.privacySettings,
      // Explicitly preserve immutable identity & role fields
      id: existing.id,
      email: existing.email,
      role: existing.role,
      password: existing.password,
      createdAt: existing.createdAt,
    };

    const updated = [...users];
    updated[idx] = updatedUser;
    writeStorage(STORAGE_KEYS.USERS, updated);
    logActivity(
      'Updated profile & preferences',
      'auth',
      updatedUser.id,
      updatedUser.name,
      updatedUser.role
    );
    return ok(updatedUser, 'Profile updated successfully.');
  },

  logout(): void {
    const user = this.getCurrentUser();
    if (user) {
      logActivity('Signed out', 'auth', user.id, user.name, user.role);
    }
    removeStorage(STORAGE_KEYS.SESSION);
  },
};
