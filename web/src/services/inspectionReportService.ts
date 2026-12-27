import type { ConditionRating, EvidenceItem, Inspection } from '../types';
import { formatDate, formatDateTime } from '../utils/formatters';

export interface InspectionDashboardSummary {
  total: number;
  moveIn: number;
  moveOut: number;
  confirmed: number;
  pending: number;
  disputed: number;
}

export interface RoomConditionBreakdown {
  totalRooms: number;
  totalChecklistItems: number;
  completedChecklistItems: number;
  completionPct: number;
  byCondition: Record<ConditionRating, number>;
}

export function buildInspectionConditionSummary(
  inspections: Inspection[]
): InspectionDashboardSummary {
  return inspections.reduce<InspectionDashboardSummary>(
    (acc, insp) => {
      acc.total += 1;
      if (insp.type === 'Move-In') acc.moveIn += 1;
      if (insp.type === 'Move-Out') acc.moveOut += 1;
      if (insp.status === 'Acknowledged') acc.confirmed += 1;
      else if (insp.status === 'Changes Requested') acc.disputed += 1;
      else acc.pending += 1;
      return acc;
    },
    { total: 0, moveIn: 0, moveOut: 0, confirmed: 0, pending: 0, disputed: 0 }
  );
}

export function buildRoomConditionBreakdown(inspection: Inspection): RoomConditionBreakdown {
  const byCondition: Record<ConditionRating, number> = {
    Excellent: 0,
    Good: 0,
    Fair: 0,
    Damaged: 0,
  };
  let totalChecklistItems = 0;
  let completedChecklistItems = 0;

  inspection.rooms.forEach((room) => {
    byCondition[room.condition] += 1;
    totalChecklistItems += room.items.length;
    completedChecklistItems += room.items.filter((it) => it.completed).length;
  });

  return {
    totalRooms: inspection.rooms.length,
    totalChecklistItems,
    completedChecklistItems,
    completionPct:
      totalChecklistItems > 0
        ? Math.round((completedChecklistItems / totalChecklistItems) * 100)
        : 0,
    byCondition,
  };
}

export async function exportInspectionConditionPDF(
  inspection: Inspection,
  evidenceItems: EvidenceItem[]
): Promise<void> {
  const [{ jsPDF }, { default: autoTable }] = await Promise.all([
    import('jspdf'),
    import('jspdf-autotable'),
  ]);

  const doc = new jsPDF();
  const breakdown = buildRoomConditionBreakdown(inspection);
  const linkedEvidence = evidenceItems.filter((ev) => ev.inspectionId === inspection.id);
  let y = 16;

  doc.setFontSize(15);
  doc.setTextColor(29, 78, 216);
  doc.text('RENTSAFE — Property Condition Report', 14, y);
  y += 7;

  doc.setFontSize(12);
  doc.setTextColor(15, 23, 42);
  doc.text(inspection.title, 14, y);
  y += 6;

  doc.setFontSize(8.5);
  doc.setTextColor(100, 116, 139);
  doc.text(
    `Type: ${inspection.type}  •  Status: ${inspection.status}  •  Date: ${formatDate(inspection.scheduledDate)}  •  Inspector: ${inspection.inspectorName}`,
    14,
    y
  );
  y += 5;
  doc.text(
    `Property: ${inspection.propertyName} (${inspection.unitNumber})` +
      (inspection.agreementTitle ? `  •  Agreement: ${inspection.agreementTitle}` : ''),
    14,
    y
  );
  y += 6;
  doc.text(
    `Summary: ${breakdown.totalRooms} room(s) • ${breakdown.completedChecklistItems}/${breakdown.totalChecklistItems} items completed (${breakdown.completionPct}%) • ${linkedEvidence.length} evidence photo(s)`,
    14,
    y
  );
  y += 8;

  const rows: string[][] = [];
  inspection.rooms.forEach((room) => {
    const roomEvCount = linkedEvidence.filter((e) => e.roomId === room.id).length;
    if (room.items.length === 0) {
      rows.push([room.name, room.category, room.condition, '—', room.notes || '—', `${roomEvCount}`]);
      return;
    }
    room.items.forEach((item) => {
      rows.push([
        room.name,
        room.category,
        item.condition,
        `${item.completed ? 'Done' : 'Pending'} — ${item.label}`,
        item.notes || room.notes || '—',
        `${roomEvCount}`,
      ]);
    });
  });

  autoTable(doc, {
    startY: y,
    head: [['Room', 'Category', 'Condition', 'Checklist Item', 'Notes', 'Photos']],
    body: rows,
    styles: { fontSize: 8, cellPadding: 2.5 },
    headStyles: { fillColor: [29, 78, 216], textColor: 255 },
    alternateRowStyles: { fillColor: [248, 250, 252] },
  });

  const finalY =
    ((doc as unknown as { lastAutoTable?: { finalY?: number } }).lastAutoTable?.finalY || y + 30) +
    10;
  let sigY = finalY > 240 ? (doc.addPage(), 20) : finalY;

  doc.setFontSize(10);
  doc.setTextColor(15, 23, 42);
  doc.text('Party Confirmations (Demo Records — Not Legally Verified Signatures)', 14, sigY);
  sigY += 6;

  doc.setFontSize(8.5);
  doc.setTextColor(71, 85, 105);
  const tenantLine = inspection.tenantAck.date
    ? `Tenant: ${inspection.tenantAck.status} by ${inspection.tenantAck.byUserName} (${formatDateTime(inspection.tenantAck.date)})${inspection.tenantAck.comment ? ` — "${inspection.tenantAck.comment}"` : ''}`
    : `Tenant: ${inspection.tenantAck.status}`;
  const ownerLine = inspection.ownerAck.date
    ? `Owner: ${inspection.ownerAck.status} by ${inspection.ownerAck.byUserName} (${formatDateTime(inspection.ownerAck.date)})${inspection.ownerAck.comment ? ` — "${inspection.ownerAck.comment}"` : ''}`
    : `Owner: ${inspection.ownerAck.status}`;

  doc.text(doc.splitTextToSize(tenantLine, 180), 14, sigY);
  sigY += 8;
  doc.text(doc.splitTextToSize(ownerLine, 180), 14, sigY);

  doc.save(`${inspection.title.toLowerCase().replace(/[^a-z0-9]+/g, '-')}-condition-report.pdf`);
}
