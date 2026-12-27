import type { DepositSettlement } from '../types';

export const MOCK_SETTLEMENTS: DepositSettlement[] = [
  {
    id: 'set-1',
    propertyId: 'prop-1',
    propertyName: 'Oakwood Residences',
    unitNumber: 'Unit 4B',
    agreementId: 'agr-1',
    agreementTitle: 'Oakwood Unit 4B — Residential Lease Agreement',
    tenantId: 'usr-tenant-1',
    tenantName: 'Alex Morgan',
    ownerId: 'usr-owner-1',
    ownerName: 'Daniel Vance',
    securityDeposit: 2250,
    moveOutDate: '2026-12-31',
    notes: 'Preliminary move-out settlement prepared after pre-move-out walkthrough.',
    status: 'In Dispute',
    deductions: [
      {
        id: 'ded-1',
        title: 'Deep Kitchen Appliance Cleaning',
        category: 'Cleaning',
        description: 'Oven interior and stovetop burner drip pan deep cleaning.',
        amount: 140,
        status: 'Pending Review',
        history: [
          {
            id: 'sh-1',
            action: 'Deduction added ($140)',
            actorName: 'Daniel Vance',
            actorRole: 'owner',
            timestamp: '2026-12-21T10:00:00Z',
          },
        ],
      },
      {
        id: 'ded-2',
        title: 'Cabinet Hinge Adjustment',
        category: 'Maintenance',
        description: 'Loose lower-left kitchen cabinet hinge repair.',
        amount: 120,
        status: 'Disputed',
        disputeReason: 'Hinge was already slightly loose at move-in; normal wear and tear.',
        history: [
          {
            id: 'sh-2',
            action: 'Deduction added ($120)',
            actorName: 'Daniel Vance',
            actorRole: 'owner',
            timestamp: '2026-12-21T10:05:00Z',
          },
          {
            id: 'sh-3',
            action: 'Tenant disputed deduction',
            actorName: 'Alex Morgan',
            actorRole: 'tenant',
            note: 'Hinge was already slightly loose at move-in; normal wear and tear.',
            timestamp: '2026-12-22T09:15:00Z',
          },
        ],
      },
    ],
    history: [
      {
        id: 'sh-0',
        action: 'Settlement created',
        actorName: 'Daniel Vance',
        actorRole: 'owner',
        timestamp: '2026-12-21T10:00:00Z',
      },
    ],
    createdAt: '2026-12-21T10:00:00Z',
    updatedAt: '2026-12-22T09:15:00Z',
  },
];
