import type { MobileNotification, MobileNotificationCategory } from '../types';

export type MobileNotificationFilter = 'all' | 'unread' | MobileNotificationCategory;

export function appendUniqueNotification(
  list: MobileNotification[],
  payload: Omit<MobileNotification, 'id' | 'read' | 'createdAt'> & { createdAt?: string }
): MobileNotification[] {
  const duplicate = list.find(
    (n) =>
      !n.read &&
      (n.category || 'system') === (payload.category || 'system') &&
      n.title === payload.title &&
      n.message === payload.message &&
      (n.entityId || '') === (payload.entityId || '')
  );
  if (duplicate) return list;

  const entry: MobileNotification = {
    id: `n-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    title: payload.title,
    message: payload.message,
    category: payload.category || 'system',
    targetTab: payload.targetTab,
    entityId: payload.entityId,
    read: false,
    createdAt: payload.createdAt || new Date().toISOString().slice(0, 10),
  };
  return [entry, ...list];
}

export function filterMobileNotifications(
  list: MobileNotification[],
  filter: MobileNotificationFilter
): MobileNotification[] {
  switch (filter) {
    case 'unread':
      return list.filter((n) => !n.read);
    case 'all':
      return list;
    default:
      return list.filter((n) => (n.category || 'system') === filter);
  }
}

export function markAllMobileNotificationsRead(list: MobileNotification[]): MobileNotification[] {
  return list.map((n) => ({ ...n, read: true }));
}

export function deleteMobileNotification(
  list: MobileNotification[],
  id: string
): MobileNotification[] {
  return list.filter((n) => n.id !== id);
}
