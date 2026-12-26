import { MOCK_RENTALS } from '../data/mockRentals';
import type { ApiResponse, Rental, User } from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function ensureSeeded(): Rental[] {
  const existing = readStorage<Rental[] | null>(STORAGE_KEYS.RENTALS, null);
  if (!Array.isArray(existing)) {
    writeStorage(STORAGE_KEYS.RENTALS, MOCK_RENTALS);
    return MOCK_RENTALS;
  }
  return existing;
}

function canManageRentals(user: User): boolean {
  return user.role === 'owner' || user.role === 'manager' || user.role === 'admin';
}

function validateRentalFields(input: {
  propertyId: string;
  unitNumber: string;
  tenantId: string;
  startDate: string;
  endDate: string;
  monthlyRent: number;
  securityDeposit: number;
}): string | null {
  if (!input.propertyId.trim()) return 'Property is required.';
  if (!input.unitNumber.trim()) return 'Unit number is required.';
  if (!input.tenantId.trim()) return 'Tenant is required.';
  if (!input.startDate || !input.endDate) return 'Start and end dates are required.';
  const start = new Date(input.startDate).getTime();
  const end = new Date(input.endDate).getTime();
  if (Number.isNaN(start) || Number.isNaN(end)) return 'Rental dates must be valid.';
  if (end <= start) return 'End date must be after start date.';
  if (!Number.isFinite(input.monthlyRent) || input.monthlyRent <= 0) {
    return 'Monthly rent must be greater than zero.';
  }
  if (!Number.isFinite(input.securityDeposit) || input.securityDeposit < 0) {
    return 'Security deposit cannot be negative.';
  }
  return null;
}

export const rentalService = {
  list(): ApiResponse<Rental[]> {
    return ok(ensureSeeded());
  },

  listForUser(user: User): ApiResponse<Rental[]> {
    const all = ensureSeeded();
    if (user.role === 'tenant') {
      return ok(all.filter((r) => r.tenantId === user.id));
    }
    if (user.role === 'owner') {
      return ok(all.filter((r) => r.ownerId === user.id));
    }
    return ok(all);
  },

  getById(id: string): ApiResponse<Rental | null> {
    const item = ensureSeeded().find((r) => r.id === id) ?? null;
    if (!item) return fail('Rental not found.', null);
    return ok(item);
  },

  calculateTotalActiveDeposits(): number {
    return ensureSeeded()
      .filter((r) => r.status === 'Active' || r.status === 'Ending Soon')
      .reduce((sum, r) => sum + (Number.isFinite(r.securityDeposit) ? r.securityDeposit : 0), 0);
  },

  create(payload: Omit<Rental, 'id' | 'createdAt'>, actor: User): ApiResponse<Rental> {
    if (!canManageRentals(actor)) {
      return fail('You do not have permission to create rentals.', {} as Rental);
    }

    const validationError = validateRentalFields(payload);
    if (validationError) {
      return fail(validationError, {} as Rental);
    }

    const list = ensureSeeded();
    const unitKey = payload.unitNumber.trim().toLowerCase();
    const hasActiveConflict =
      payload.status !== 'Ended' &&
      list.some(
        (r) =>
          r.propertyId === payload.propertyId &&
          r.unitNumber.trim().toLowerCase() === unitKey &&
          r.status !== 'Ended'
      );
    if (hasActiveConflict) {
      return fail(
        `An active rental already exists for ${payload.propertyName} (${payload.unitNumber}).`,
        {} as Rental
      );
    }

    const newRental: Rental = {
      ...payload,
      unitNumber: payload.unitNumber.trim(),
      id: generateId('rent'),
      createdAt: new Date().toISOString(),
    };
    writeStorage(STORAGE_KEYS.RENTALS, [newRental, ...list]);
    logActivity(
      `Created rental for ${newRental.propertyName} (${newRental.unitNumber})`,
      'rental',
      newRental.id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner', 'manager'],
      type: 'rental',
      title: 'New Rental Agreement Created',
      message: `${newRental.tenantName} assigned to ${newRental.propertyName} (${newRental.unitNumber}).`,
      link: '/rentals',
    });
    return ok(newRental, 'Rental created successfully.');
  },

  update(id: string, patch: Partial<Rental>, actor: User): ApiResponse<Rental | null> {
    if (!canManageRentals(actor)) {
      return fail('You do not have permission to update rentals.', null);
    }

    const list = ensureSeeded();
    const idx = list.findIndex((r) => r.id === id);
    if (idx === -1) return fail('Rental not found.', null);

    const existing = list[idx];
    if (existing.status === 'Ended' && patch.status && patch.status !== 'Ended') {
      return fail('Ended rentals cannot be reopened directly. Create a new rental instead.', null);
    }

    const updatedRental: Rental = {
      ...existing,
      ...patch,
      id: existing.id,
      createdAt: existing.createdAt,
    };

    const validationError = validateRentalFields(updatedRental);
    if (validationError) {
      return fail(validationError, null);
    }

    const updated = [...list];
    updated[idx] = updatedRental;
    writeStorage(STORAGE_KEYS.RENTALS, updated);
    logActivity(
      `Updated rental ${updatedRental.propertyName} (${updatedRental.unitNumber})`,
      'rental',
      id,
      actor.name,
      actor.role
    );
    return ok(updatedRental, 'Rental updated successfully.');
  },

  endRental(id: string, actor: User): ApiResponse<Rental | null> {
    if (!canManageRentals(actor)) {
      return fail('You do not have permission to end rentals.', null);
    }
    const existing = this.getById(id).data;
    if (!existing) return fail('Rental not found.', null);
    if (existing.status === 'Ended') return fail('Rental is already ended.', existing);

    const today = new Date().toISOString().slice(0, 10);
    const safeEndDate =
      new Date(today).getTime() > new Date(existing.startDate).getTime() ? today : existing.endDate;

    const res = this.update(id, { status: 'Ended', endDate: safeEndDate }, actor);
    if (res.success && res.data) {
      notificationService.push({
        targetRoles: ['tenant', 'owner', 'manager'],
        type: 'rental',
        title: 'Rental Marked as Ended',
        message: `${res.data.propertyName} (${res.data.unitNumber}) lease has been ended.`,
        link: '/rentals',
      });
    }
    return res;
  },
};
