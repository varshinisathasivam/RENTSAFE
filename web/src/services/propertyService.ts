import { MOCK_PROPERTIES } from '../data/mockProperties';
import type { ApiResponse, Property, User } from '../types';
import { createLocalPlaceholderImage } from '../utils/formatters';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';

function ensureSeeded(): Property[] {
  const existing = readStorage<Property[] | null>(STORAGE_KEYS.PROPERTIES, null);
  if (existing === null) {
    writeStorage(STORAGE_KEYS.PROPERTIES, MOCK_PROPERTIES);
    return MOCK_PROPERTIES;
  }
  return existing;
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
    const list = ensureSeeded();
    const newProp: Property = {
      ...payload,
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
    const list = ensureSeeded();
    const idx = list.findIndex((p) => p.id === id);
    if (idx === -1) return fail('Property not found.', null);
    const updatedProp: Property = { ...list[idx], ...patch, id };
    const updatedList = [...list];
    updatedList[idx] = updatedProp;
    writeStorage(STORAGE_KEYS.PROPERTIES, updatedList);
    logActivity(`Updated property "${updatedProp.name}"`, 'property', id, actor.name, actor.role);
    return ok(updatedProp, 'Property updated successfully.');
  },

  remove(id: string, actor: User): ApiResponse<boolean> {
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
