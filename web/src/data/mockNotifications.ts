import type { AppNotification } from '../types';

export const MOCK_NOTIFICATIONS: AppNotification[] = [
  {
    id: 'notif-1',
    targetRoles: ['tenant', 'owner'],
    type: 'acknowledgement',
    title: 'Pending Inspection Acknowledgement',
    message: 'Oakwood Unit 4B — Pre-Move-Out Inspection is awaiting your demo acknowledgement.',
    link: '/acknowledgements',
    read: false,
    createdAt: '2026-12-20T16:05:00Z',
  },
  {
    id: 'notif-2',
    targetRoles: ['tenant', 'manager', 'owner'],
    type: 'maintenance',
    title: 'Maintenance Request Updated',
    message: 'Under-sink P-trap slow drip status changed to In Progress.',
    link: '/maintenance',
    read: false,
    createdAt: '2026-12-21T10:16:00Z',
  },
  {
    id: 'notif-3',
    targetRoles: ['manager', 'owner', 'admin'],
    type: 'rental',
    title: 'Rental Ending Soon',
    message: 'Harborview Lofts Unit 204 lease ends on Dec 31, 2026.',
    link: '/rentals',
    read: false,
    createdAt: '2026-12-22T09:00:00Z',
  },
  {
    id: 'notif-4',
    targetRoles: ['manager', 'tenant'],
    type: 'inspection',
    title: 'Inspection Reminder',
    message: 'Harborview Unit 204 Move-In Inspection is still marked In Progress.',
    link: '/inspections',
    read: true,
    createdAt: '2026-12-19T08:30:00Z',
  },
];
