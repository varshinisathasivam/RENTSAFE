import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import { propertyService } from '../services/propertyService';

describe('Property Validation & Authorization', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('blocks tenant role from creating, updating, or deleting properties', () => {
    const tenant = authService.loginAsDemoRole('tenant').data!;
    const createRes = propertyService.create(
      {
        name: 'Unauthorized Prop',
        address: '123 Fake St',
        city: 'Austin',
        state: 'TX',
        postalCode: '78701',
        type: 'House',
        rooms: 3,
        totalUnits: 1,
        availableUnits: 1,
        status: 'Available',
        description: 'Should fail',
        ownerId: 'usr-owner-1',
        managerId: 'usr-manager-1',
        monthlyRentDefault: 1800,
      },
      tenant
    );
    expect(createRes.success).toBe(false);
    expect(propertyService.update('prop-1', { status: 'Available' }, tenant).success).toBe(false);
    expect(propertyService.remove('prop-1', tenant).success).toBe(false);
  });

  it('prevents duplicate properties and rejects invalid unit/rent values', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const existing = propertyService.list().data[0];

    const dup = propertyService.create(
      {
        name: `  ${existing.name}  `,
        address: existing.address.toUpperCase(),
        city: existing.city,
        state: existing.state,
        postalCode: existing.postalCode,
        type: existing.type,
        rooms: existing.rooms,
        totalUnits: existing.totalUnits,
        availableUnits: existing.availableUnits,
        status: 'Available',
        description: 'Duplicate',
        ownerId: existing.ownerId,
        managerId: existing.managerId,
        monthlyRentDefault: existing.monthlyRentDefault,
      },
      manager
    );
    expect(dup.success).toBe(false);

    const badUnits = propertyService.update(
      existing.id,
      { availableUnits: existing.totalUnits + 5 },
      manager
    );
    expect(badUnits.success).toBe(false);

    const badRent = propertyService.update(existing.id, { monthlyRentDefault: 0 }, manager);
    expect(badRent.success).toBe(false);
  });
});
