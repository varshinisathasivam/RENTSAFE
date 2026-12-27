import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import { depositService } from '../services/depositService';
import { rentalService } from '../services/rentalService';

describe('Deposit Protection & Claims Workflow', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('prevents tenants from creating claims and enforces deposit balance cap', () => {
    const tenant = authService.loginAsDemoRole('tenant').data!;
    const manager = authService.loginAsDemoRole('manager').data!;

    const denied = depositService.create(
      {
        rentalId: 'rent-1',
        roomCategory: 'Kitchen',
        title: 'Unauthorized',
        description: 'Should fail',
        amount: 50,
        evidenceIds: [],
      },
      tenant
    );
    expect(denied.success).toBe(false);

    // rent-1 has $2250 deposit with $120 seeded claim (dc-1) -> $2130 available
    const overCap = depositService.create(
      {
        rentalId: 'rent-1',
        roomCategory: 'Living Room',
        title: 'Excessive claim',
        description: 'Exceeds remaining deposit',
        amount: 2200,
        evidenceIds: [],
      },
      manager
    );
    expect(overCap.success).toBe(false);
  });

  it('supports create, tenant dispute with reason, manager resolve, settle, and live summary', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const tenant = authService.loginAsDemoRole('tenant').data!;
    const rental = rentalService.getById('rent-1').data!;

    const created = depositService.create(
      {
        rentalId: 'rent-1',
        roomCategory: 'Living Room',
        title: 'Entryway Wall Scuff',
        description: 'Touch-up paint estimate',
        amount: 180,
        evidenceIds: ['ev-1'],
        inspectionId: 'insp-2',
      },
      manager
    );
    expect(created.success).toBe(true);

    // Disputing without a reason should fail
    const badDispute = depositService.respondAsTenant(created.data.id, 'Disputed', '  ', tenant);
    expect(badDispute.success).toBe(false);

    // Disputing with a reason succeeds and logs history
    const disputed = depositService.respondAsTenant(
      created.data.id,
      'Disputed',
      'Normal wear and tear per move-in notes.',
      tenant
    );
    expect(disputed.success).toBe(true);
    expect(disputed.data?.status).toBe('Disputed');
    expect(disputed.data?.history.length).toBe(2);

    const summary = depositService.calculateSummary(rental);
    expect(summary.activeClaimed).toBe(300); // 120 + 180
    expect(summary.disputedAmount).toBe(180);
    expect(summary.refundableBalance).toBe(1950);

    // Settle claim and verify settled claims cannot be edited or deleted
    const settled = depositService.updateStatus(created.data.id, 'Settled', 'Agreed.', manager);
    expect(settled.data?.status).toBe('Settled');
    expect(depositService.update(created.data.id, { amount: 100 }, manager).success).toBe(false);
    expect(depositService.remove(created.data.id, manager).success).toBe(false);
  });
});
