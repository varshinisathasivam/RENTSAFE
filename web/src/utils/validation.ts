import type { UserRole } from '../types';

export const ALLOWED_IMAGE_MIME_TYPES = [
  'image/jpeg',
  'image/png',
  'image/webp',
  'image/gif',
  'image/svg+xml',
] as const;

export const MAX_IMAGE_FILE_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB

export function sanitizeText(value: string, maxLength = 500): string {
  return value
    .replace(/[\u0000-\u001F\u007F]/g, '')
    .trim()
    .slice(0, maxLength);
}

export function isValidEmail(email: string): boolean {
  const normalized = email.trim().toLowerCase();
  if (!normalized || normalized.length > 254) return false;
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalized);
}

export function validatePassword(password: string): { valid: boolean; error?: string } {
  if (!password) return { valid: false, error: 'Password is required.' };
  if (password.length < 6) {
    return { valid: false, error: 'Password must be at least 6 characters.' };
  }
  if (password.length > 128) {
    return { valid: false, error: 'Password must be 128 characters or fewer.' };
  }
  return { valid: true };
}

export function validateImageFile(
  mimeType: string,
  sizeBytes: number
): { valid: boolean; error?: string } {
  if (
    !ALLOWED_IMAGE_MIME_TYPES.includes(
      mimeType as (typeof ALLOWED_IMAGE_MIME_TYPES)[number]
    )
  ) {
    return {
      valid: false,
      error: 'Unsupported image format. Use JPEG, PNG, WebP, GIF, or SVG.',
    };
  }
  if (sizeBytes <= 0) {
    return { valid: false, error: 'Selected image file appears to be empty.' };
  }
  if (sizeBytes > MAX_IMAGE_FILE_SIZE_BYTES) {
    return {
      valid: false,
      error: 'Image file exceeds the 10 MB local demo limit.',
    };
  }
  return { valid: true };
}

export function hasAnyRole(role: UserRole, allowed: readonly UserRole[]): boolean {
  return allowed.includes(role);
}
