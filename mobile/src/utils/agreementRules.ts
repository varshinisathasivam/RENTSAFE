import type {
  MobileAgreementStatus,
  MobileRentalAgreement,
  MobileUser,
} from '../types';
import { sanitizeMobileText } from './validation';

export function resolveMobileAgreementStatus(
  agreement: MobileRentalAgreement,
  referenceDate?: string
): MobileAgreementStatus {
  if (agreement.status === 'Signed') return 'Signed';
  const today = (referenceDate || new Date().toISOString()).slice(0, 10);
  if (agreement.endDate && agreement.endDate < today) {
    return 'Expired';
  }
  return agreement.status;
}

export function canManageMobileAgreements(user: MobileUser): boolean {
  return user.role === 'owner' || user.role === 'manager' || user.role === 'admin';
}

export function createMobileAgreementDraft(
  input: {
    title: string;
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
    terms: string;
  },
  actor: MobileUser
): { success: boolean; agreement?: MobileRentalAgreement; message?: string } {
  if (!canManageMobileAgreements(actor)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can create agreements.' };
  }
  const title = sanitizeMobileText(input.title, 120);
  if (!title) return { success: false, message: 'Agreement title is required.' };
  if (!input.startDate || !input.endDate || input.endDate <= input.startDate) {
    return { success: false, message: 'End date must be after start date.' };
  }
  if (!Number.isFinite(input.monthlyRent) || input.monthlyRent <= 0) {
    return { success: false, message: 'Monthly rent must be positive.' };
  }
  if (!Number.isFinite(input.securityDeposit) || input.securityDeposit < 0) {
    return { success: false, message: 'Security deposit cannot be negative.' };
  }

  const today = new Date().toISOString().slice(0, 10);
  return {
    success: true,
    agreement: {
      id: `agr-${Date.now()}`,
      title,
      propertyName: sanitizeMobileText(input.propertyName, 100),
      propertyAddress: sanitizeMobileText(input.propertyAddress, 200),
      unitNumber: sanitizeMobileText(input.unitNumber, 40),
      tenantId: input.tenantId,
      tenantName: input.tenantName,
      ownerId: input.ownerId,
      ownerName: input.ownerName,
      monthlyRent: input.monthlyRent,
      securityDeposit: input.securityDeposit,
      startDate: input.startDate,
      endDate: input.endDate,
      paymentDueDay: Math.min(28, Math.max(1, Math.round(input.paymentDueDay || 1))),
      terms: sanitizeMobileText(input.terms, 500),
      status: 'Draft',
      createdAt: today,
      updatedAt: today,
    },
  };
}

export function submitMobileAgreement(
  agreement: MobileRentalAgreement,
  actor: MobileUser
): { success: boolean; updated?: MobileRentalAgreement; message?: string } {
  if (!canManageMobileAgreements(actor)) {
    return { success: false, message: 'Only Owners, Managers, or Admins can submit agreements.' };
  }
  const effectiveStatus = resolveMobileAgreementStatus(agreement);
  if (effectiveStatus === 'Expired') {
    return { success: false, message: 'Expired agreements cannot be submitted.' };
  }
  if (effectiveStatus !== 'Draft') {
    return { success: false, message: 'Only Draft agreements can be submitted.' };
  }
  return {
    success: true,
    updated: {
      ...agreement,
      status: 'Pending Signature',
      updatedAt: new Date().toISOString().slice(0, 10),
    },
  };
}

export function signMobileAgreement(
  agreement: MobileRentalAgreement,
  actor: MobileUser,
  signatureText: string
): { success: boolean; updated?: MobileRentalAgreement; message?: string } {
  if (actor.role !== 'tenant' && actor.role !== 'owner') {
    return { success: false, message: 'Only the assigned Tenant or Owner can sign.' };
  }
  const cleanSig = sanitizeMobileText(signatureText, 80);
  if (!cleanSig) {
    return { success: false, message: 'Please enter your full name as your demo signature.' };
  }

  const effectiveStatus = resolveMobileAgreementStatus(agreement);
  if (effectiveStatus === 'Expired') {
    return { success: false, message: 'Expired agreements cannot be signed.' };
  }
  if (effectiveStatus !== 'Pending Signature') {
    return { success: false, message: 'Only Pending Signature agreements can be signed.' };
  }
  if (actor.role === 'tenant' && agreement.tenantId !== actor.id) {
    return { success: false, message: 'You can only sign your own rental agreement.' };
  }
  if (actor.role === 'owner' && agreement.ownerId !== actor.id) {
    return { success: false, message: 'You can only sign agreements for your property.' };
  }
  if (actor.role === 'tenant' && agreement.tenantSignature) {
    return { success: false, message: 'Tenant has already signed.' };
  }
  if (actor.role === 'owner' && agreement.ownerSignature) {
    return { success: false, message: 'Owner has already signed.' };
  }

  const now = new Date().toISOString().slice(0, 10);
  const sig = {
    signedById: actor.id,
    signedByName: actor.name,
    role: actor.role,
    signatureText: cleanSig,
    signedAt: now,
    isDemoRecord: true as const,
  };
  const tenantSignature = actor.role === 'tenant' ? sig : agreement.tenantSignature;
  const ownerSignature = actor.role === 'owner' ? sig : agreement.ownerSignature;
  const status: MobileAgreementStatus =
    tenantSignature && ownerSignature ? 'Signed' : 'Pending Signature';

  return {
    success: true,
    updated: {
      ...agreement,
      tenantSignature,
      ownerSignature,
      status,
      updatedAt: now,
    },
  };
}
