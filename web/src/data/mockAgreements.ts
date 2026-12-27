import type { AgreementClause, RentalAgreement } from '../types';

export interface AgreementTemplate {
  id: string;
  name: string;
  description: string;
  defaultPaymentDueDay: number;
  clauses: Omit<AgreementClause, 'id'>[];
}

export const AGREEMENT_TEMPLATES: AgreementTemplate[] = [
  {
    id: 'tpl-standard',
    name: 'Standard 12-Month Residential Lease',
    description: 'Comprehensive yearly residential lease covering rent, deposit, maintenance, and inspections.',
    defaultPaymentDueDay: 1,
    clauses: [
      {
        title: 'Security Deposit Protection',
        content:
          'The security deposit is held against documented damages beyond normal wear and tear, verified through move-in and move-out inspection records.',
      },
      {
        title: 'Rent Payment & Due Date',
        content:
          'Monthly rent is payable on or before the agreed payment due day each calendar month.',
      },
      {
        title: 'Maintenance & Care',
        content:
          'Tenant agrees to keep the premises clean and promptly report plumbing, electrical, or structural issues through RENTSAFE.',
      },
      {
        title: 'Move-Out Inspection',
        content:
          'Both parties agree to participate in a joint move-out walkthrough and review documented photographic evidence prior to deposit settlement.',
      },
    ],
  },
  {
    id: 'tpl-short-term',
    name: 'Short-Term Furnished Agreement',
    description: 'Fixed short-term agreement for furnished apartments and temporary stays.',
    defaultPaymentDueDay: 1,
    clauses: [
      {
        title: 'Furnishings Inventory',
        content:
          'All listed furniture and appliances remain property of the owner and must be returned in baseline condition excluding normal wear.',
      },
      {
        title: 'Utilities & House Rules',
        content:
          'Tenant shall observe building quiet hours and keep utility usage within reasonable residential limits.',
      },
      {
        title: 'Early Termination Notice',
        content:
          'Either party must provide written notice at least 15 days prior to requesting early termination.',
      },
    ],
  },
  {
    id: 'tpl-monthly',
    name: 'Month-to-Month Rental Agreement',
    description: 'Flexible rolling monthly agreement with 30-day termination notice.',
    defaultPaymentDueDay: 5,
    clauses: [
      {
        title: 'Renewal & Notice',
        content:
          'This agreement renews monthly unless either party delivers at least 30 days written notice before the end of a rental period.',
      },
      {
        title: 'Condition Documentation',
        content:
          'Baseline photos and inspection checklists captured in RENTSAFE serve as the shared reference for the premises.',
      },
    ],
  },
];

export const MOCK_AGREEMENTS: RentalAgreement[] = [
  {
    id: 'agr-1',
    title: 'Oakwood Unit 4B — Residential Lease Agreement',
    templateName: 'Standard 12-Month Residential Lease',
    propertyId: 'prop-1',
    propertyName: 'Oakwood Residences',
    propertyAddress: '420 Oakwood Avenue, Suite 4B, Austin, TX 78704',
    unitNumber: 'Unit 4B',
    tenantId: 'usr-tenant-1',
    tenantName: 'Alex Morgan',
    ownerId: 'usr-owner-1',
    ownerName: 'Daniel Vance',
    monthlyRent: 2250,
    securityDeposit: 2250,
    startDate: '2026-02-01',
    endDate: '2027-01-31',
    paymentDueDay: 1,
    additionalTerms: 'Includes one covered parking space and access to shared courtyard.',
    clauses: AGREEMENT_TEMPLATES[0].clauses.map((c, idx) => ({
      id: `cl-seed-${idx + 1}`,
      ...c,
    })),
    status: 'Pending Signature',
    createdById: 'usr-manager-1',
    createdByName: 'Elena Rostova',
    createdAt: '2026-01-25T12:00:00Z',
    updatedAt: '2026-01-25T12:30:00Z',
  },
];
