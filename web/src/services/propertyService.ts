import { MOCK_PROPERTIES } from '../data/mockProperties';
import type { ApiResponse, Property, User } from '../types';
import { createLocalPlaceholderImage } from '../utils/formatters';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';

function ensureSeeded(): Property[] {
  const existing = readStorage<Property[] | null>(STORAGE_KEYS.PROPERTIES, null);
  if (!Array.isArray(existing)) {
    writeStorage(STORAGE_KEYS.PROPERTIES, MOCK_PROPERTIES);
    return MOCK_PROPERTIES;
  }
  return existing;
}

function canManageProperties(user: User): boolean {
  return user.role === 'owner' || user.role === 'manager' || user.role === 'admin';
}

function normalizeKey(value: string): string {
  return value.trim().toLowerCase().replace(/\s+/g, ' ');
}

function validatePropertyFields(input: {
  name: string;
  address: string;
  city: string;
  rooms: number;
  totalUnits: number;
  availableUnits: number;
  monthlyRentDefault: number;
}): string | null {
  if (!input.name.trim()) return 'Property name is required.';
  if (!input.address.trim()) return 'Street address is required.';
  if (!input.city.trim()) return 'City is required.';
  if (!Number.isFinite(input.rooms) || input.rooms < 1) {
    return 'Number of rooms must be at least 1.';
  }
  if (!Number.isFinite(input.totalUnits) || input.totalUnits < 1) {
    return 'Total units must be at least 1.';
  }
  if (
    !Number.isFinite(input.availableUnits) ||
    input.availableUnits < 0 ||
    input.availableUnits > input.totalUnits
  ) {
    return 'Available units must be between 0 and total units.';
  }
  if (!Number.isFinite(input.monthlyRentDefault) || input.monthlyRentDefault <= 0) {
    return 'Default monthly rent must be greater than zero.';
  }
  return null;
}

export const propertyService = {
  list(): ApiResponse<Property[]> {
    return ok(ensureSeeded());
  },

  getById(id: string): ApiResponse<Property | null> {
    const prop = ensureSeeded().find((p) => p.id === id) ?? null;
    if (!prop) return fail('Property not found.', null);
    return ok(prop);
  },

  create(
    payload: Omit<Property, 'id' | 'createdAt' | 'imageUrl'> & { imageUrl?: string },
    actor: User
  ): ApiResponse<Property> {
    if (!canManageProperties(actor)) {
      return fail('You do not have permission to add properties.', {} as Property);
    }

    const validationError = validatePropertyFields(payload);
    if (validationError) {
      return fail(validationError, {} as Property);
    }

    const list = ensureSeeded();
    const isDuplicate = list.some(
      (p) =>
        normalizeKey(p.name) === normalizeKey(payload.name) &&
        normalizeKey(p.address) === normalizeKey(payload.address) &&
        normalizeKey(p.city) === normalizeKey(payload.city)
    );
    if (isDuplicate) {
      return fail('A property with the same name, address, and city already exists.', {} as Property);
    }

    const newProp: Property = {
      ...payload,
      name: payload.name.trim(),
      address: payload.address.trim(),
      city: payload.city.trim(),
      id: generateId('prop'),
      imageUrl:
        payload.imageUrl ||
        createLocalPlaceholderImage(payload.name, `${payload.address}, ${payload.city}`),
      createdAt: new Date().toISOString(),
    };
    writeStorage(STORAGE_KEYS.PROPERTIES, [newProp, ...list]);
    logActivity(`Added property "${newProp.name}"`, 'property', newProp.id, actor.name, actor.role);
    return ok(newProp, 'Property created successfully.');
  },

  update(id: string, patch: Partial<Property>, actor: User): ApiResponse<Property | null> {
    if (!canManageProperties(actor)) {
      return fail('You do not have permission to update properties.', null);
    }

    const list = ensureSeeded();
    const idx = list.findIndex((p) => p.id === id);
    if (idx === -1) return fail('Property not found.', null);

    const existing = list[idx];
    const updatedProp: Property = {
      ...existing,
      ...patch,
      id: existing.id,
      createdAt: existing.createdAt,
      imageUrl: patch.imageUrl || existing.imageUrl,
    };

    const validationError = validatePropertyFields(updatedProp);
    if (validationError) {
      return fail(validationError, null);
    }

    const isDuplicate = list.some(
      (p) =>
        p.id !== id &&
        normalizeKey(p.name) === normalizeKey(updatedProp.name) &&
        normalizeKey(p.address) === normalizeKey(updatedProp.address) &&
        normalizeKey(p.city) === normalizeKey(updatedProp.city)
    );
    if (isDuplicate) {
      return fail('Another property with the same name, address, and city already exists.', null);
    }

    const updatedList = [...list];
    updatedList[idx] = updatedProp;
    writeStorage(STORAGE_KEYS.PROPERTIES, updatedList);
    logActivity(`Updated property "${updatedProp.name}"`, 'property', id, actor.name, actor.role);
    return ok(updatedProp, 'Property updated successfully.');
  },

  remove(id: string, actor: User): ApiResponse<boolean> {
    if (!canManageProperties(actor)) {
      return fail('You do not have permission to delete properties.', false);
    }

    const list = ensureSeeded();
    const target = list.find((p) => p.id === id);
    if (!target) return fail('Property not found.', false);
    writeStorage(
      STORAGE_KEYS.PROPERTIES,
      list.filter((p) => p.id !== id)
    );
    logActivity(`Deleted property "${target.name}"`, 'property', id, actor.name, actor.role);
    return ok(true, 'Property deleted.');
  },
};
