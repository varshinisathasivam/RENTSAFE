import type { ActivityLog, ApiResponse, UserRole } from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';

/**
 * Local API Integration Layer
 * ---------------------------
 * In production, replace these local storage operations with `fetch` / `axios`
 * calls pointing to the Spring Boot REST API (e.g., `/api/v1/...`) without
 * changing UI components.
 */
export function ok<T>(data: T, message?: string): ApiResponse<T> {
  return { success: true, data, message };
}

export function fail<T>(message: string, fallback: T): ApiResponse<T> {
  return { success: false, data: fallback, message };
}

export function logActivity(
  action: string,
  entityType: ActivityLog['entityType'],
  entityId: string,
  actorName: string,
  actorRole: UserRole
): void {
  const existing = readStorage<ActivityLog[]>(STORAGE_KEYS.ACTIVITIES, []);
  const entry: ActivityLog = {
    id: generateId('act'),
    action,
    entityType,
    entityId,
    actorName,
    actorRole,
    timestamp: new Date().toISOString(),
  };
  writeStorage(STORAGE_KEYS.ACTIVITIES, [entry, ...existing].slice(0, 50));
}

export function getRecentActivities(): ActivityLog[] {
  return readStorage<ActivityLog[]>(STORAGE_KEYS.ACTIVITIES, []);
}
