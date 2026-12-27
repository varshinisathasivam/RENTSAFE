import { MOCK_EVIDENCE } from '../data/mockEvidence';
import type { ApiResponse, EvidenceItem, User } from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function ensureSeeded(): EvidenceItem[] {
  const existing = readStorage<EvidenceItem[] | null>(STORAGE_KEYS.EVIDENCE, null);
  if (existing === null) {
    writeStorage(STORAGE_KEYS.EVIDENCE, MOCK_EVIDENCE);
    return MOCK_EVIDENCE;
  }
  return existing;
}

export const evidenceService = {
  list(): ApiResponse<EvidenceItem[]> {
    return ok(
      ensureSeeded().sort(
        (a, b) => new Date(b.uploadedAt).getTime() - new Date(a.uploadedAt).getTime()
      )
    );
  },

  add(
    payload: Omit<EvidenceItem, 'id' | 'uploadedAt' | 'isOriginalPreserved'>,
    actor: User
  ): ApiResponse<EvidenceItem> {
    const list = ensureSeeded();
    const item: EvidenceItem = {
      ...payload,
      id: generateId('ev'),
      uploadedAt: new Date().toISOString(),
      isOriginalPreserved: true,
    };
    writeStorage(STORAGE_KEYS.EVIDENCE, [item, ...list]);
    logActivity(
      `Uploaded evidence "${item.fileName}" for ${item.roomName}`,
      'evidence',
      item.id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner', 'manager', 'admin'],
      type: 'evidence',
      title: 'New Evidence Uploaded',
      message: `${actor.name} uploaded "${item.fileName}" for ${item.roomName} (${item.propertyName}).`,
      link: '/evidence',
      entityId: item.id,
    });
    return ok(item, 'Evidence saved locally with original file preserved.');
  },

  /**
   * Authorized demo removal workflow: only Manager or Admin (or original uploader on Draft)
   * may remove evidence, and the action is logged.
   */
  removeAuthorized(id: string, actor: User, reason: string): ApiResponse<boolean> {
    if (actor.role !== 'manager' && actor.role !== 'admin') {
      return fail(
        'Only Property Managers or Admins can remove evidence in the authorized demo workflow.',
        false
      );
    }
    const list = ensureSeeded();
    const target = list.find((e) => e.id === id);
    if (!target) return fail('Evidence item not found.', false);

    writeStorage(
      STORAGE_KEYS.EVIDENCE,
      list.filter((e) => e.id !== id)
    );
    logActivity(
      `Authorized removal of evidence "${target.fileName}" (Reason: ${reason || 'N/A'})`,
      'evidence',
      id,
      actor.name,
      actor.role
    );
    return ok(true, 'Evidence removed via authorized demo workflow.');
  },
};
