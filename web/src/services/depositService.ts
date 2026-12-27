import { MOCK_DEPOSIT_CLAIMS } from '../data/mockDepositClaims';
import type {
  ApiResponse,
  DepositClaim,
  DepositClaimStatus,
  Rental,
  RoomCategory,
  User,
} from '../types';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { sanitizeText } from '../utils/validation';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';
import { rentalService } from './rentalService';

export interface RentalDepositSummary {
  rentalId: string;
  securityDeposit: number;
  activeClaimed: number;
  approvedOrSettled: number;
  disputedAmount: number;
  refundableBalance: number;
  deductionPct: number;
}

function ensureSeeded(): DepositClaim[] {
  const existing = readStorage<DepositClaim[] | null>(STORAGE_KEYS.DEPOSIT_CLAIMS, null);
  if (!Array.isArray(existing)) {
    writeStorage(STORAGE_KEYS.DEPOSIT_CLAIMS, MOCK_DEPOSIT_CLAIMS);
    return MOCK_DEPOSIT_CLAIMS;
  }
  return existing;
}

function canManageClaims(user: User): boolean {
  return user.role === 'owner' || user.role === 'manager' || user.role === 'admin';
}

function getClaimedTotalForRental(
  claims: DepositClaim[],
  rentalId: string,
  excludeClaimId?: string
): number {
  return claims
    .filter(
      (c) =>
        c.rentalId === rentalId &&
        c.status !== 'Rejected' &&
        (!excludeClaimId || c.id !== excludeClaimId)
    )
    .reduce((sum, c) => sum + c.amount, 0);
}

export const depositService = {
  list(): ApiResponse<DepositClaim[]> {
    return ok(
      ensureSeeded().sort(
        (a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
      )
    );
  },

  listForUser(user: User): ApiResponse<DepositClaim[]> {
    const all = this.list().data;
    if (user.role === 'tenant') {
      return ok(all.filter((c) => c.tenantId === user.id));
    }
    return ok(all);
  },

  calculateSummary(rental: Rental): RentalDepositSummary {
    const claims = ensureSeeded().filter((c) => c.rentalId === rental.id);
    const activeClaimed = claims
      .filter((c) => c.status !== 'Rejected')
      .reduce((sum, c) => sum + c.amount, 0);
    const approvedOrSettled = claims
      .filter((c) => c.status === 'Approved' || c.status === 'Settled')
      .reduce((sum, c) => sum + c.amount, 0);
    const disputedAmount = claims
      .filter((c) => c.status === 'Disputed')
      .reduce((sum, c) => sum + c.amount, 0);
    const securityDeposit = Math.max(0, rental.securityDeposit || 0);
    const refundableBalance = Math.max(0, securityDeposit - activeClaimed);
    const deductionPct =
      securityDeposit > 0
        ? Math.min(100, Math.round((activeClaimed / securityDeposit) * 100))
        : 0;

    return {
      rentalId: rental.id,
      securityDeposit,
      activeClaimed,
      approvedOrSettled,
      disputedAmount,
      refundableBalance,
      deductionPct,
    };
  },

  create(
    payload: {
      rentalId: string;
      roomCategory: RoomCategory;
      title: string;
      description: string;
      amount: number;
      evidenceIds: string[];
      inspectionId?: string;
    },
    actor: User
  ): ApiResponse<DepositClaim> {
    if (!canManageClaims(actor)) {
      return fail('Only Owners, Managers, or Admins can create deposit claims.', {} as DepositClaim);
    }

    const title = sanitizeText(payload.title, 120);
    const description = sanitizeText(payload.description, 600);
    if (!title) return fail('Claim title is required.', {} as DepositClaim);
    if (!description) return fail('Claim description is required.', {} as DepositClaim);
    if (!Number.isFinite(payload.amount) || payload.amount <= 0) {
      return fail('Deduction amount must be greater than zero.', {} as DepositClaim);
    }

    const rental = rentalService.getById(payload.rentalId).data;
    if (!rental) return fail('Selected rental was not found.', {} as DepositClaim);

    const all = ensureSeeded();
    const alreadyClaimed = getClaimedTotalForRental(all, rental.id);
    if (alreadyClaimed + payload.amount > rental.securityDeposit) {
      const remaining = Math.max(0, rental.securityDeposit - alreadyClaimed);
      return fail(
        `Claim exceeds remaining deposit balance ($${remaining.toFixed(0)} available).`,
        {} as DepositClaim
      );
    }

    const now = new Date().toISOString();
    const newClaim: DepositClaim = {
      id: generateId('dc'),
      rentalId: rental.id,
      propertyId: rental.propertyId,
      propertyName: rental.propertyName,
      unitNumber: rental.unitNumber,
      tenantId: rental.tenantId,
      tenantName: rental.tenantName,
      roomCategory: payload.roomCategory,
      title,
      description,
      amount: Math.round(payload.amount * 100) / 100,
      status: 'Proposed',
      evidenceIds: Array.from(new Set(payload.evidenceIds)),
      inspectionId: payload.inspectionId || undefined,
      createdById: actor.id,
      createdByName: actor.name,
      history: [
        {
          id: generateId('dce'),
          action: `Claim created ($${payload.amount})`,
          actorName: actor.name,
          actorRole: actor.role,
          note:
            payload.evidenceIds.length > 0
              ? `Attached ${payload.evidenceIds.length} evidence item(s).`
              : undefined,
          timestamp: now,
        },
      ],
      createdAt: now,
      updatedAt: now,
    };

    writeStorage(STORAGE_KEYS.DEPOSIT_CLAIMS, [newClaim, ...all]);
    logActivity(
      `Created deposit claim "${newClaim.title}" ($${newClaim.amount})`,
      'deposit',
      newClaim.id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner'],
      type: 'deposit',
      title: 'New Deposit Claim Proposed',
      message: `${newClaim.title} ($${newClaim.amount}) for ${newClaim.propertyName} (${newClaim.unitNumber}).`,
      link: '/deposit-protection',
    });

    return ok(newClaim, 'Deposit claim created.');
  },

  update(
    id: string,
    patch: {
      roomCategory?: RoomCategory;
      title?: string;
      description?: string;
      amount?: number;
      evidenceIds?: string[];
    },
    actor: User
  ): ApiResponse<DepositClaim | null> {
    if (!canManageClaims(actor)) {
      return fail('You do not have permission to edit deposit claims.', null);
    }

    const all = ensureSeeded();
    const idx = all.findIndex((c) => c.id === id);
    if (idx === -1) return fail('Deposit claim not found.', null);
    const existing = all[idx];
    if (existing.status === 'Settled') {
      return fail('Settled deposit claims cannot be edited.', null);
    }

    const nextAmount = patch.amount !== undefined ? patch.amount : existing.amount;
    if (!Number.isFinite(nextAmount) || nextAmount <= 0) {
      return fail('Deduction amount must be greater than zero.', null);
    }

    const rental = rentalService.getById(existing.rentalId).data;
    if (rental && existing.status !== 'Rejected') {
      const otherClaimed = getClaimedTotalForRental(all, existing.rentalId, existing.id);
      if (otherClaimed + nextAmount > rental.securityDeposit) {
        const remaining = Math.max(0, rental.securityDeposit - otherClaimed);
        return fail(
          `Updated amount exceeds remaining deposit balance ($${remaining.toFixed(0)} available).`,
          null
        );
      }
    }

    const now = new Date().toISOString();
    const updated: DepositClaim = {
      ...existing,
      roomCategory: patch.roomCategory ?? existing.roomCategory,
      title: patch.title !== undefined ? sanitizeText(patch.title, 120) || existing.title : existing.title,
      description:
        patch.description !== undefined
          ? sanitizeText(patch.description, 600) || existing.description
          : existing.description,
      amount: Math.round(nextAmount * 100) / 100,
      evidenceIds: patch.evidenceIds ? Array.from(new Set(patch.evidenceIds)) : existing.evidenceIds,
      history: [
        ...existing.history,
        {
          id: generateId('dce'),
          action: `Claim updated ($${nextAmount})`,
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };

    const nextList = [...all];
    nextList[idx] = updated;
    writeStorage(STORAGE_KEYS.DEPOSIT_CLAIMS, nextList);
    logActivity(
      `Updated deposit claim "${updated.title}"`,
      'deposit',
      updated.id,
      actor.name,
      actor.role
    );
    return ok(updated, 'Deposit claim updated.');
  },

  respondAsTenant(
    id: string,
    decision: 'Approved' | 'Disputed',
    note: string,
    actor: User
  ): ApiResponse<DepositClaim | null> {
    if (actor.role !== 'tenant') {
      return fail('Only Tenants can submit a tenant response on a deposit claim.', null);
    }

    const all = ensureSeeded();
    const idx = all.findIndex((c) => c.id === id);
    if (idx === -1) return fail('Deposit claim not found.', null);
    const existing = all[idx];
    if (existing.tenantId !== actor.id) {
      return fail('You can only respond to claims linked to your own rental.', null);
    }
    if (existing.status === 'Settled' || existing.status === 'Rejected') {
      return fail('This claim is already closed.', null);
    }

    const cleanNote = sanitizeText(note, 500);
    if (decision === 'Disputed' && !cleanNote) {
      return fail('Please provide a reason when disputing a deposit claim.', null);
    }

    const now = new Date().toISOString();
    const updated: DepositClaim = {
      ...existing,
      status: decision,
      tenantResponse: cleanNote || (decision === 'Approved' ? 'Accepted by tenant.' : ''),
      history: [
        ...existing.history,
        {
          id: generateId('dce'),
          action: decision === 'Disputed' ? 'Tenant disputed claim' : 'Tenant accepted claim',
          actorName: actor.name,
          actorRole: actor.role,
          note: cleanNote || undefined,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };

    const nextList = [...all];
    nextList[idx] = updated;
    writeStorage(STORAGE_KEYS.DEPOSIT_CLAIMS, nextList);
    logActivity(
      `Tenant ${decision.toLowerCase()} deposit claim "${existing.title}"`,
      'deposit',
      id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['manager', 'owner', 'admin'],
      type: 'deposit',
      title: `Deposit Claim ${decision}`,
      message: `${actor.name} marked "${existing.title}" as ${decision}.`,
      link: '/deposit-protection',
    });

    return ok(updated, `Claim marked as ${decision}.`);
  },

  updateStatus(
    id: string,
    status: Exclude<DepositClaimStatus, 'Proposed'>,
    note: string,
    actor: User
  ): ApiResponse<DepositClaim | null> {
    if (!canManageClaims(actor)) {
      return fail('Only Owners, Managers, or Admins can update claim status.', null);
    }

    const all = ensureSeeded();
    const idx = all.findIndex((c) => c.id === id);
    if (idx === -1) return fail('Deposit claim not found.', null);
    const existing = all[idx];
    if (existing.status === 'Settled') {
      return fail('Settled claims cannot be modified.', null);
    }

    const now = new Date().toISOString();
    const updated: DepositClaim = {
      ...existing,
      status,
      history: [
        ...existing.history,
        {
          id: generateId('dce'),
          action: `Status changed to ${status}`,
          actorName: actor.name,
          actorRole: actor.role,
          note: sanitizeText(note, 500) || undefined,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };

    const nextList = [...all];
    nextList[idx] = updated;
    writeStorage(STORAGE_KEYS.DEPOSIT_CLAIMS, nextList);
    logActivity(
      `Updated deposit claim "${existing.title}" to ${status}`,
      'deposit',
      id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner', 'manager'],
      type: 'deposit',
      title: `Deposit Claim ${status}`,
      message: `"${existing.title}" (${existing.propertyName}) is now ${status}.`,
      link: '/deposit-protection',
    });

    return ok(updated, `Claim marked as ${status}.`);
  },

  remove(id: string, actor: User): ApiResponse<boolean> {
    if (!canManageClaims(actor)) {
      return fail('Only Owners, Managers, or Admins can delete deposit claims.', false);
    }

    const all = ensureSeeded();
    const target = all.find((c) => c.id === id);
    if (!target) return fail('Deposit claim not found.', false);
    if (target.status === 'Settled') {
      return fail('Settled deposit claims cannot be deleted.', false);
    }

    writeStorage(
      STORAGE_KEYS.DEPOSIT_CLAIMS,
      all.filter((c) => c.id !== id)
    );
    logActivity(
      `Deleted deposit claim "${target.title}"`,
      'deposit',
      id,
      actor.name,
      actor.role
    );
    return ok(true, 'Deposit claim deleted.');
  },
};
