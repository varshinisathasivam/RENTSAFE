import { MOCK_NOTIFICATIONS } from '../data/mockNotifications';
import type { ApiResponse, AppNotification, NotificationType, UserRole } from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { ok } from './apiClient';

function ensureSeeded(): AppNotification[] {
  const current = readStorage<AppNotification[] | null>(STORAGE_KEYS.NOTIFICATIONS, null);
  if (current === null) {
    writeStorage(STORAGE_KEYS.NOTIFICATIONS, MOCK_NOTIFICATIONS);
    return MOCK_NOTIFICATIONS;
  }
  return current;
}

function notifyListeners(): void {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new Event('rentsafe:notifications-updated'));
  }
}

export const notificationService = {
  listForRole(role: UserRole, userId?: string): ApiResponse<AppNotification[]> {
    const all = ensureSeeded();
    const filtered = all
      .filter((n) => n.targetRoles.includes(role) && (!n.targetUserId || n.targetUserId === userId))
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
    return ok(filtered);
  },

  unreadCount(role: UserRole, userId?: string): number {
    return this.listForRole(role, userId).data.filter((n) => !n.read).length;
  },

  push(payload: {
    targetRoles: UserRole[];
    targetUserId?: string;
    type: NotificationType;
    title: string;
    message: string;
    link?: string;
  }): ApiResponse<AppNotification> {
    const all = ensureSeeded();
    const item: AppNotification = {
      id: generateId('notif'),
      ...payload,
      read: false,
      createdAt: new Date().toISOString(),
    };
    writeStorage(STORAGE_KEYS.NOTIFICATIONS, [item, ...all]);
    notifyListeners();
    return ok(item, 'Notification added.');
  },

  markAsRead(id: string): ApiResponse<AppNotification[]> {
    const all = ensureSeeded();
    const updated = all.map((n) => (n.id === id ? { ...n, read: true } : n));
    writeStorage(STORAGE_KEYS.NOTIFICATIONS, updated);
    notifyListeners();
    return ok(updated, 'Notification marked as read.');
  },

  markAllAsRead(role: UserRole): ApiResponse<AppNotification[]> {
    const all = ensureSeeded();
    const updated = all.map((n) => (n.targetRoles.includes(role) ? { ...n, read: true } : n));
    writeStorage(STORAGE_KEYS.NOTIFICATIONS, updated);
    notifyListeners();
    return ok(updated, 'All notifications marked as read.');
  },
};
