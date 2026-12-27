import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import {
  calculateSettlementTotals,
  settlementService,
} from '../services/settlementService';

describe('Smart Deposit Settlement & Dispute Resolution', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('calculates deductions & refundable deposit and blocks exceeding security deposit', () => {
    const owner = authService.loginAsDemoRole('owner').data!;
    const tenant = authService.loginAsDemoRole('tenant').data!;

    const created = settlementService.create(
      {
        propertyId: 'prop-3',
        propertyName: 'Maple Grove Townhouse',
        unitNumber: 'Unit 1',
        tenantId: tenant.id,
        tenantName: tenant.name,
        ownerId: owner.id,
        ownerName: owner.name,
        securityDeposit: 1000,
        moveOutDate: '2026-12-30',
        notes: 'Final walkthrough',
      },
      owner
    );
    expect(created.success).toBe(true);

    const d1 = settlementService.addDeduction(
      created.data.id,
      {
        title: 'Carpet Cleaning',
        category: 'Cleaning',
        description: 'Steam clean',
        amount: 300,
      },
      owner
    );
    expect(d1.success).toBe(true);

    // Negative / over-deposit blocked
    expect(
      settlementService.addDeduction(
        created.data.id,
        { title: 'Invalid', category: 'Other', description: 'Bad', amount: -50 },
        owner
      ).success
    ).toBe(false);
    expect(
      settlementService.addDeduction(
        created.data.id,
        { title: 'Too High', category: 'Property Damage', description: 'Over cap', amount: 800 },
        owner
      ).success
    ).toBe(false);

    const totals = calculateSettlementTotals(d1.data!);
    expect(totals.totalDeductions).toBe(300);
    expect(totals.refundableAmount).toBe(700);
  });

  it('handles independent accept/dispute, owner response, waiving, resolving, and finalizing', () => {
    const owner = authService.loginAsDemoRole('owner').data!;
    const tenant = authService.loginAsDemoRole('tenant').data!;

    // Seeded set-1 has ded-1 (Pending Review, $140) and ded-2 (Disputed, $120)
    const acceptRes = settlementService.tenantRespondDeduction(
      'set-1',
      'ded-1',
      'Accepted',
      'Fair estimate',
      undefined,
      tenant
    );
    expect(acceptRes.success).toBe(true);
    expect(acceptRes.data?.deductions.find((d) => d.id === 'ded-1')?.status).toBe('Accepted');

    // Cannot finalize while ded-2 is still disputed
    expect(settlementService.finalize('set-1', owner).success).toBe(false);

    // Owner rejects without explanation fails
    expect(
      settlementService.ownerRespondDispute('set-1', 'ded-2', 'rejected_dispute', '  ', owner)
        .success
    ).toBe(false);

    // Owner accepts tenant dispute -> waives deduction to $0 and resolves
    const waived = settlementService.ownerRespondDispute(
      'set-1',
      'ded-2',
      'accepted_dispute',
      'Verified move-in notes.',
      owner
    );
    expect(waived.success).toBe(true);
    const ded2 = waived.data?.deductions.find((d) => d.id === 'ded-2');
    expect(ded2?.amount).toBe(0);
    expect(ded2?.status).toBe('Resolved');

    const finalized = settlementService.finalize('set-1', owner);
    expect(finalized.success).toBe(true);
    expect(finalized.data?.status).toBe('Finalized');
  });
});
