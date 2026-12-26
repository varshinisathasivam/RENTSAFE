import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import { STORAGE_KEYS } from '../utils/storage';
import { isValidEmail, sanitizeText, validateImageFile, validatePassword } from '../utils/validation';

describe('Auth Security & Input Validation', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('validates emails, passwords, image uploads, and sanitizes control characters', () => {
    expect(isValidEmail('tenant@rentsafe.demo')).toBe(true);
    expect(isValidEmail('invalid-email')).toBe(false);
    expect(isValidEmail('')).toBe(false);

    expect(validatePassword('12345').valid).toBe(false);
    expect(validatePassword('StrongPass1!').valid).toBe(true);

    expect(validateImageFile('image/png', 1024).valid).toBe(true);
    expect(validateImageFile('application/pdf', 1024).valid).toBe(false);
    expect(validateImageFile('image/jpeg', 0).valid).toBe(false);
    expect(validateImageFile('image/jpeg', 20 * 1024 * 1024).valid).toBe(false);

    expect(sanitizeText('  Hello\u0000World  ')).toBe('HelloWorld');
  });

  it('cleans up stale or tampered session IDs in LocalStorage', () => {
    window.localStorage.setItem(STORAGE_KEYS.SESSION, JSON.stringify('non-existent-id'));
    expect(authService.getCurrentUser()).toBeNull();
    expect(window.localStorage.getItem(STORAGE_KEYS.SESSION)).toBeNull();
  });

  it('blocks privilege escalation via updateProfile and self-registration as admin', () => {
    const reg = authService.register({
      name: 'New User',
      email: 'newuser@rentsafe.demo',
      password: 'Password123!',
      role: 'admin',
      phoneCountryCode: 'IN',
      phoneCallingCode: '+91',
      phone: '9876543210',
    });
    expect(reg.success).toBe(true);
    expect(reg.data?.role).toBe('tenant');

    const updated = authService.updateProfile(reg.data!.id, {
      role: 'admin',
      email: 'spoofed@example.com',
      name: 'Updated Name',
    });
    expect(updated.data?.role).toBe('tenant');
    expect(updated.data?.email).toBe('newuser@rentsafe.demo');
    expect(updated.data?.name).toBe('Updated Name');
  });

  it('rejects reusing the same password during password change', () => {
    const user = authService.loginAsDemoRole('tenant').data!;
    const res = authService.changePassword(user.id, 'Password123!', 'Password123!');
    expect(res.success).toBe(false);
  });
});
