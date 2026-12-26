import { MOCK_MAINTENANCE } from '../data/mockMaintenance';
import type { ApiResponse, MaintenanceRequest, MaintenanceStatus, User } from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function ensureSeeded(): MaintenanceRequest[] {
  const existing = readStorage<MaintenanceRequest[] | null>(STORAGE_KEYS.MAINTENANCE, null);
  if (existing === null) {
    writeStorage(STORAGE_KEYS.MAINTENANCE, MOCK_MAINTENANCE);
    return MOCK_MAINTENANCE;
  }
  return existing;
}

export const maintenanceService = {
  list(): ApiResponse<MaintenanceRequest[]> {
    return ok(
      ensureSeeded().sort(
        (a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
      )
    );
  },

  create(
    payload: Omit<MaintenanceRequest, 'id' | 'status' | 'comments' | 'createdAt' | 'updatedAt'>,
    actor: User
  ): ApiResponse<MaintenanceRequest> {
    const list = ensureSeeded();
    const now = new Date().toISOString();
    const req: MaintenanceRequest = {
      ...payload,
      id: generateId('maint'),
      status: 'Pending',
      comments: [],
      createdAt: now,
      updatedAt: now,
    };
    writeStorage(STORAGE_KEYS.MAINTENANCE, [req, ...list]);
    logActivity(
      `Created maintenance request "${req.title}"`,
      'maintenance',
      req.id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['manager', 'owner'],
      type: 'maintenance',
      title: 'New Maintenance Request',
      message: `${req.title} at ${req.propertyName} (${req.roomName}) — Priority: ${req.priority}`,
      link: '/maintenance',
    });
    return ok(req, 'Maintenance request submitted.');
  },

  updateStatus(
    id: string,
    status: MaintenanceStatus,
    actor: User,
    assignedManager?: { id: string; name: string }
  ): ApiResponse<MaintenanceRequest | null> {
    const list = ensureSeeded();
    const idx = list.findIndex((m) => m.id === id);
    if (idx === -1) return fail('Maintenance request not found.', null);
    const prev = list[idx];
    const updatedItem: MaintenanceRequest = {
      ...prev,
      status,
      assignedManagerId: assignedManager?.id ?? prev.assignedManagerId,
      assignedManagerName: assignedManager?.name ?? prev.assignedManagerName,
      updatedAt: new Date().toISOString(),
    };
    const updatedList = [...list];
    updatedList[idx] = updatedItem;
    writeStorage(STORAGE_KEYS.MAINTENANCE, updatedList);
    logActivity(
      `Updated maintenance "${prev.title}" to ${status}`,
      'maintenance',
      id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner', 'manager'],
      type: 'maintenance',
      title: 'Maintenance Status Updated',
      message: `"${prev.title}" is now marked ${status}.`,
      link: '/maintenance',
    });
    return ok(updatedItem, `Status updated to ${status}.`);
  },

  addComment(id: string, text: string, actor: User): ApiResponse<MaintenanceRequest | null> {
    const list = ensureSeeded();
    const idx = list.findIndex((m) => m.id === id);
    if (idx === -1) return fail('Maintenance request not found.', null);
    const prev = list[idx];
    const updatedItem: MaintenanceRequest = {
      ...prev,
      comments: [
        ...prev.comments,
        {
          id: generateId('mc'),
          authorId: actor.id,
          authorName: actor.name,
          authorRole: actor.role,
          text: text.trim(),
          createdAt: new Date().toISOString(),
        },
      ],
      updatedAt: new Date().toISOString(),
    };
    const updatedList = [...list];
    updatedList[idx] = updatedItem;
    writeStorage(STORAGE_KEYS.MAINTENANCE, updatedList);
    logActivity(`Commented on "${prev.title}"`, 'maintenance', id, actor.name, actor.role);
    return ok(updatedItem, 'Comment added.');
  },
};
