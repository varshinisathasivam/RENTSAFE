import { MOCK_USERS } from '../data/mockUsers';
import type { ApiResponse, User, UserRole } from '../types';
import { generateId, readStorage, removeStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';

function ensureUsersSeeded(): User[] {
  const existing = readStorage<User[] | null>(STORAGE_KEYS.USERS, null);
  if (existing === null) {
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
    if (!sessionUserId) return null;
    const users = ensureUsersSeeded();
    return users.find((u) => u.id === sessionUserId) ?? null;
  },

  login(email: string, password: string): ApiResponse<User | null> {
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
    const users = ensureUsersSeeded();
    const normalized = payload.email.trim().toLowerCase();
    if (users.some((u) => u.email.toLowerCase() === normalized)) {
      return fail('An account with this email already exists in local demo storage.', null);
    }

    const newUser: User = {
      id: generateId('usr'),
      name: payload.name.trim(),
      email: normalized,
      password: payload.password,
      role: payload.role,
      phoneCountryCode: payload.phoneCountryCode,
      phoneCallingCode: payload.phoneCallingCode,
      phone: payload.phone.trim(),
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
    logActivity(`Registered new demo account (${newUser.role})`, 'auth', newUser.id, newUser.name, newUser.role);
    return ok(newUser, 'Demo account created and signed in.');
  },

  resetPasswordDemo(email: string, newPassword: string): ApiResponse<boolean> {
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

  changePassword(userId: string, currentPassword: string, newPassword: string): ApiResponse<boolean> {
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
    const updatedUser: User = { ...users[idx], ...patch, id: users[idx].id };
    const updated = [...users];
    updated[idx] = updatedUser;
    writeStorage(STORAGE_KEYS.USERS, updated);
    logActivity('Updated profile & preferences', 'auth', updatedUser.id, updatedUser.name, updatedUser.role);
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
