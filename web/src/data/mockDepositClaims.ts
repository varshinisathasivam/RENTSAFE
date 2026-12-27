import type { DepositClaim } from '../types';

export const MOCK_DEPOSIT_CLAIMS: DepositClaim[] = [
  {
    id: 'dc-1',
    rentalId: 'rent-1',
    propertyId: 'prop-1',
    propertyName: 'Oakwood Residences',
    unitNumber: 'Unit 4B',
    tenantId: 'usr-tenant-1',
    tenantName: 'Alex Morgan',
    roomCategory: 'Kitchen',
    title: 'Kitchen Cabinet Hinge Repair',
    description:
      'Proposed repair estimate for loose lower-left cabinet hinge noted during the pre-move-out walkthrough.',
    amount: 120,
    status: 'Proposed',
    evidenceIds: ['ev-3'],
    inspectionId: 'insp-2',
    createdById: 'usr-manager-1',
    createdByName: 'Elena Rostova',
    history: [
      {
        id: 'dce-1',
        action: 'Claim created ($120)',
        actorName: 'Elena Rostova',
        actorRole: 'manager',
        note: 'Linked pre-move-out kitchen photo evidence.',
        timestamp: '2026-12-21T11:30:00Z',
      },
    ],
    createdAt: '2026-12-21T11:30:00Z',
    updatedAt: '2026-12-21T11:30:00Z',
  },
];
