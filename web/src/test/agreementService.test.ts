import { beforeEach, describe, expect, it } from 'vitest';
import { AGREEMENT_TEMPLATES } from '../data/mockAgreements';
import { agreementService, resolveAgreementStatus } from '../services/agreementService';
import { authService } from '../services/authService';

const SAMPLE_SIG = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==';

describe('Rental Agreement Generator & E-Sign Workflow', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('validates agreement fields and blocks tenant draft creation', () => {
    const tenant = authService.loginAsDemoRole('tenant').data!;
    const manager = authService.loginAsDemoRole('manager').data!;
    const baseClauses = AGREEMENT_TEMPLATES[0].clauses.map((c, i) => ({ id: `c-${i}`, ...c }));

    const baseInput = {
      title: 'Maple Grove Lease',
      templateName: AGREEMENT_TEMPLATES[0].name,
      propertyId: 'prop-3',
      propertyName: 'Maple Grove Townhouse',
      propertyAddress: '1512 Maple Grove Ln, Denver, CO',
      unitNumber: 'Unit 1',
      tenantId: 'usr-tenant-1',
      tenantName: 'Alex Morgan',
      ownerId: 'usr-owner-1',
      ownerName: 'Daniel Vance',
      monthlyRent: 2900,
      securityDeposit: 2900,
      startDate: '2027-01-01',
      endDate: '2027-12-31',
      paymentDueDay: 1,
      additionalTerms: '',
      clauses: baseClauses,
    };

    expect(agreementService.createDraft(baseInput, tenant).success).toBe(false);
    expect(
      agreementService.createDraft({ ...baseInput, endDate: '2026-12-01' }, manager).success
    ).toBe(false);
    expect(
      agreementService.createDraft({ ...baseInput, paymentDueDay: 31 }, manager).success
    ).toBe(false);
  });

  it('enforces Draft -> Pending Signature -> Signed workflow and blocks duplicate signatures', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const tenant = authService.loginAsDemoRole('tenant').data!;
    const owner = authService.loginAsDemoRole('owner').data!;

    const draft = agreementService.createDraft(
      {
        title: 'Test Lease Agreement',
        templateName: AGREEMENT_TEMPLATES[0].name,
        propertyId: 'prop-3',
        propertyName: 'Maple Grove Townhouse',
        propertyAddress: '1512 Maple Grove Ln, Denver, CO',
        unitNumber: 'Unit 1',
        tenantId: tenant.id,
        tenantName: tenant.name,
        ownerId: owner.id,
        ownerName: owner.name,
        monthlyRent: 2900,
        securityDeposit: 2900,
        startDate: '2027-01-01',
        endDate: '2027-12-31',
        paymentDueDay: 5,
        additionalTerms: 'No smoking',
        clauses: [{ id: 'c1', title: 'Deposit', content: 'Standard deposit clause.' }],
      },
      manager
    );
    expect(draft.success).toBe(true);
    expect(draft.data.status).toBe('Draft');

    // Cannot sign while still Draft
    expect(agreementService.sign(draft.data.id, tenant, SAMPLE_SIG).success).toBe(false);

    // Submit for signature
    const submitted = agreementService.submitForSignature(draft.data.id, manager);
    expect(submitted.data?.status).toBe('Pending Signature');

    // Cannot delete or edit once submitted
    expect(agreementService.deleteDraft(draft.data.id, manager).success).toBe(false);

    // Tenant signs -> still Pending Signature
    const tenantSigned = agreementService.sign(draft.data.id, tenant, SAMPLE_SIG);
    expect(tenantSigned.success).toBe(true);
    expect(tenantSigned.data?.status).toBe('Pending Signature');

    // Duplicate tenant signature rejected
    expect(agreementService.sign(draft.data.id, tenant, SAMPLE_SIG).success).toBe(false);

    // Owner signs -> transitions to Signed
    const fullySigned = agreementService.sign(draft.data.id, owner, SAMPLE_SIG);
    expect(fullySigned.success).toBe(true);
    expect(fullySigned.data?.status).toBe('Signed');
  });

  it('marks unsigned agreements past end date as Expired', () => {
    const expired = resolveAgreementStatus(
      {
        id: 'old',
        title: 'Old Lease',
        templateName: 'Standard',
        propertyId: 'prop-1',
        propertyName: 'Oakwood',
        propertyAddress: '420 Oakwood Ave',
        unitNumber: 'Unit 2A',
        tenantId: 'usr-tenant-1',
        tenantName: 'Alex Morgan',
        ownerId: 'usr-owner-1',
        ownerName: 'Daniel Vance',
        monthlyRent: 2000,
        securityDeposit: 2000,
        startDate: '2024-01-01',
        endDate: '2024-12-31',
        paymentDueDay: 1,
        additionalTerms: '',
        clauses: [],
        status: 'Pending Signature',
        createdById: 'usr-manager-1',
        createdByName: 'Elena Rostova',
        createdAt: '2024-01-01T00:00:00Z',
        updatedAt: '2024-01-01T00:00:00Z',
      },
      '2026-12-27'
    );
    expect(expired).toBe('Expired');
  });
});
