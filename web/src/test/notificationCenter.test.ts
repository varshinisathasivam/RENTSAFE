import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import { depositService } from '../services/depositService';
import { evidenceService } from '../services/evidenceService';
import { inspectionService } from '../services/inspectionService';
import { maintenanceService } from '../services/maintenanceService';
import { filterNotifications, notificationService } from '../services/notificationService';

describe('Unified Notification & Activity Center', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('prevents duplicate unread notifications with the same type, title, message, and entityId', () => {
    const first = notificationService.push({
      targetRoles: ['manager', 'tenant'],
      type: 'deposit',
      title: 'Claim Proposed',
      message: 'Kitchen repair ($120)',
      link: '/deposit-protection',
      entityId: 'dc-99',
    });
    const second = notificationService.push({
      targetRoles: ['manager', 'tenant'],
      type: 'deposit',
      title: 'Claim Proposed',
      message: 'Kitchen repair ($120)',
      link: '/deposit-protection',
      entityId: 'dc-99',
    });

    expect(first.data.id).toBe(second.data.id);
    const list = notificationService.listForRole('manager').data;
    expect(list.filter((n) => n.entityId === 'dc-99').length).toBe(1);
  });

  it('generates notifications from deposit, inspection, evidence, and maintenance events', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const tenant = authService.loginAsDemoRole('tenant').data!;

    depositService.create(
      {
        rentalId: 'rent-1',
        roomCategory: 'Kitchen',
        title: 'Test Deposit Claim',
        description: 'Smoke check',
        amount: 50,
        evidenceIds: [],
      },
      manager
    );

    evidenceService.add(
      {
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        inspectionId: 'insp-1',
        inspectionTitle: 'Move-In',
        roomId: 'room-101',
        roomName: 'Living Room',
        roomCategory: 'Living Room',
        description: 'Uploaded photo',
        fileName: 'living-check.png',
        fileSize: 1024,
        mimeType: 'image/png',
        originalDataUrl: 'data:image/png;base64,AA==',
        previewDataUrl: 'data:image/png;base64,AA==',
        uploadedById: manager.id,
        uploadedByName: manager.name,
      },
      manager
    );

    inspectionService.create(
      {
        title: 'Scheduled Inspection Test',
        type: 'Move-Out',
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        rentalId: 'rent-1',
        unitNumber: 'Unit 4B',
        inspectorId: manager.id,
        inspectorName: manager.name,
        scheduledDate: '2026-12-30',
        status: 'In Progress',
        overallNotes: 'Walkthrough scheduled',
        rooms: [],
      },
      manager
    );

    maintenanceService.create(
      {
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        roomName: 'Bathroom',
        title: 'Shower head drip',
        description: 'Minor drip',
        priority: 'Low',
        requestedById: tenant.id,
        requestedByName: tenant.name,
      },
      tenant
    );

    const managerList = notificationService.listForRole('manager').data;
    const tenantList = notificationService.listForRole('tenant').data;

    expect(filterNotifications(tenantList, 'deposit').length).toBeGreaterThanOrEqual(1);
    expect(filterNotifications(managerList, 'evidence').length).toBeGreaterThanOrEqual(1);
    expect(filterNotifications(managerList, 'inspection').length).toBeGreaterThanOrEqual(1);
    expect(filterNotifications(managerList, 'maintenance').length).toBeGreaterThanOrEqual(1);
  });

  it('supports mark read, mark all read, delete, and role-based visibility', () => {
    const target = notificationService.push({
      targetRoles: ['owner'],
      type: 'deposit',
      title: 'Owner Only Alert',
      message: 'Private to owner',
      entityId: 'owner-only-1',
    }).data;

    expect(
      notificationService.listForRole('tenant').data.some((n) => n.id === target.id)
    ).toBe(false);
    expect(
      notificationService.listForRole('owner').data.some((n) => n.id === target.id)
    ).toBe(true);

    notificationService.markAsRead(target.id);
    expect(
      notificationService.listForRole('owner').data.find((n) => n.id === target.id)?.read
    ).toBe(true);

    notificationService.markAllAsRead('owner');
    expect(notificationService.unreadCount('owner')).toBe(0);

    notificationService.remove(target.id);
    expect(
      notificationService.listForRole('owner').data.some((n) => n.id === target.id)
    ).toBe(false);
  });
});
