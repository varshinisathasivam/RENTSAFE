import { useMemo, useState } from 'react';
import { Download, FileBarChart2, FileSpreadsheet, Printer } from 'lucide-react';
import { Badge, Button, Card, CardHeader, statusTone } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { inspectionService } from '../services/inspectionService';
import { maintenanceService } from '../services/maintenanceService';
import { propertyService } from '../services/propertyService';
import { rentalService } from '../services/rentalService';
import {
  downloadCSV,
  downloadPDFReport,
  type ReportKind,
} from '../services/reportService';
import { CONDITION_SCORE, formatCurrency, formatDate } from '../utils/formatters';

const REPORT_TABS: { key: ReportKind; label: string }[] = [
  { key: 'property', label: 'Property Report' },
  { key: 'rental', label: 'Rental Report' },
  { key: 'inspection', label: 'Inspection Report' },
  { key: 'maintenance', label: 'Maintenance Report' },
  { key: 'comparison', label: 'Move-In / Out Comparison' },
];

export function ReportsPage() {
  const { notify } = useAuth();
  const [activeTab, setActiveTab] = useState<ReportKind>('property');

  const properties = useMemo(() => propertyService.list().data, []);
  const rentals = useMemo(() => rentalService.list().data, []);
  const inspections = useMemo(() => inspectionService.list().data, []);
  const maintenance = useMemo(() => maintenanceService.list().data, []);

  const reportData = useMemo(() => {
    switch (activeTab) {
      case 'property':
        return {
          title: 'Property Portfolio Report',
          subtitle: `${properties.length} properties recorded locally`,
          headers: ['Name', 'Address', 'Type', 'Rooms', 'Available Units', 'Default Rent', 'Status'],
          rows: properties.map((p) => [
            p.name,
            `${p.address}, ${p.city}`,
            p.type,
            p.rooms,
            `${p.availableUnits}/${p.totalUnits}`,
            formatCurrency(p.monthlyRentDefault),
            p.status,
          ]),
          filename: 'rentsafe-property-report',
        };
      case 'rental':
        return {
          title: 'Rental & Deposit Report',
          subtitle: `${rentals.length} rental agreements`,
          headers: ['Property', 'Unit', 'Tenant', 'Start Date', 'End Date', 'Monthly Rent', 'Deposit', 'Status'],
          rows: rentals.map((r) => [
            r.propertyName,
            r.unitNumber,
            r.tenantName,
            formatDate(r.startDate),
            formatDate(r.endDate),
            formatCurrency(r.monthlyRent),
            formatCurrency(r.securityDeposit),
            r.status,
          ]),
          filename: 'rentsafe-rental-report',
        };
      case 'inspection':
        return {
          title: 'Inspection Summary Report',
          subtitle: `${inspections.length} inspections`,
          headers: ['Title', 'Type', 'Property', 'Scheduled', 'Rooms', 'Tenant Ack', 'Owner Ack', 'Status'],
          rows: inspections.map((i) => [
            i.title,
            i.type,
            `${i.propertyName} (${i.unitNumber})`,
            formatDate(i.scheduledDate),
            i.rooms.length,
            i.tenantAck.status,
            i.ownerAck.status,
            i.status,
          ]),
          filename: 'rentsafe-inspection-report',
        };
      case 'maintenance':
        return {
          title: 'Maintenance Requests Report',
          subtitle: `${maintenance.length} maintenance tickets`,
          headers: ['Title', 'Property', 'Room', 'Priority', 'Requested By', 'Assigned', 'Status'],
          rows: maintenance.map((m) => [
            m.title,
            m.propertyName,
            m.roomName,
            m.priority,
            m.requestedByName,
            m.assignedManagerName || 'Unassigned',
            m.status,
          ]),
          filename: 'rentsafe-maintenance-report',
        };
      case 'comparison': {
        const moveIn = inspections.find((i) => i.type === 'Move-In');
        const moveOut = inspections.find((i) => i.type === 'Move-Out');
        const rows: (string | number)[][] = [];
        if (moveIn && moveOut) {
          moveIn.rooms.forEach((inR) => {
            const outR = moveOut.rooms.find((r) => r.category === inR.category);
            const delta = outR
              ? CONDITION_SCORE[outR.condition] - CONDITION_SCORE[inR.condition]
              : 0;
            const change = !outR
              ? 'Not Recorded'
              : delta < 0
                ? 'Deteriorated'
                : delta > 0
                  ? 'Improved'
                  : 'Unchanged';
            rows.push([
              inR.name,
              inR.category,
              inR.condition,
              outR?.condition || 'N/A',
              change,
              outR?.notes || inR.notes || '—',
            ]);
          });
        }
        return {
          title: 'Move-In / Move-Out Comparison Report',
          subtitle:
            moveIn && moveOut
              ? `${moveIn.title} vs ${moveOut.title}`
              : 'Requires both Move-In and Move-Out inspections',
          headers: ['Room', 'Category', 'Move-In Condition', 'Move-Out Condition', 'Change', 'Notes'],
          rows,
          filename: 'rentsafe-comparison-report',
        };
      }
    }
  }, [activeTab, inspections, maintenance, properties, rentals]);

  const totalDeposits = rentals
    .filter((r) => r.status === 'Active' || r.status === 'Ending Soon')
    .reduce((sum, r) => sum + r.securityDeposit, 0);

  return (
    <div className="space-y-6">
      <div className="no-print flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Reports &amp; Exports</h1>
          <p className="mt-1 text-sm text-slate-500">
            Generate printable summaries, client-side PDFs, and CSV exports from local data.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <Button
            variant="outline"
            size="sm"
            icon={<Printer className="h-4 w-4" />}
            onClick={() => window.print()}
          >
            Print Report
          </Button>
          <Button
            variant="outline"
            size="sm"
            icon={<FileSpreadsheet className="h-4 w-4" />}
            onClick={() => {
              downloadCSV(`${reportData.filename}.csv`, reportData.headers, reportData.rows);
              notify('success', 'CSV report downloaded.');
            }}
          >
            Download CSV
          </Button>
          <Button
            size="sm"
            icon={<Download className="h-4 w-4" />}
            onClick={async () => {
              try {
                await downloadPDFReport(
                  reportData.title,
                  reportData.subtitle,
                  reportData.headers,
                  reportData.rows,
                  `${reportData.filename}.pdf`
                );
                notify('success', 'PDF report downloaded.');
              } catch {
                notify('error', 'Failed to generate PDF report.');
              }
            }}
          >
            Download PDF
          </Button>
        </div>
      </div>

      {/* Summary Dashboard */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <p className="text-xs text-slate-500">Properties</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{properties.length}</p>
        </Card>
        <Card>
          <p className="text-xs text-slate-500">Protected Active Deposits</p>
          <p className="mt-1 text-2xl font-bold text-blue-700">{formatCurrency(totalDeposits)}</p>
        </Card>
        <Card>
          <p className="text-xs text-slate-500">Total Inspections</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{inspections.length}</p>
        </Card>
        <Card>
          <p className="text-xs text-slate-500">Maintenance Tickets</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{maintenance.length}</p>
        </Card>
      </div>

      {/* Tabs */}
      <div className="no-print flex flex-wrap gap-2">
        {REPORT_TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => setActiveTab(t.key)}
            className={`rounded-lg border px-3.5 py-2 text-xs font-semibold transition-colors cursor-pointer ${
              activeTab === t.key
                ? 'border-blue-700 bg-blue-700 text-white'
                : 'border-slate-200 bg-white text-slate-600 hover:bg-slate-50'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* Report Table */}
      <Card>
        <CardHeader
          title={reportData.title}
          subtitle={reportData.subtitle}
          action={
            <span className="inline-flex items-center gap-1.5 text-xs text-slate-500">
              <FileBarChart2 className="h-4 w-4 text-blue-700" /> Local Demo Data
            </span>
          }
        />

        {reportData.rows.length === 0 ? (
          <p className="py-8 text-center text-sm text-slate-500">
            No records available for this report yet.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  {reportData.headers.map((h) => (
                    <th key={h} className="px-4 py-3">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {reportData.rows.map((row, idx) => (
                  <tr key={idx} className="hover:bg-slate-50/70">
                    {row.map((cell, cIdx) => {
                      const isLast = cIdx === row.length - 1 && activeTab !== 'comparison';
                      return (
                        <td key={cIdx} className="px-4 py-3 text-xs text-slate-700">
                          {isLast ? (
                            <Badge tone={statusTone(String(cell))}>{cell}</Badge>
                          ) : (
                            cell
                          )}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
