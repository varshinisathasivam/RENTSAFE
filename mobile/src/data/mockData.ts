import type {
  MobileDepositClaim,
  MobileInspection,
  MobileMaintenance,
  MobileNotification,
  MobileProperty,
  MobileRental,
  MobileUser,
} from '../types';

export const DEMO_USERS: MobileUser[] = [
  {
    id: 'usr-tenant-1',
    name: 'Alex Morgan',
    email: 'tenant@rentsafe.demo',
    password: 'Password123!',
    role: 'tenant',
    phone: '(555) 234-5678',
  },
  {
    id: 'usr-owner-1',
    name: 'Daniel Vance',
    email: 'owner@rentsafe.demo',
    password: 'Password123!',
    role: 'owner',
    phone: '(555) 876-5432',
  },
  {
    id: 'usr-manager-1',
    name: 'Elena Rostova',
    email: 'manager@rentsafe.demo',
    password: 'Password123!',
    role: 'manager',
    phone: '(555) 456-7890',
  },
  {
    id: 'usr-admin-1',
    name: 'Marcus Sterling',
    email: 'admin@rentsafe.demo',
    password: 'Password123!',
    role: 'admin',
    phone: '(555) 999-0001',
  },
];

export const INITIAL_PROPERTIES: MobileProperty[] = [
  {
    id: 'prop-1',
    name: 'Oakwood Residences',
    address: '420 Oakwood Ave, Suite 4B',
    city: 'Austin, TX',
    rooms: 4,
    availableUnits: 2,
    totalUnits: 12,
    status: 'Occupied',
    monthlyRent: 2250,
  },
  {
    id: 'prop-2',
    name: 'Harborview Lofts',
    address: '88 Marina Blvd, Unit 204',
    city: 'Seattle, WA',
    rooms: 3,
    availableUnits: 1,
    totalUnits: 8,
    status: 'Occupied',
    monthlyRent: 2650,
  },
  {
    id: 'prop-3',
    name: 'Maple Grove Townhouse',
    address: '1512 Maple Grove Ln',
    city: 'Denver, CO',
    rooms: 5,
    availableUnits: 1,
    totalUnits: 1,
    status: 'Available',
    monthlyRent: 2900,
  },
];

export const INITIAL_RENTALS: MobileRental[] = [
  {
    id: 'rent-1',
    propertyName: 'Oakwood Residences',
    unitNumber: 'Unit 4B',
    tenantId: 'usr-tenant-1',
    tenantName: 'Alex Morgan',
    startDate: '2026-02-01',
    endDate: '2027-01-31',
    monthlyRent: 2250,
    securityDeposit: 2250,
    status: 'Active',
  },
  {
    id: 'rent-2',
    propertyName: 'Harborview Lofts',
    unitNumber: 'Unit 204',
    tenantId: 'usr-tenant-2',
    tenantName: 'Priya Nair',
    startDate: '2026-03-01',
    endDate: '2026-12-31',
    monthlyRent: 2650,
    securityDeposit: 3000,
    status: 'Ending Soon',
  },
];

export const INITIAL_INSPECTIONS: MobileInspection[] = [
  {
    id: 'insp-1',
    title: 'Oakwood Unit 4B — Move-In',
    type: 'Move-In',
    propertyName: 'Oakwood Residences',
    scheduledDate: '2026-02-01',
    status: 'Acknowledged',
    items: [
      { id: 'c-1', label: 'Living Room Walls & Paint', condition: 'Excellent', completed: true },
      { id: 'c-2', label: 'Kitchen Appliances', condition: 'Good', completed: true },
      { id: 'c-3', label: 'Bathroom Plumbing', condition: 'Excellent', completed: true },
    ],
  },
  {
    id: 'insp-2',
    title: 'Oakwood Unit 4B — Pre-Move-Out',
    type: 'Move-Out',
    propertyName: 'Oakwood Residences',
    scheduledDate: '2026-12-20',
    status: 'In Progress',
    items: [
      { id: 'c-4', label: 'Living Room Flooring', condition: 'Good', completed: true },
      { id: 'c-5', label: 'Kitchen Cabinets & Hinges', condition: 'Fair', completed: false },
      { id: 'c-6', label: 'Balcony Railing', condition: 'Good', completed: false },
    ],
  },
];

export const INITIAL_MAINTENANCE: MobileMaintenance[] = [
  {
    id: 'm-1',
    propertyName: 'Oakwood Residences',
    roomName: 'Kitchen',
    title: 'Under-sink P-trap slow drip',
    priority: 'High',
    status: 'In Progress',
    createdAt: '2026-12-20',
  },
  {
    id: 'm-2',
    propertyName: 'Harborview Lofts',
    roomName: 'Bathroom',
    title: 'Exhaust fan rattling noise',
    priority: 'Medium',
    status: 'Pending',
    createdAt: '2026-12-23',
  },
];

export const INITIAL_NOTIFICATIONS: MobileNotification[] = [
  {
    id: 'n-1',
    title: 'Pending Inspection Acknowledgement',
    message: 'Oakwood Unit 4B Pre-Move-Out awaits demo acknowledgement.',
    read: false,
    createdAt: '2026-12-20',
  },
  {
    id: 'n-2',
    title: 'Maintenance Update',
    message: 'Under-sink P-trap slow drip is now In Progress.',
    read: false,
    createdAt: '2026-12-21',
  },
];

export const INITIAL_DEPOSIT_CLAIMS: MobileDepositClaim[] = [
  {
    id: 'dc-1',
    rentalId: 'rent-1',
    propertyName: 'Oakwood Residences',
    unitNumber: 'Unit 4B',
    tenantId: 'usr-tenant-1',
    tenantName: 'Alex Morgan',
    roomName: 'Kitchen',
    title: 'Kitchen Cabinet Hinge Repair',
    description:
      'Proposed repair estimate for loose lower-left cabinet hinge noted during pre-move-out walkthrough.',
    amount: 120,
    status: 'Proposed',
    inspectionTitle: 'Oakwood Unit 4B — Pre-Move-Out',
    evidenceRefs: ['oakwood-4b-kitchen-moveout.svg'],
    history: [
      {
        id: 'dce-1',
        action: 'Claim created ($120)',
        actorName: 'Elena Rostova',
        actorRole: 'manager',
        note: 'Linked pre-move-out kitchen evidence reference.',
        timestamp: '2026-12-21',
      },
    ],
    createdAt: '2026-12-21',
    updatedAt: '2026-12-21',
  },
  {
    id: 'dc-2',
    rentalId: 'rent-2',
    propertyName: 'Harborview Lofts',
    unitNumber: 'Unit 204',
    tenantId: 'usr-tenant-2',
    tenantName: 'Priya Nair',
    roomName: 'Balcony',
    title: 'Balcony Glass Cleaning',
    description: 'Scheduled exterior railing glass cleaning estimate prior to handover.',
    amount: 95,
    status: 'Proposed',
    inspectionTitle: 'Harborview Unit 204 — Move-In',
    evidenceRefs: [],
    history: [
      {
        id: 'dce-2',
        action: 'Claim created ($95)',
        actorName: 'Elena Rostova',
        actorRole: 'manager',
        timestamp: '2026-12-22',
      },
    ],
    createdAt: '2026-12-22',
    updatedAt: '2026-12-22',
  },
];
