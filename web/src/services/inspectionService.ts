import { MOCK_INSPECTIONS } from '../data/mockInspections';
import type {
  AcknowledgementStatus,
  ApiResponse,
  Inspection,
  User,
} from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function ensureSeeded(): Inspection[] {
  const existing = readStorage<Inspection[] | null>(STORAGE_KEYS.INSPECTIONS, null);
  if (existing === null) {
    writeStorage(STORAGE_KEYS.INSPECTIONS, MOCK_INSPECTIONS);
    return MOCK_INSPECTIONS;
  }
  return existing;
}

export const inspectionService = {
  list(): ApiResponse<Inspection[]> {
    return ok(
      ensureSeeded().sort(
        (a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
      )
    );
  },

  getById(id: string): ApiResponse<Inspection | null> {
    const item = ensureSeeded().find((i) => i.id === id) ?? null;
    if (!item) return fail('Inspection not found.', null);
    return ok(item);
  },

  create(
    payload: Omit<
      Inspection,
      'id' | 'createdAt' | 'updatedAt' | 'tenantAck' | 'ownerAck'
    >,
    actor: User
  ): ApiResponse<Inspection> {
    const list = ensureSeeded();
    const now = new Date().toISOString();
    const newInspection: Inspection = {
      ...payload,
      id: generateId('insp'),
      submittedDate: payload.status === 'Submitted' ? now : undefined,
      tenantAck: { status: 'Pending', comment: '', isDemoRecord: true },
      ownerAck: { status: 'Pending', comment: '', isDemoRecord: true },
      createdAt: now,
      updatedAt: now,
    };
    writeStorage(STORAGE_KEYS.INSPECTIONS, [newInspection, ...list]);
    logActivity(
      `Created ${newInspection.type} inspection "${newInspection.title}"`,
      'inspection',
      newInspection.id,
      actor.name,
      actor.role
    );
    if (newInspection.status === 'Submitted') {
      notificationService.push({
        targetRoles: ['tenant', 'owner'],
        type: 'acknowledgement',
        title: 'Inspection Ready for Acknowledgement',
        message: `${newInspection.title} was submitted and awaits review.`,
        link: '/acknowledgements',
        entityId: newInspection.id,
      });
    } else {
      notificationService.push({
        targetRoles: ['tenant', 'owner', 'manager'],
        type: 'inspection',
        title: `${newInspection.type} Inspection Scheduled`,
        message: `${newInspection.title} scheduled for ${newInspection.scheduledDate}.`,
        link: '/inspections',
        entityId: newInspection.id,
      });
    }
    return ok(newInspection, 'Inspection created.');
  },

  update(id: string, patch: Partial<Inspection>, actor: User): ApiResponse<Inspection | null> {
    const list = ensureSeeded();
    const idx = list.findIndex((i) => i.id === id);
    if (idx === -1) return fail('Inspection not found.', null);
    const now = new Date().toISOString();
    const prev = list[idx];
    const updatedItem: Inspection = {
      ...prev,
      ...patch,
      id,
      submittedDate:
        patch.status === 'Submitted' && !prev.submittedDate ? now : prev.submittedDate,
      updatedAt: now,
    };
    const updatedList = [...list];
    updatedList[idx] = updatedItem;
    writeStorage(STORAGE_KEYS.INSPECTIONS, updatedList);
    logActivity(
      `Updated inspection "${updatedItem.title}" (${updatedItem.status})`,
      'inspection',
      id,
      actor.name,
      actor.role
    );

    if (patch.status === 'Submitted' && prev.status !== 'Submitted') {
      notificationService.push({
        targetRoles: ['tenant', 'owner'],
        type: 'acknowledgement',
        title: 'Inspection Submitted for Review',
        message: `"${updatedItem.title}" is ready for tenant and owner acknowledgement.`,
        link: '/acknowledgements',
      });
    }
    return ok(updatedItem, 'Inspection saved.');
  },

  submitAcknowledgement(
    inspectionId: string,
    actor: User,
    decision: Exclude<AcknowledgementStatus, 'Pending'>,
    comment: string
  ): ApiResponse<Inspection | null> {
    const list = ensureSeeded();
    const idx = list.findIndex((i) => i.id === inspectionId);
    if (idx === -1) return fail('Inspection not found.', null);

    const prev = list[idx];
    const now = new Date().toISOString();
    const ackRecord = {
      status: decision,
      byUserId: actor.id,
      byUserName: actor.name,
      byRole: actor.role,
      comment: comment.trim(),
      date: now,
      isDemoRecord: true as const,
    };

    const tenantAck = actor.role === 'tenant' ? ackRecord : prev.tenantAck;
    const ownerAck = actor.role === 'owner' ? ackRecord : prev.ownerAck;

    let nextStatus = prev.status;
    if (tenantAck.status === 'Changes Requested' || ownerAck.status === 'Changes Requested') {
      nextStatus = 'Changes Requested';
    } else if (tenantAck.status === 'Accepted' && ownerAck.status === 'Accepted') {
      nextStatus = 'Acknowledged';
    }

    const updatedItem: Inspection = {
      ...prev,
      tenantAck,
      ownerAck,
      status: nextStatus,
      updatedAt: now,
    };

    const updatedList = [...list];
    updatedList[idx] = updatedItem;
    writeStorage(STORAGE_KEYS.INSPECTIONS, updatedList);
    logActivity(
      `Submitted demo acknowledgement (${decision}) on "${prev.title}"`,
      'inspection',
      inspectionId,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['manager', 'owner', 'tenant'],
      type: 'acknowledgement',
      title: `Inspection ${decision}`,
      message: `${actor.name} (${actor.role}) marked "${prev.title}" as ${decision}.`,
      link: '/acknowledgements',
    });

    return ok(updatedItem, `Demo acknowledgement recorded (${decision}).`);
  },
};
