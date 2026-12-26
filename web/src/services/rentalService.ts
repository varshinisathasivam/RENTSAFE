import { MOCK_RENTALS } from '../data/mockRentals';
import type { ApiResponse, Rental, User } from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function ensureSeeded(): Rental[] {
  const existing = readStorage<Rental[] | null>(STORAGE_KEYS.RENTALS, null);
  if (existing === null) {
    writeStorage(STORAGE_KEYS.RENTALS, MOCK_RENTALS);
    return MOCK_RENTALS;
  }
  return existing;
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

  create(payload: Omit<Rental, 'id' | 'createdAt'>, actor: User): ApiResponse<Rental> {
    const list = ensureSeeded();
    const newRental: Rental = {
      ...payload,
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
    const list = ensureSeeded();
    const idx = list.findIndex((r) => r.id === id);
    if (idx === -1) return fail('Rental not found.', null);
    const updatedRental: Rental = { ...list[idx], ...patch, id };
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
    const res = this.update(id, { status: 'Ended', endDate: new Date().toISOString().slice(0, 10) }, actor);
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
