import { beforeEach, describe, expect, it } from 'vitest';
import { authService } from '../services/authService';
import {
  buildInspectionConditionSummary,
  buildRoomConditionBreakdown,
} from '../services/inspectionReportService';
import { inspectionService } from '../services/inspectionService';

describe('Inspection Condition Report System', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('computes accurate dashboard summary and room condition breakdown', () => {
    const list = inspectionService.list().data;
    const summary = buildInspectionConditionSummary(list);

    expect(summary.total).toBe(list.length);
    expect(summary.moveIn + summary.moveOut).toBe(list.length);
    expect(summary.confirmed).toBeGreaterThanOrEqual(1);

    const first = list[0];
    const breakdown = buildRoomConditionBreakdown(first);
    expect(breakdown.totalRooms).toBe(first.rooms.length);
    expect(breakdown.completedChecklistItems).toBeLessThanOrEqual(breakdown.totalChecklistItems);
  });

  it('persists optional linked agreement reference on created inspection', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const created = inspectionService.create(
      {
        title: 'Oakwood Move-Out Linked Report',
        type: 'Move-Out',
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        rentalId: 'rent-1',
        agreementId: 'agr-1',
        agreementTitle: 'Oakwood Unit 4B — Residential Lease Agreement',
        unitNumber: 'Unit 4B',
        inspectorId: manager.id,
        inspectorName: manager.name,
        scheduledDate: '2026-12-28',
        status: 'In Progress',
        overallNotes: 'Linked to active agreement',
        rooms: [
          {
            id: 'r-1',
            category: 'Living Room',
            name: 'Living Room',
            condition: 'Good',
            notes: 'Minor wall mark',
            items: [
              { id: 'i-1', label: 'Paint', condition: 'Good', notes: 'Checked', completed: true },
            ],
          },
        ],
      },
      manager
    );

    expect(created.success).toBe(true);
    const reloaded = inspectionService.getById(created.data.id).data;
    expect(reloaded?.agreementId).toBe('agr-1');
    expect(reloaded?.agreementTitle).toContain('Oakwood Unit 4B');
  });
});
