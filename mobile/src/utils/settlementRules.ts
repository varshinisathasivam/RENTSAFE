import type {
  MobileDeductionCategory,
  MobileDepositSettlement,
  MobileSettlementDeduction,
  MobileSettlementStatus,
  MobileUser,
  UserRole,
} from '../types';
import { sanitizeMobileText } from './validation';

export function canManageSettlements(role: UserRole): boolean {
  return role === 'owner' || role === 'manager' || role === 'admin';
}

export function getVisibleSettlements(
  settlements: MobileDepositSettlement[],
  user: MobileUser
): MobileDepositSettlement[] {
  if (user.role === 'tenant') {
    return settlements.filter((s) => s.tenantId === user.id || s.tenantName === user.name);
  }
  return settlements;
}

export function calculateMobileSettlementTotals(settlement: MobileDepositSettlement) {
  const totalDeductions = settlement.deductions.reduce((sum, d) => {
    if (d.ownerAcceptedDispute) return sum;
    return sum + Math.max(0, Number(d.amount) || 0);
  }, 0);
  const refundableAmount = Math.max(0, settlement.securityDeposit - totalDeductions);
  const disputedCount = settlement.deductions.filter((d) => d.status === 'Disputed').length;
  const pendingCount = settlement.deductions.filter((d) => d.status === 'Pending Review').length;
  const resolvedCount = settlement.deductions.filter(
    (d) => d.status === 'Resolved' || d.status === 'Accepted'
  ).length;
  return { totalDeductions, refundableAmount, disputedCount, pendingCount, resolvedCount };
}

export function calculateMobileSettlementSummary(settlements: MobileDepositSettlement[]) {
  return settlements.reduce(
    (acc, s) => {
      const totals = calculateMobileSettlementTotals(s);
      acc.totalDeposits += Math.max(0, s.securityDeposit || 0);
      acc.totalDeductions += totals.totalDeductions;
      acc.totalRefundable += totals.refundableAmount;
      if (s.status === 'Pending Tenant Review') acc.pendingReviews += 1;
      acc.activeDisputes += totals.disputedCount;
      acc.resolvedDisputes += s.deductions.filter((d) => d.status === 'Resolved').length;
      return acc;
    },
    {
      totalDeposits: 0,
      totalDeductions: 0,
      totalRefundable: 0,
      pendingReviews: 0,
      activeDisputes: 0,
      resolvedDisputes: 0,
    }
  );
}

function deriveStatus(s: MobileDepositSettlement): MobileSettlementStatus {
  if (s.status === 'Finalized' || s.status === 'Draft') return s.status;
  if (s.deductions.some((d) => d.status === 'Disputed')) return 'In Dispute';
  if (s.deductions.some((d) => d.status === 'Pending Review' || d.status === 'Owner Responded')) {
    return 'Pending Tenant Review';
  }
  return 'Resolved';
}

export function createMobileSettlement(
  input: {
    propertyName: string;
    unitNumber: string;
    rentalId: string;
    tenantId: string;
    tenantName: string;
    securityDeposit: number;
    moveOutDate: string;
    notes?: string;
  },
  actor: MobileUser
): { success: boolean; settlement?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can create settlements.' };
  }
  const propertyName = sanitizeMobileText(input.propertyName, 120);
  const unitNumber = sanitizeMobileText(input.unitNumber, 40);
  const tenantName = sanitizeMobileText(input.tenantName, 100);
  if (!propertyName || !tenantName) {
    return { success: false, message: 'Property and tenant details are required.' };
  }
  if (!Number.isFinite(input.securityDeposit) || input.securityDeposit <= 0) {
    return { success: false, message: 'Security deposit must be greater than zero.' };
  }
  if (!/^\d{4}-\d{2}-\d{2}$/.test(input.moveOutDate.trim())) {
    return { success: false, message: 'Use YYYY-MM-DD format for move-out date.' };
  }
  const today = new Date().toISOString().slice(0, 10);
  return {
    success: true,
    settlement: {
      id: `set-${Date.now()}`,
      propertyName,
      unitNumber: unitNumber || 'Unit 1',
      rentalId: input.rentalId || `rent-${Date.now()}`,
      tenantId: input.tenantId || 'usr-tenant-1',
      tenantName,
      ownerId: actor.id,
      ownerName: actor.name,
      securityDeposit: Math.round(input.securityDeposit * 100) / 100,
      moveOutDate: input.moveOutDate.trim(),
      notes: input.notes ? sanitizeMobileText(input.notes, 300) : undefined,
      deductions: [],
      status: 'Draft',
      history: [
        {
          id: `sh-${Date.now()}`,
          action: 'Settlement created',
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: today,
        },
      ],
      createdAt: today,
      updatedAt: today,
    },
  };
}

export function addMobileDeduction(
  settlement: MobileDepositSettlement,
  input: {
    title: string;
    category: MobileDeductionCategory;
    description: string;
    amount: number;
    evidenceUri?: string;
  },
  actor: MobileUser
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can add deductions.' };
  }
  if (settlement.status === 'Finalized') {
    return { success: false, message: 'Finalized settlements cannot be modified.' };
  }
  const title = sanitizeMobileText(input.title, 100);
  const description = sanitizeMobileText(input.description, 300);
  if (!title) return { success: false, message: 'Deduction title is required.' };
  if (!Number.isFinite(input.amount) || input.amount <= 0) {
    return { success: false, message: 'Deduction amount must be greater than zero.' };
  }
  const currentTotal = calculateMobileSettlementTotals(settlement).totalDeductions;
  if (currentTotal + input.amount > settlement.securityDeposit) {
    return {
      success: false,
      message: `Total deductions cannot exceed the security deposit ($${settlement.securityDeposit}).`,
    };
  }
  const today = new Date().toISOString().slice(0, 10);
  const deduction: MobileSettlementDeduction = {
    id: `ded-${Date.now()}`,
    title,
    category: input.category,
    description,
    amount: Math.round(input.amount * 100) / 100,
    evidenceUri: input.evidenceUri,
    status: 'Pending Review',
  };
  const next: MobileDepositSettlement = {
    ...settlement,
    deductions: [...settlement.deductions, deduction],
    history: [
      ...settlement.history,
      {
        id: `sh-${Date.now()}`,
        action: `Added deduction "${title}" ($${deduction.amount})`,
        actorName: actor.name,
        actorRole: actor.role,
        timestamp: today,
      },
    ],
    updatedAt: today,
  };
  return { success: true, updated: { ...next, status: deriveStatus(next) } };
}

export function removeMobileDeduction(
  settlement: MobileDepositSettlement,
  deductionId: string,
  actor: MobileUser
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can remove deductions.' };
  }
  if (settlement.status === 'Finalized') {
    return { success: false, message: 'Finalized settlements cannot be modified.' };
  }
  const target = settlement.deductions.find((d) => d.id === deductionId);
  if (!target) return { success: false, message: 'Deduction not found.' };
  const today = new Date().toISOString().slice(0, 10);
  const next: MobileDepositSettlement = {
    ...settlement,
    deductions: settlement.deductions.filter((d) => d.id !== deductionId),
    history: [
      ...settlement.history,
      {
        id: `sh-${Date.now()}`,
        action: `Removed deduction "${target.title}"`,
        actorName: actor.name,
        actorRole: actor.role,
        timestamp: today,
      },
    ],
    updatedAt: today,
  };
  return { success: true, updated: { ...next, status: deriveStatus(next) } };
}

export function submitMobileSettlementForReview(
  settlement: MobileDepositSettlement,
  actor: MobileUser
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can submit for review.' };
  }
  if (settlement.status !== 'Draft') {
    return { success: false, message: 'Only Draft settlements can be submitted for review.' };
  }
  const today = new Date().toISOString().slice(0, 10);
  return {
    success: true,
    updated: {
      ...settlement,
      status: 'Pending Tenant Review',
      history: [
        ...settlement.history,
        {
          id: `sh-${Date.now()}`,
          action: 'Submitted for tenant review',
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: today,
        },
      ],
      updatedAt: today,
    },
  };
}

export function tenantRespondMobileDeduction(
  settlement: MobileDepositSettlement,
  deductionId: string,
  decision: 'Accepted' | 'Disputed',
  reason: string,
  actor: MobileUser,
  disputeEvidenceUri?: string
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (actor.role !== 'tenant') {
    return { success: false, message: 'Only tenants can accept or dispute deductions.' };
  }
  if (settlement.tenantId !== actor.id && settlement.tenantName !== actor.name) {
    return { success: false, message: 'You can only respond to your own settlement.' };
  }
  if (settlement.status === 'Finalized') {
    return { success: false, message: 'Finalized settlements cannot be modified.' };
  }
  const target = settlement.deductions.find((d) => d.id === deductionId);
  if (!target) return { success: false, message: 'Deduction not found.' };
  const cleanReason = sanitizeMobileText(reason, 300);
  if (decision === 'Disputed' && !cleanReason) {
    return { success: false, message: 'Please provide a reason when disputing a deduction.' };
  }
  const today = new Date().toISOString().slice(0, 10);
  const next: MobileDepositSettlement = {
    ...settlement,
    deductions: settlement.deductions.map((d) =>
      d.id === deductionId
        ? {
            ...d,
            status: decision,
            disputeReason: decision === 'Disputed' ? cleanReason : d.disputeReason,
            disputeEvidenceUri: disputeEvidenceUri || d.disputeEvidenceUri,
          }
        : d
    ),
    history: [
      ...settlement.history,
      {
        id: `sh-${Date.now()}`,
        action:
          decision === 'Disputed'
            ? `Tenant disputed "${target.title}"`
            : `Tenant accepted "${target.title}"`,
        actorName: actor.name,
        actorRole: actor.role,
        note: cleanReason || undefined,
        timestamp: today,
      },
    ],
    updatedAt: today,
  };
  return { success: true, updated: { ...next, status: deriveStatus(next) } };
}

export function ownerRespondMobileDispute(
  settlement: MobileDepositSettlement,
  deductionId: string,
  acceptDispute: boolean,
  responseNote: string,
  actor: MobileUser
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can respond to disputes.' };
  }
  if (settlement.status === 'Finalized') {
    return { success: false, message: 'Finalized settlements cannot be modified.' };
  }
  const target = settlement.deductions.find((d) => d.id === deductionId);
  if (!target) return { success: false, message: 'Deduction not found.' };
  const cleanNote = sanitizeMobileText(responseNote, 300);
  if (!acceptDispute && !cleanNote) {
    return { success: false, message: 'Please explain why the dispute is rejected.' };
  }
  const today = new Date().toISOString().slice(0, 10);
  const next: MobileDepositSettlement = {
    ...settlement,
    deductions: settlement.deductions.map((d) =>
      d.id === deductionId
        ? {
            ...d,
            status: acceptDispute ? 'Resolved' : 'Owner Responded',
            ownerResponse: cleanNote || (acceptDispute ? 'Dispute accepted and waived.' : ''),
            ownerAcceptedDispute: acceptDispute,
          }
        : d
    ),
    history: [
      ...settlement.history,
      {
        id: `sh-${Date.now()}`,
        action: acceptDispute
          ? `Owner accepted dispute for "${target.title}" (waived)`
          : `Owner responded to dispute for "${target.title}"`,
        actorName: actor.name,
        actorRole: actor.role,
        note: cleanNote || undefined,
        timestamp: today,
      },
    ],
    updatedAt: today,
  };
  return { success: true, updated: { ...next, status: deriveStatus(next) } };
}

export function resolveMobileDeduction(
  settlement: MobileDepositSettlement,
  deductionId: string,
  actor: MobileUser
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can resolve disputes.' };
  }
  if (settlement.status === 'Finalized') {
    return { success: false, message: 'Finalized settlements cannot be modified.' };
  }
  const target = settlement.deductions.find((d) => d.id === deductionId);
  if (!target) return { success: false, message: 'Deduction not found.' };
  const today = new Date().toISOString().slice(0, 10);
  const next: MobileDepositSettlement = {
    ...settlement,
    deductions: settlement.deductions.map((d) =>
      d.id === deductionId ? { ...d, status: 'Resolved' } : d
    ),
    history: [
      ...settlement.history,
      {
        id: `sh-${Date.now()}`,
        action: `Marked "${target.title}" as Resolved`,
        actorName: actor.name,
        actorRole: actor.role,
        timestamp: today,
      },
    ],
    updatedAt: today,
  };
  return { success: true, updated: { ...next, status: deriveStatus(next) } };
}

export function finalizeMobileSettlement(
  settlement: MobileDepositSettlement,
  actor: MobileUser
): { success: boolean; updated?: MobileDepositSettlement; message?: string } {
  if (!canManageSettlements(actor.role)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can finalize settlements.' };
  }
  if (settlement.status === 'Finalized') {
    return { success: false, message: 'Settlement is already finalized.' };
  }
  if (settlement.deductions.some((d) => d.status === 'Disputed')) {
    return {
      success: false,
      message: 'Resolve all disputed deductions before finalizing the settlement.',
    };
  }
  const today = new Date().toISOString().slice(0, 10);
  return {
    success: true,
    updated: {
      ...settlement,
      status: 'Finalized',
      history: [
        ...settlement.history,
        {
          id: `sh-${Date.now()}`,
          action: 'Settlement finalized (demo record)',
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: today,
        },
      ],
      updatedAt: today,
    },
  };
}
