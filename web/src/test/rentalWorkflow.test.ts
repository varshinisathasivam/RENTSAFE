import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import { rentalService } from '../services/rentalService';

describe('Rental Workflow Validation', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('rejects invalid date ranges, negative deposits, and duplicate active unit rentals', () => {
    const manager = authService.loginAsDemoRole('manager').data!;

    const badDates = rentalService.create(
      {
        propertyId: 'prop-3',
        propertyName: 'Maple Grove Townhouse',
        unitNumber: 'Unit 1',
        tenantId: 'usr-tenant-1',
        tenantName: 'Alex Morgan',
        ownerId: 'usr-owner-1',
        managerId: manager.id,
        startDate: '2027-01-01',
        endDate: '2026-12-01',
        monthlyRent: 2900,
        securityDeposit: 2900,
        status: 'Active',
      },
      manager
    );
    expect(badDates.success).toBe(false);

    const badDeposit = rentalService.create(
      {
        propertyId: 'prop-3',
        propertyName: 'Maple Grove Townhouse',
        unitNumber: 'Unit 1',
        tenantId: 'usr-tenant-1',
        tenantName: 'Alex Morgan',
        ownerId: 'usr-owner-1',
        managerId: manager.id,
        startDate: '2026-05-01',
        endDate: '2027-04-30',
        monthlyRent: 2900,
        securityDeposit: -100,
        status: 'Active',
      },
      manager
    );
    expect(badDeposit.success).toBe(false);

    // rent-1 is already active on prop-1 Unit 4B
    const duplicate = rentalService.create(
      {
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        unitNumber: 'unit 4b',
        tenantId: 'usr-tenant-2',
        tenantName: 'Priya Nair',
        ownerId: 'usr-owner-1',
        managerId: manager.id,
        startDate: '2026-05-01',
        endDate: '2027-04-30',
        monthlyRent: 2250,
        securityDeposit: 2250,
        status: 'Active',
      },
      manager
    );
    expect(duplicate.success).toBe(false);
  });

  it('prevents reopening ended rentals and computes total active deposits', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    expect(rentalService.calculateTotalActiveDeposits()).toBe(5250);

    const reopen = rentalService.update('rent-3', { status: 'Active' }, manager);
    expect(reopen.success).toBe(false);

    const tenant = authService.loginAsDemoRole('tenant').data!;
    expect(rentalService.endRental('rent-1', tenant).success).toBe(false);
  });
});
