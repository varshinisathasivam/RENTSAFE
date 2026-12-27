import { MOCK_SETTLEMENTS } from '../data/mockSettlements';
import type {
  ApiResponse,
  DeductionCategory,
  DepositSettlement,
  SettlementDeduction,
  SettlementStatus,
  User,
} from '../types';
import { formatCurrency, formatDate, formatDateTime } from '../utils/formatters';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { sanitizeText } from '../utils/validation';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function canManageSettlements(user: User): boolean {
  return user.role === 'owner' || user.role === 'manager' || user.role === 'admin';
}

function ensureSeeded(): DepositSettlement[] {
  const existing = readStorage<DepositSettlement[] | null>(STORAGE_KEYS.SETTLEMENTS, null);
  if (!Array.isArray(existing)) {
    writeStorage(STORAGE_KEYS.SETTLEMENTS, MOCK_SETTLEMENTS);
    return MOCK_SETTLEMENTS;
  }
  return existing;
}

export interface SettlementTotals {
  securityDeposit: number;
  totalDeductions: number;
  refundableAmount: number;
  pendingReviews: number;
  activeDisputes: number;
  resolvedDisputes: number;
}

export function calculateSettlementTotals(settlement: DepositSettlement): SettlementTotals {
  const totalDeductions = settlement.deductions.reduce(
    (sum, d) => sum + (Number.isFinite(d.amount) ? Math.max(0, d.amount) : 0),
    0
  );
  const securityDeposit = Math.max(0, settlement.securityDeposit || 0);
  const refundableAmount = Math.max(0, securityDeposit - totalDeductions);
  const pendingReviews = settlement.deductions.filter((d) => d.status === 'Pending Review').length;
  const activeDisputes = settlement.deductions.filter(
    (d) => d.status === 'Disputed' || d.status === 'Owner Responded'
  ).length;
  const resolvedDisputes = settlement.deductions.filter((d) => d.status === 'Resolved').length;

  return {
    securityDeposit,
    totalDeductions,
    refundableAmount,
    pendingReviews,
    activeDisputes,
    resolvedDisputes,
  };
}

export function calculateDashboardSettlementMetrics(settlements: DepositSettlement[]) {
  return settlements.reduce(
    (acc, s) => {
      const t = calculateSettlementTotals(s);
      acc.totalDeposits += t.securityDeposit;
      acc.totalDeductions += t.totalDeductions;
      acc.totalRefundable += t.refundableAmount;
      acc.pendingReviews += t.pendingReviews;
      acc.activeDisputes += t.activeDisputes;
      acc.resolvedDisputes += t.resolvedDisputes;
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

function deriveSettlementStatus(settlement: DepositSettlement): SettlementStatus {
  if (settlement.status === 'Finalized') return 'Finalized';
  if (settlement.status === 'Draft') return 'Draft';
  const hasOpenDispute = settlement.deductions.some(
    (d) => d.status === 'Disputed' || d.status === 'Owner Responded'
  );
  if (hasOpenDispute) return 'In Dispute';
  return 'Pending Tenant Review';
}

export const settlementService = {
  list(): ApiResponse<DepositSettlement[]> {
    return ok(
      ensureSeeded().sort(
        (a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
      )
    );
  },

  listForUser(user: User): ApiResponse<DepositSettlement[]> {
    const all = this.list().data;
    if (user.role === 'tenant') return ok(all.filter((s) => s.tenantId === user.id));
    if (user.role === 'owner') return ok(all.filter((s) => s.ownerId === user.id));
    return ok(all);
  },

  create(
    input: {
      propertyId: string;
      propertyName: string;
      unitNumber: string;
      agreementId?: string;
      agreementTitle?: string;
      tenantId: string;
      tenantName: string;
      ownerId: string;
      ownerName: string;
      securityDeposit: number;
      moveOutDate: string;
      notes: string;
    },
    actor: User
  ): ApiResponse<DepositSettlement> {
    if (!canManageSettlements(actor)) {
      return fail(
        'Only Owners, Managers, or Admins can create deposit settlements.',
        {} as DepositSettlement
      );
    }
    if (!input.propertyId || !input.tenantId) {
      return fail('Property and tenant are required.', {} as DepositSettlement);
    }
    if (!Number.isFinite(input.securityDeposit) || input.securityDeposit <= 0) {
      return fail('Security deposit must be greater than zero.', {} as DepositSettlement);
    }
    if (!input.moveOutDate) {
      return fail('Move-out date is required.', {} as DepositSettlement);
    }

    const now = new Date().toISOString();
    const record: DepositSettlement = {
      ...input,
      id: generateId('set'),
      notes: sanitizeText(input.notes, 600),
      deductions: [],
      status: 'Draft',
      history: [
        {
          id: generateId('sh'),
          action: 'Settlement created',
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
      createdAt: now,
      updatedAt: now,
    };
    const all = ensureSeeded();
    writeStorage(STORAGE_KEYS.SETTLEMENTS, [record, ...all]);
    logActivity(
      `Created deposit settlement for ${record.propertyName} (${record.unitNumber})`,
      'settlement',
      record.id,
      actor.name,
      actor.role
    );
    return ok(record, 'Deposit settlement created.');
  },

  addDeduction(
    settlementId: string,
    input: {
      title: string;
      category: DeductionCategory;
      description: string;
      amount: number;
      evidenceDataUrl?: string;
    },
    actor: User
  ): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) {
      return fail('Only Owners, Managers, or Admins can add deductions.', null);
    }
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    if (existing.status === 'Finalized') {
      return fail('Finalized settlements cannot be modified.', null);
    }

    const title = sanitizeText(input.title, 120);
    const description = sanitizeText(input.description, 500);
    if (!title || !description) return fail('Deduction title and description are required.', null);
    if (!Number.isFinite(input.amount) || input.amount <= 0) {
      return fail('Deduction amount must be greater than zero.', null);
    }

    const totals = calculateSettlementTotals(existing);
    if (totals.totalDeductions + input.amount > existing.securityDeposit) {
      return fail(
        `Deduction exceeds remaining refundable deposit ($${totals.refundableAmount}).`,
        null
      );
    }

    const now = new Date().toISOString();
    const deduction: SettlementDeduction = {
      id: generateId('ded'),
      title,
      category: input.category,
      description,
      amount: Math.round(input.amount * 100) / 100,
      evidenceDataUrl: input.evidenceDataUrl,
      status: 'Pending Review',
      history: [
        {
          id: generateId('sh'),
          action: `Deduction added ($${input.amount})`,
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
    };

    const updated: DepositSettlement = {
      ...existing,
      deductions: [...existing.deductions, deduction],
      history: [
        ...existing.history,
        {
          id: generateId('sh'),
          action: `Added deduction "${title}" ($${deduction.amount})`,
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    return ok(updated, 'Deduction added.');
  },

  updateDeduction(
    settlementId: string,
    deductionId: string,
    patch: { title?: string; category?: DeductionCategory; description?: string; amount?: number },
    actor: User
  ): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) {
      return fail('Permission denied.', null);
    }
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    if (existing.status === 'Finalized') return fail('Finalized settlements cannot be edited.', null);

    const dIdx = existing.deductions.findIndex((d) => d.id === deductionId);
    if (dIdx === -1) return fail('Deduction not found.', null);
    const target = existing.deductions[dIdx];
    const nextAmount = patch.amount !== undefined ? patch.amount : target.amount;
    if (!Number.isFinite(nextAmount) || nextAmount <= 0) {
      return fail('Deduction amount must be greater than zero.', null);
    }

    const otherSum = existing.deductions
      .filter((d) => d.id !== deductionId)
      .reduce((sum, d) => sum + d.amount, 0);
    if (otherSum + nextAmount > existing.securityDeposit) {
      return fail('Total deductions cannot exceed the security deposit.', null);
    }

    const now = new Date().toISOString();
    const updatedDed: SettlementDeduction = {
      ...target,
      title: patch.title !== undefined ? sanitizeText(patch.title, 120) || target.title : target.title,
      category: patch.category ?? target.category,
      description:
        patch.description !== undefined
          ? sanitizeText(patch.description, 500) || target.description
          : target.description,
      amount: Math.round(nextAmount * 100) / 100,
      history: [
        ...target.history,
        {
          id: generateId('sh'),
          action: `Deduction updated ($${nextAmount})`,
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
    };

    const nextDeductions = [...existing.deductions];
    nextDeductions[dIdx] = updatedDed;
    const updated: DepositSettlement = {
      ...existing,
      deductions: nextDeductions,
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    return ok(updated, 'Deduction updated.');
  },

  removeDeduction(
    settlementId: string,
    deductionId: string,
    actor: User
  ): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) return fail('Permission denied.', null);
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    if (existing.status === 'Finalized') {
      return fail('Finalized settlements cannot be edited.', null);
    }
    const target = existing.deductions.find((d) => d.id === deductionId);
    if (!target) return fail('Deduction not found.', null);

    const now = new Date().toISOString();
    const updated: DepositSettlement = {
      ...existing,
      deductions: existing.deductions.filter((d) => d.id !== deductionId),
      history: [
        ...existing.history,
        {
          id: generateId('sh'),
          action: `Removed deduction "${target.title}"`,
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    return ok(updated, 'Deduction removed.');
  },

  submitForReview(settlementId: string, actor: User): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) return fail('Permission denied.', null);
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    if (existing.status !== 'Draft') {
      return fail('Only Draft settlements can be submitted for tenant review.', null);
    }

    const now = new Date().toISOString();
    const updated: DepositSettlement = {
      ...existing,
      status: 'Pending Tenant Review',
      history: [
        ...existing.history,
        {
          id: generateId('sh'),
          action: 'Submitted for tenant review',
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    notificationService.push({
      targetRoles: ['tenant'],
      type: 'settlement',
      title: 'Deposit Settlement Ready for Review',
      message: `${existing.propertyName} (${existing.unitNumber}) settlement awaits your review.`,
      link: '/settlements',
      entityId: settlementId,
    });
    return ok(updated, 'Settlement sent for tenant review.');
  },

  tenantRespondDeduction(
    settlementId: string,
    deductionId: string,
    decision: 'Accepted' | 'Disputed',
    reason: string,
    tenantEvidenceDataUrl: string | undefined,
    actor: User
  ): ApiResponse<DepositSettlement | null> {
    if (actor.role !== 'tenant') {
      return fail('Only the assigned Tenant can accept or dispute deductions.', null);
    }
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    if (existing.tenantId !== actor.id) return fail('Access denied for this settlement.', null);
    if (existing.status === 'Finalized') return fail('Settlement is finalized.', null);

    const dIdx = existing.deductions.findIndex((d) => d.id === deductionId);
    if (dIdx === -1) return fail('Deduction not found.', null);
    const cleanReason = sanitizeText(reason, 500);
    if (decision === 'Disputed' && !cleanReason) {
      return fail('A reason is required when disputing a deduction.', null);
    }

    const now = new Date().toISOString();
    const target = existing.deductions[dIdx];
    const updatedDed: SettlementDeduction = {
      ...target,
      status: decision,
      disputeReason: decision === 'Disputed' ? cleanReason : target.disputeReason,
      tenantEvidenceDataUrl: tenantEvidenceDataUrl || target.tenantEvidenceDataUrl,
      history: [
        ...target.history,
        {
          id: generateId('sh'),
          action: decision === 'Accepted' ? 'Tenant accepted deduction' : 'Tenant disputed deduction',
          actorName: actor.name,
          actorRole: actor.role,
          note: cleanReason || undefined,
          timestamp: now,
        },
      ],
    };

    const nextDeductions = [...existing.deductions];
    nextDeductions[dIdx] = updatedDed;
    const interim: DepositSettlement = { ...existing, deductions: nextDeductions };
    const updated: DepositSettlement = {
      ...interim,
      status: deriveSettlementStatus(interim),
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    notificationService.push({
      targetRoles: ['owner', 'manager', 'admin'],
      type: 'settlement',
      title: `Deduction ${decision}`,
      message: `${actor.name} ${decision.toLowerCase()} "${target.title}" (${existing.propertyName}).`,
      link: '/settlements',
      entityId: settlementId,
    });
    return ok(updated, `Deduction marked as ${decision}.`);
  },

  ownerRespondDispute(
    settlementId: string,
    deductionId: string,
    outcome: 'accepted_dispute' | 'rejected_dispute',
    responseText: string,
    actor: User
  ): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) {
      return fail('Only Owners, Managers, or Admins can respond to disputes.', null);
    }
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    if (existing.status === 'Finalized') return fail('Settlement is finalized.', null);

    const dIdx = existing.deductions.findIndex((d) => d.id === deductionId);
    if (dIdx === -1) return fail('Deduction not found.', null);
    const cleanResp = sanitizeText(responseText, 500);
    if (outcome === 'rejected_dispute' && !cleanResp) {
      return fail('Please provide an explanation when rejecting a dispute.', null);
    }

    const now = new Date().toISOString();
    const target = existing.deductions[dIdx];
    const updatedDed: SettlementDeduction = {
      ...target,
      amount: outcome === 'accepted_dispute' ? 0 : target.amount,
      status: outcome === 'accepted_dispute' ? 'Resolved' : 'Owner Responded',
      ownerResponse: cleanResp || 'Dispute accepted; deduction waived.',
      resolvedOutcome: outcome,
      history: [
        ...target.history,
        {
          id: generateId('sh'),
          action:
            outcome === 'accepted_dispute'
              ? 'Owner accepted dispute (deduction waived)'
              : 'Owner rejected dispute',
          actorName: actor.name,
          actorRole: actor.role,
          note: cleanResp || undefined,
          timestamp: now,
        },
      ],
    };

    const nextDeductions = [...existing.deductions];
    nextDeductions[dIdx] = updatedDed;
    const interim: DepositSettlement = { ...existing, deductions: nextDeductions };
    const updated: DepositSettlement = {
      ...interim,
      status: deriveSettlementStatus(interim),
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    notificationService.push({
      targetRoles: ['tenant'],
      type: 'settlement',
      title: outcome === 'accepted_dispute' ? 'Dispute Accepted' : 'Owner Responded to Dispute',
      message: `${actor.name} responded to "${target.title}".`,
      link: '/settlements',
      entityId: settlementId,
    });
    return ok(updated, 'Response recorded.');
  },

  resolveDeduction(
    settlementId: string,
    deductionId: string,
    note: string,
    actor: User
  ): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) return fail('Permission denied.', null);
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    const dIdx = existing.deductions.findIndex((d) => d.id === deductionId);
    if (dIdx === -1) return fail('Deduction not found.', null);

    const now = new Date().toISOString();
    const target = existing.deductions[dIdx];
    const nextDeductions = [...existing.deductions];
    nextDeductions[dIdx] = {
      ...target,
      status: 'Resolved',
      history: [
        ...target.history,
        {
          id: generateId('sh'),
          action: 'Dispute marked resolved',
          actorName: actor.name,
          actorRole: actor.role,
          note: sanitizeText(note, 400) || undefined,
          timestamp: now,
        },
      ],
    };
    const interim: DepositSettlement = { ...existing, deductions: nextDeductions };
    const updated: DepositSettlement = {
      ...interim,
      status: deriveSettlementStatus(interim),
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    return ok(updated, 'Dispute marked as Resolved.');
  },

  finalize(settlementId: string, actor: User): ApiResponse<DepositSettlement | null> {
    if (!canManageSettlements(actor)) return fail('Permission denied.', null);
    const all = ensureSeeded();
    const idx = all.findIndex((s) => s.id === settlementId);
    if (idx === -1) return fail('Settlement not found.', null);
    const existing = all[idx];
    const totals = calculateSettlementTotals(existing);
    if (totals.activeDisputes > 0) {
      return fail('Resolve all active disputes before finalizing the settlement.', null);
    }
    const now = new Date().toISOString();
    const updated: DepositSettlement = {
      ...existing,
      status: 'Finalized',
      history: [
        ...existing.history,
        {
          id: generateId('sh'),
          action: `Settlement finalized (Refundable: ${formatCurrency(totals.refundableAmount)})`,
          actorName: actor.name,
          actorRole: actor.role,
          timestamp: now,
        },
      ],
      updatedAt: now,
    };
    const next = [...all];
    next[idx] = updated;
    writeStorage(STORAGE_KEYS.SETTLEMENTS, next);
    return ok(updated, 'Settlement finalized.');
  },
};

export async function exportSettlementPDF(settlement: DepositSettlement): Promise<void> {
  const [{ jsPDF }, { default: autoTable }] = await Promise.all([
    import('jspdf'),
    import('jspdf-autotable'),
  ]);

  const doc = new jsPDF();
  const totals = calculateSettlementTotals(settlement);
  let y = 16;

  doc.setFontSize(15);
  doc.setTextColor(29, 78, 216);
  doc.text('RENTSAFE — Final Deposit Settlement Report (Demo)', 14, y);
  y += 7;

  doc.setFontSize(11);
  doc.setTextColor(15, 23, 42);
  doc.text(`${settlement.propertyName} (${settlement.unitNumber}) — ${settlement.status}`, 14, y);
  y += 6;

  doc.setFontSize(8.5);
  doc.setTextColor(71, 85, 105);
  doc.text(
    `Owner: ${settlement.ownerName}  •  Tenant: ${settlement.tenantName}  •  Move-Out: ${formatDate(settlement.moveOutDate)}`,
    14,
    y
  );
  y += 5;
  doc.text(
    `Security Deposit: ${formatCurrency(totals.securityDeposit)}  •  Total Deductions: ${formatCurrency(totals.totalDeductions)}  •  Final Refundable: ${formatCurrency(totals.refundableAmount)}`,
    14,
    y
  );
  y += 8;

  autoTable(doc, {
    startY: y,
    head: [['Deduction', 'Category', 'Amount', 'Status', 'Dispute / Resolution Notes']],
    body: settlement.deductions.map((d) => [
      d.title,
      d.category,
      formatCurrency(d.amount),
      d.status,
      [d.disputeReason ? `Tenant: ${d.disputeReason}` : '', d.ownerResponse ? `Owner: ${d.ownerResponse}` : '']
        .filter(Boolean)
        .join(' | ') || d.description,
    ]),
    styles: { fontSize: 8, cellPadding: 2.5 },
    headStyles: { fillColor: [29, 78, 216], textColor: 255 },
  });

  const afterTable =
    ((doc as unknown as { lastAutoTable?: { finalY?: number } }).lastAutoTable?.finalY || y + 30) + 8;
  doc.setFontSize(9);
  doc.setTextColor(15, 23, 42);
  doc.text('Settlement History', 14, afterTable);
  let hy = afterTable + 5;
  doc.setFontSize(8);
  doc.setTextColor(71, 85, 105);
  settlement.history.slice(0, 8).forEach((h) => {
    if (hy > 280) return;
    doc.text(`${formatDateTime(h.timestamp)} — ${h.action} (${h.actorName})`, 14, hy);
    hy += 4.5;
  });

  doc.save(`${settlement.propertyName.toLowerCase().replace(/[^a-z0-9]+/g, '-')}-settlement-report.pdf`);
}
