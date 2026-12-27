import { MOCK_AGREEMENTS } from '../data/mockAgreements';
import type {
  AgreementClause,
  AgreementStatus,
  ApiResponse,
  RentalAgreement,
  User,
} from '../types';
import { formatCurrency, formatDate } from '../utils/formatters';
import { generateId, readStorage, STORAGE_KEYS, writeStorage } from '../utils/storage';
import { sanitizeText } from '../utils/validation';
import { fail, logActivity, ok } from './apiClient';
import { notificationService } from './notificationService';

function canManageAgreements(user: User): boolean {
  return user.role === 'owner' || user.role === 'manager' || user.role === 'admin';
}

export function resolveAgreementStatus(
  agreement: RentalAgreement,
  referenceDateIso?: string
): AgreementStatus {
  if (agreement.status === 'Signed') return 'Signed';
  const today = (referenceDateIso || new Date().toISOString()).slice(0, 10);
  if (agreement.endDate && agreement.endDate < today) {
    return 'Expired';
  }
  return agreement.status;
}

function ensureSeeded(): RentalAgreement[] {
  const existing = readStorage<RentalAgreement[] | null>(STORAGE_KEYS.AGREEMENTS, null);
  const source = Array.isArray(existing) ? existing : MOCK_AGREEMENTS;
  if (!Array.isArray(existing)) {
    writeStorage(STORAGE_KEYS.AGREEMENTS, source);
  }
  return source.map((agr) => ({
    ...agr,
    status: resolveAgreementStatus(agr),
  }));
}

export interface AgreementInput {
  title: string;
  templateName: string;
  propertyId: string;
  propertyName: string;
  propertyAddress: string;
  unitNumber: string;
  tenantId: string;
  tenantName: string;
  ownerId: string;
  ownerName: string;
  monthlyRent: number;
  securityDeposit: number;
  startDate: string;
  endDate: string;
  paymentDueDay: number;
  additionalTerms: string;
  clauses: AgreementClause[];
}

function validateAgreementInput(input: AgreementInput): string | null {
  if (!sanitizeText(input.title, 150)) return 'Agreement title is required.';
  if (!input.propertyId) return 'Select a property.';
  if (!sanitizeText(input.propertyAddress, 240)) return 'Property address is required.';
  if (!sanitizeText(input.unitNumber, 40)) return 'Unit number is required.';
  if (!input.tenantId) return 'Select a tenant.';
  if (!input.ownerId) return 'Select an owner.';
  if (!Number.isFinite(input.monthlyRent) || input.monthlyRent <= 0) {
    return 'Monthly rent must be greater than zero.';
  }
  if (!Number.isFinite(input.securityDeposit) || input.securityDeposit < 0) {
    return 'Security deposit cannot be negative.';
  }
  if (!input.startDate || !input.endDate) return 'Start and end dates are required.';
  if (new Date(input.endDate).getTime() <= new Date(input.startDate).getTime()) {
    return 'End date must be after start date.';
  }
  if (
    !Number.isInteger(input.paymentDueDay) ||
    input.paymentDueDay < 1 ||
    input.paymentDueDay > 28
  ) {
    return 'Payment due day must be between 1 and 28.';
  }
  if (!Array.isArray(input.clauses) || input.clauses.length === 0) {
    return 'Include at least one agreement clause.';
  }
  return null;
}

export const agreementService = {
  list(): ApiResponse<RentalAgreement[]> {
    return ok(
      ensureSeeded().sort(
        (a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
      )
    );
  },

  listForUser(user: User): ApiResponse<RentalAgreement[]> {
    const all = this.list().data;
    if (user.role === 'tenant') {
      return ok(all.filter((a) => a.tenantId === user.id));
    }
    if (user.role === 'owner') {
      return ok(all.filter((a) => a.ownerId === user.id));
    }
    return ok(all);
  },

  createDraft(input: AgreementInput, actor: User): ApiResponse<RentalAgreement> {
    if (!canManageAgreements(actor)) {
      return fail(
        'Only Owners, Managers, or Admins can generate rental agreements.',
        {} as RentalAgreement
      );
    }
    const err = validateAgreementInput(input);
    if (err) return fail(err, {} as RentalAgreement);

    const list = ensureSeeded();
    const now = new Date().toISOString();
    const agreement: RentalAgreement = {
      ...input,
      title: sanitizeText(input.title, 150),
      propertyAddress: sanitizeText(input.propertyAddress, 240),
      unitNumber: sanitizeText(input.unitNumber, 40),
      additionalTerms: sanitizeText(input.additionalTerms, 1000),
      clauses: input.clauses.map((c) => ({
        id: c.id || generateId('cl'),
        title: sanitizeText(c.title, 120) || 'Clause',
        content: sanitizeText(c.content, 1000),
      })),
      id: generateId('agr'),
      status: 'Draft',
      createdById: actor.id,
      createdByName: actor.name,
      createdAt: now,
      updatedAt: now,
    };
    writeStorage(STORAGE_KEYS.AGREEMENTS, [agreement, ...list]);
    logActivity(
      `Created draft agreement "${agreement.title}"`,
      'agreement',
      agreement.id,
      actor.name,
      actor.role
    );
    return ok(agreement, 'Draft agreement saved.');
  },

  updateDraft(
    id: string,
    input: AgreementInput,
    actor: User
  ): ApiResponse<RentalAgreement | null> {
    if (!canManageAgreements(actor)) {
      return fail('You do not have permission to edit agreements.', null);
    }
    const list = ensureSeeded();
    const idx = list.findIndex((a) => a.id === id);
    if (idx === -1) return fail('Agreement not found.', null);
    if (list[idx].status !== 'Draft') {
      return fail('Only Draft agreements can be edited.', null);
    }

    const err = validateAgreementInput(input);
    if (err) return fail(err, null);

    const updated: RentalAgreement = {
      ...list[idx],
      ...input,
      id: list[idx].id,
      title: sanitizeText(input.title, 150),
      propertyAddress: sanitizeText(input.propertyAddress, 240),
      unitNumber: sanitizeText(input.unitNumber, 40),
      additionalTerms: sanitizeText(input.additionalTerms, 1000),
      status: 'Draft',
      updatedAt: new Date().toISOString(),
    };
    const nextList = [...list];
    nextList[idx] = updated;
    writeStorage(STORAGE_KEYS.AGREEMENTS, nextList);
    logActivity(
      `Updated draft agreement "${updated.title}"`,
      'agreement',
      id,
      actor.name,
      actor.role
    );
    return ok(updated, 'Draft agreement updated.');
  },

  submitForSignature(id: string, actor: User): ApiResponse<RentalAgreement | null> {
    if (!canManageAgreements(actor)) {
      return fail('Only Owners, Managers, or Admins can submit agreements.', null);
    }
    const list = ensureSeeded();
    const idx = list.findIndex((a) => a.id === id);
    if (idx === -1) return fail('Agreement not found.', null);
    const existing = list[idx];
    if (existing.status === 'Expired') {
      return fail('Expired agreements cannot be submitted for signature.', null);
    }
    if (existing.status !== 'Draft') {
      return fail('Only Draft agreements can be submitted for signature.', null);
    }

    const updated: RentalAgreement = {
      ...existing,
      status: 'Pending Signature',
      updatedAt: new Date().toISOString(),
    };
    const nextList = [...list];
    nextList[idx] = updated;
    writeStorage(STORAGE_KEYS.AGREEMENTS, nextList);
    logActivity(
      `Submitted agreement "${updated.title}" for signature`,
      'agreement',
      id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner'],
      type: 'agreement',
      title: 'Rental Agreement Awaiting Signature',
      message: `"${updated.title}" is ready for demo electronic signature.`,
      link: '/agreements',
      entityId: id,
    });
    return ok(updated, 'Agreement submitted for signature.');
  },

  sign(
    id: string,
    actor: User,
    signatureDataUrl: string
  ): ApiResponse<RentalAgreement | null> {
    if (actor.role !== 'tenant' && actor.role !== 'owner') {
      return fail('Only the assigned Tenant or Owner can sign an agreement.', null);
    }
    if (!signatureDataUrl || !signatureDataUrl.startsWith('data:image/')) {
      return fail('Please draw your signature before submitting.', null);
    }

    const list = ensureSeeded();
    const idx = list.findIndex((a) => a.id === id);
    if (idx === -1) return fail('Agreement not found.', null);
    const existing = list[idx];

    if (existing.status === 'Expired') {
      return fail('Expired agreements cannot be signed.', null);
    }
    if (existing.status !== 'Pending Signature') {
      return fail('Only Pending Signature agreements can be signed.', null);
    }
    if (actor.role === 'tenant' && existing.tenantId !== actor.id) {
      return fail('You can only sign your own rental agreement.', null);
    }
    if (actor.role === 'owner' && existing.ownerId !== actor.id) {
      return fail('You can only sign agreements for your own property.', null);
    }
    if (actor.role === 'tenant' && existing.tenantSignature) {
      return fail('Tenant has already signed this agreement.', null);
    }
    if (actor.role === 'owner' && existing.ownerSignature) {
      return fail('Owner has already signed this agreement.', null);
    }

    const now = new Date().toISOString();
    const sigRecord = {
      signedById: actor.id,
      signedByName: actor.name,
      role: actor.role,
      signatureDataUrl,
      signedAt: now,
      isDemoRecord: true as const,
    };

    const tenantSignature = actor.role === 'tenant' ? sigRecord : existing.tenantSignature;
    const ownerSignature = actor.role === 'owner' ? sigRecord : existing.ownerSignature;
    const nextStatus: AgreementStatus =
      tenantSignature && ownerSignature ? 'Signed' : 'Pending Signature';

    const updated: RentalAgreement = {
      ...existing,
      tenantSignature,
      ownerSignature,
      status: nextStatus,
      updatedAt: now,
    };
    const nextList = [...list];
    nextList[idx] = updated;
    writeStorage(STORAGE_KEYS.AGREEMENTS, nextList);
    logActivity(
      `Signed agreement "${updated.title}" as ${actor.role}`,
      'agreement',
      id,
      actor.name,
      actor.role
    );
    notificationService.push({
      targetRoles: ['tenant', 'owner', 'manager'],
      type: 'agreement',
      title:
        nextStatus === 'Signed'
          ? 'Rental Agreement Fully Signed'
          : `Agreement Signed by ${actor.role === 'tenant' ? 'Tenant' : 'Owner'}`,
      message:
        nextStatus === 'Signed'
          ? `Both parties have signed "${updated.title}" (demo record).`
          : `${actor.name} signed "${updated.title}". Waiting for counterparty signature.`,
      link: '/agreements',
      entityId: id,
    });
    return ok(
      updated,
      nextStatus === 'Signed'
        ? 'Agreement fully signed (demo record).'
        : 'Your demo signature has been recorded.'
    );
  },

  deleteDraft(id: string, actor: User): ApiResponse<boolean> {
    if (!canManageAgreements(actor)) {
      return fail('You do not have permission to delete agreements.', false);
    }
    const list = ensureSeeded();
    const target = list.find((a) => a.id === id);
    if (!target) return fail('Agreement not found.', false);
    if (target.status !== 'Draft') {
      return fail('Only Draft agreements can be deleted.', false);
    }
    writeStorage(
      STORAGE_KEYS.AGREEMENTS,
      list.filter((a) => a.id !== id)
    );
    logActivity(`Deleted draft agreement "${target.title}"`, 'agreement', id, actor.name, actor.role);
    return ok(true, 'Draft agreement deleted.');
  },
};

export async function exportAgreementPDF(agreement: RentalAgreement): Promise<void> {
  const { jsPDF } = await import('jspdf');
  const doc = new jsPDF();
  let y = 18;

  doc.setFontSize(16);
  doc.setTextColor(29, 78, 216);
  doc.text('RENTSAFE — Rental Agreement (Demo Record)', 14, y);
  y += 8;

  doc.setFontSize(13);
  doc.setTextColor(15, 23, 42);
  doc.text(agreement.title, 14, y);
  y += 7;

  doc.setFontSize(9);
  doc.setTextColor(100, 116, 139);
  doc.text(
    `Status: ${agreement.status}  •  Template: ${agreement.templateName}  •  Created: ${formatDate(agreement.createdAt)}`,
    14,
    y
  );
  y += 9;

  doc.setFontSize(10);
  doc.setTextColor(15, 23, 42);
  const summaryLines = [
    `Property: ${agreement.propertyName} (${agreement.unitNumber})`,
    `Address: ${agreement.propertyAddress}`,
    `Owner: ${agreement.ownerName}    |    Tenant: ${agreement.tenantName}`,
    `Lease Term: ${formatDate(agreement.startDate)} to ${formatDate(agreement.endDate)}`,
    `Monthly Rent: ${formatCurrency(agreement.monthlyRent)} (Due day ${agreement.paymentDueDay})    |    Security Deposit: ${formatCurrency(agreement.securityDeposit)}`,
  ];
  summaryLines.forEach((line) => {
    doc.text(line, 14, y);
    y += 6;
  });

  if (agreement.additionalTerms) {
    y += 3;
    doc.setFontSize(11);
    doc.text('Additional Terms', 14, y);
    y += 5;
    doc.setFontSize(9);
    const wrapped = doc.splitTextToSize(agreement.additionalTerms, 180);
    doc.text(wrapped, 14, y);
    y += wrapped.length * 4.5 + 4;
  }

  doc.setFontSize(11);
  doc.text('Agreement Clauses', 14, y);
  y += 6;
  agreement.clauses.forEach((cl, i) => {
    if (y > 250) {
      doc.addPage();
      y = 18;
    }
    doc.setFontSize(10);
    doc.setTextColor(15, 23, 42);
    doc.text(`${i + 1}. ${cl.title}`, 14, y);
    y += 5;
    doc.setFontSize(9);
    doc.setTextColor(71, 85, 105);
    const lines = doc.splitTextToSize(cl.content, 180);
    doc.text(lines, 16, y);
    y += lines.length * 4.5 + 4;
  });

  if (y > 235) {
    doc.addPage();
    y = 18;
  }
  y += 4;
  doc.setFontSize(10);
  doc.setTextColor(15, 23, 42);
  doc.text('Signatures (Demo Electronic Signature Records — Not Legally Certified)', 14, y);
  y += 8;

  const drawSigBox = (
    label: string,
    x: number,
    sig?: { signedByName: string; signedAt: string; signatureDataUrl: string }
  ) => {
    doc.setDrawColor(203, 213, 225);
    doc.rect(x, y, 86, 30);
    doc.setFontSize(8.5);
    doc.setTextColor(71, 85, 105);
    doc.text(label, x + 3, y + 5);
    if (sig) {
      try {
        doc.addImage(sig.signatureDataUrl, 'PNG', x + 4, y + 7, 50, 14);
      } catch {
        // Fallback text if image embedding unavailable
      }
      doc.setFontSize(7.5);
      doc.text(`${sig.signedByName} • ${formatDate(sig.signedAt)}`, x + 3, y + 26);
    } else {
      doc.setFontSize(8);
      doc.text('Pending signature', x + 3, y + 18);
    }
  };

  drawSigBox('Tenant Signature', 14, agreement.tenantSignature);
  drawSigBox('Owner Signature', 110, agreement.ownerSignature);

  doc.save(`${agreement.title.toLowerCase().replace(/[^a-z0-9]+/g, '-')}.pdf`);
}
