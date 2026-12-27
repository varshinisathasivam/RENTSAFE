import type {
  DepositClaimStatus,
  MobileDepositClaim,
  MobileDepositSummary,
  MobileRental,
  MobileUser,
  UserRole,
} from '../types';
import { sanitizeMobileText } from './validation';

export function canManageDepositClaims(role: UserRole): boolean {
  return role === 'owner' || role === 'manager' || role === 'admin';
}

export function getVisibleRentalsForUser(
  rentals: MobileRental[],
  user: MobileUser
): MobileRental[] {
  if (user.role === 'tenant') {
    return rentals.filter((r) => r.tenantId === user.id || r.tenantName === user.name);
  }
  return rentals;
}

export function getVisibleDepositClaims(
  claims: MobileDepositClaim[],
  user: MobileUser
): MobileDepositClaim[] {
  if (user.role === 'tenant') {
    return claims.filter((c) => c.tenantId === user.id);
  }
  return claims;
}

export function calculateDepositSummary(
  rentals: MobileRental[],
  claims: MobileDepositClaim[],
  user: MobileUser
): MobileDepositSummary {
  const visibleRentals = getVisibleRentalsForUser(rentals, user);
  const visibleClaims = getVisibleDepositClaims(claims, user);

  const totalSecurityDeposits = visibleRentals.reduce(
    (sum, r) => sum + Math.max(0, r.securityDeposit || 0),
    0
  );
  const activeClaimed = visibleClaims
    .filter((c) => c.status !== 'Rejected')
    .reduce((sum, c) => sum + Math.max(0, c.amount || 0), 0);
  const disputedAmount = visibleClaims
    .filter((c) => c.status === 'Disputed')
    .reduce((sum, c) => sum + Math.max(0, c.amount || 0), 0);
  const refundableBalance = Math.max(0, totalSecurityDeposits - activeClaimed);
  const deductionPct =
    totalSecurityDeposits > 0
      ? Math.min(100, Math.round((activeClaimed / totalSecurityDeposits) * 100))
      : 0;

  return {
    totalSecurityDeposits,
    activeClaimed,
    disputedAmount,
    refundableBalance,
    deductionPct,
  };
}

export function applyTenantClaimResponse(
  claim: MobileDepositClaim,
  actor: MobileUser,
  decision: 'Approved' | 'Disputed',
  note: string
): { success: boolean; updated?: MobileDepositClaim; message?: string } {
  if (actor.role !== 'tenant') {
    return { success: false, message: 'Only tenants can submit a tenant response.' };
  }
  if (claim.tenantId !== actor.id) {
    return { success: false, message: 'You can only respond to claims on your own rental.' };
  }
  if (claim.status === 'Settled' || claim.status === 'Rejected') {
    return { success: false, message: 'Closed claims cannot be modified.' };
  }

  const cleanNote = sanitizeMobileText(note, 300);
  if (decision === 'Disputed' && !cleanNote) {
    return { success: false, message: 'Please enter a reason when disputing a claim.' };
  }

  const today = new Date().toISOString().slice(0, 10);
  return {
    success: true,
    updated: {
      ...claim,
      status: decision,
      tenantResponse: cleanNote || 'Accepted by tenant.',
      history: [
        ...claim.history,
        {
          id: `dce-${Date.now()}`,
          action: decision === 'Disputed' ? 'Tenant disputed claim' : 'Tenant accepted claim',
          actorName: actor.name,
          actorRole: actor.role,
          note: cleanNote || undefined,
          timestamp: today,
        },
      ],
      updatedAt: today,
    },
  };
}

export function applyManagerClaimStatus(
  claim: MobileDepositClaim,
  actor: MobileUser,
  nextStatus: Exclude<DepositClaimStatus, 'Proposed'>,
  note?: string
): { success: boolean; updated?: MobileDepositClaim; message?: string } {
  if (!canManageDepositClaims(actor.role)) {
    return {
      success: false,
      message: 'Only Owners, Managers, or Admins can update claim status.',
    };
  }
  if (claim.status === 'Settled') {
    return { success: false, message: 'Settled claims cannot be modified.' };
  }

  const cleanNote = note ? sanitizeMobileText(note, 300) : '';
  const today = new Date().toISOString().slice(0, 10);
  return {
    success: true,
    updated: {
      ...claim,
      status: nextStatus,
      history: [
        ...claim.history,
        {
          id: `dce-${Date.now()}`,
          action: `Status changed to ${nextStatus}`,
          actorName: actor.name,
          actorRole: actor.role,
          note: cleanNote || undefined,
          timestamp: today,
        },
      ],
      updatedAt: today,
    },
  };
}
