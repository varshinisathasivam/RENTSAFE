const PREFIX = 'rentsafe_v1_';

export const STORAGE_KEYS = {
  USERS: `${PREFIX}users`,
  SESSION: `${PREFIX}session`,
  PROPERTIES: `${PREFIX}properties`,
  RENTALS: `${PREFIX}rentals`,
  INSPECTIONS: `${PREFIX}inspections`,
  EVIDENCE: `${PREFIX}evidence`,
  MAINTENANCE: `${PREFIX}maintenance`,
  DEPOSIT_CLAIMS: `${PREFIX}deposit_claims`,
  SETTLEMENTS: `${PREFIX}settlements`,
  AGREEMENTS: `${PREFIX}agreements`,
  NOTIFICATIONS: `${PREFIX}notifications`,
  ACTIVITIES: `${PREFIX}activities`,
  THEME: `${PREFIX}theme`,
} as const;

export function readStorage<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

export function writeStorage<T>(key: string, value: T): void {
  try {
    window.localStorage.setItem(key, JSON.stringify(value));
  } catch (err) {
    console.warn(`LocalStorage write failed for key "${key}":`, err);
  }
}

export function removeStorage(key: string): void {
  try {
    window.localStorage.removeItem(key);
  } catch {
    // ignore
  }
}

export function generateId(prefix: string): string {
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
}
