import { useMemo, useState } from 'react';
import {
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  ClipboardCheck,
  Download,
  Edit2,
  Eye,
  Plus,
  Printer,
  Send,
  Trash2,
} from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  Select,
  statusTone,
  Textarea,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { agreementService } from '../services/agreementService';
import { evidenceService } from '../services/evidenceService';
import {
  buildInspectionConditionSummary,
  exportInspectionConditionPDF,
} from '../services/inspectionReportService';
import { inspectionService } from '../services/inspectionService';
import { propertyService } from '../services/propertyService';
import { rentalService } from '../services/rentalService';
import type {
  ChecklistItem,
  ConditionRating,
  Inspection,
  InspectionRoom,
  InspectionType,
  RoomCategory,
} from '../types';
import { formatDate } from '../utils/formatters';
import { generateId } from '../utils/storage';

const ROOM_CATEGORIES: RoomCategory[] = [
  'Living Room',
  'Bedroom',
  'Kitchen',
  'Bathroom',
  'Balcony',
  'Other Areas',
];

const CONDITIONS: ConditionRating[] = ['Excellent', 'Good', 'Fair', 'Damaged'];

function createDefaultRoom(category: RoomCategory = 'Living Room'): InspectionRoom {
  return {
    id: generateId('room'),
    category,
    name: category,
    condition: 'Good',
    notes: '',
    items: [
      {
        id: generateId('chk'),
        label: 'Walls, Paint & Surfaces',
        condition: 'Good',
        notes: '',
        completed: false,
      },
      {
        id: generateId('chk'),
        label: 'Flooring & Fixtures',
        condition: 'Good',
        notes: '',
        completed: false,
      },
    ],
  };
}

export function InspectionsPage() {
  const { user, notify } = useAuth();
  const [inspections, setInspections] = useState<Inspection[]>(() => inspectionService.list().data);
  const properties = useMemo(() => propertyService.list().data, []);
  const rentals = useMemo(() => rentalService.list().data, []);
  const agreements = useMemo(() => agreementService.list().data, []);
  const allEvidence = useMemo(() => evidenceService.list().data, [inspections]);

  const summary = useMemo(
    () => buildInspectionConditionSummary(inspections),
    [inspections]
  );

  const [typeFilter, setTypeFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');

  // Wizard Modal State
  const [wizardOpen, setWizardOpen] = useState(false);
  const [step, setStep] = useState<1 | 2 | 3>(1);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [title, setTitle] = useState('');
  const [type, setType] = useState<InspectionType>('Move-In');
  const [rentalId, setRentalId] = useState(rentals[0]?.id || '');
  const [agreementId, setAgreementId] = useState('');
  const [scheduledDate, setScheduledDate] = useState('2026-12-26');
  const [overallNotes, setOverallNotes] = useState('');
  const [rooms, setRooms] = useState<InspectionRoom[]>([createDefaultRoom('Living Room')]);
  const [wizardError, setWizardError] = useState('');

  // History / Detail view modal
  const [viewing, setViewing] = useState<Inspection | null>(null);

  const canCreateOrEdit = user?.role === 'manager' || user?.role === 'owner' || user?.role === 'admin';

  const refresh = () => setInspections(inspectionService.list().data);

  const filtered = useMemo(() => {
    return inspections.filter((i) => {
      const matchesType = typeFilter === 'ALL' || i.type === typeFilter;
      const matchesStatus = statusFilter === 'ALL' || i.status === statusFilter;
      return matchesType && matchesStatus;
    });
  }, [inspections, typeFilter, statusFilter]);

  const openNewWizard = (presetType: InspectionType) => {
    const defaultRental = rentals[0];
    setEditingId(null);
    setType(presetType);
    setRentalId(defaultRental?.id || '');
    setAgreementId('');
    setTitle(
      defaultRental
        ? `${defaultRental.propertyName} ${defaultRental.unitNumber} — ${presetType} Inspection`
        : `${presetType} Inspection`
    );
    setScheduledDate(new Date().toISOString().slice(0, 10));
    setOverallNotes('');
    setRooms([createDefaultRoom('Living Room'), createDefaultRoom('Kitchen')]);
    setWizardError('');
    setStep(1);
    setWizardOpen(true);
  };

  const openEditWizard = (insp: Inspection) => {
    setEditingId(insp.id);
    setType(insp.type);
    setRentalId(insp.rentalId);
    setAgreementId(insp.agreementId || '');
    setTitle(insp.title);
    setScheduledDate(insp.scheduledDate);
    setOverallNotes(insp.overallNotes);
    setRooms(JSON.parse(JSON.stringify(insp.rooms)) as InspectionRoom[]);
    setWizardError('');
    setStep(1);
    setWizardOpen(true);
  };

  const addRoom = () => {
    setRooms((prev) => [...prev, createDefaultRoom('Bedroom')]);
  };

  const removeRoom = (roomId: string) => {
    if (rooms.length <= 1) return;
    setRooms((prev) => prev.filter((r) => r.id !== roomId));
  };

  const updateRoom = (roomId: string, patch: Partial<InspectionRoom>) => {
    setRooms((prev) => prev.map((r) => (r.id === roomId ? { ...r, ...patch } : r)));
  };

  const addChecklistItem = (roomId: string) => {
    const newItem: ChecklistItem = {
      id: generateId('chk'),
      label: 'New Checklist Item',
      condition: 'Good',
      notes: '',
      completed: false,
    };
    setRooms((prev) =>
      prev.map((r) => (r.id === roomId ? { ...r, items: [...r.items, newItem] } : r))
    );
  };

  const updateChecklistItem = (
    roomId: string,
    itemId: string,
    patch: Partial<ChecklistItem>
  ) => {
    setRooms((prev) =>
      prev.map((r) =>
        r.id === roomId
          ? { ...r, items: r.items.map((it) => (it.id === itemId ? { ...it, ...patch } : it)) }
          : r
      )
    );
  };

  const removeChecklistItem = (roomId: string, itemId: string) => {
    setRooms((prev) =>
      prev.map((r) =>
        r.id === roomId ? { ...r, items: r.items.filter((it) => it.id !== itemId) } : r
      )
    );
  };

  const handleNextStep = () => {
    if (step === 1 && (!title.trim() || !rentalId || !scheduledDate)) {
      setWizardError('Title, rental, and scheduled date are required before continuing.');
      return;
    }
    setWizardError('');
    setStep((s) => ((s + 1) as 1 | 2 | 3));
  };

  const saveInspection = (targetStatus: 'In Progress' | 'Submitted') => {
    if (!user) return;
    if (!title.trim() || !rentalId || !scheduledDate) {
      setWizardError('Title, rental, and scheduled date are required.');
      setStep(1);
      return;
    }

    const normalizedRooms = rooms.map((r) => ({
      ...r,
      name: r.name.trim() || r.category,
    }));

    const rental = rentals.find((r) => r.id === rentalId);
    const prop = properties.find((p) => p.id === rental?.propertyId);
    const agreement = agreements.find((a) => a.id === agreementId);

    const payload = {
      title: title.trim(),
      type,
      propertyId: rental?.propertyId || prop?.id || 'prop-1',
      propertyName: rental?.propertyName || prop?.name || 'Property',
      rentalId,
      agreementId: agreement?.id || undefined,
      agreementTitle: agreement?.title || undefined,
      unitNumber: rental?.unitNumber || 'Unit 1',
      inspectorId: user.id,
      inspectorName: user.name,
      scheduledDate,
      status: targetStatus,
      overallNotes: overallNotes.trim(),
      rooms: normalizedRooms,
    };

    if (editingId) {
      const res = inspectionService.update(editingId, payload, user);
      if (res.success) {
        notify(
          'success',
          targetStatus === 'Submitted'
            ? 'Inspection submitted for tenant & owner acknowledgement.'
            : 'Inspection progress saved.'
        );
        refresh();
        setWizardOpen(false);
      }
    } else {
      const res = inspectionService.create(payload, user);
      if (res.success) {
        notify(
          'success',
          targetStatus === 'Submitted'
            ? 'Inspection created and submitted.'
            : 'Inspection saved in progress.'
        );
        refresh();
        setWizardOpen(false);
      }
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Inspection Management
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Step-by-step move-in and move-out checklists with room-by-room condition ratings.
          </p>
        </div>
        {canCreateOrEdit && (
          <div className="flex flex-wrap gap-2">
            <Button
              variant="outline"
              icon={<Plus className="h-4 w-4" />}
              onClick={() => openNewWizard('Move-In')}
            >
              New Move-In Inspection
            </Button>
            <Button
              icon={<Plus className="h-4 w-4" />}
              onClick={() => openNewWizard('Move-Out')}
            >
              New Move-Out Inspection
            </Button>
          </div>
        )}
      </div>

      {/* Condition Summary Dashboard */}
      <div className="no-print grid grid-cols-2 gap-3 sm:grid-cols-5">
        <Card padding="sm">
          <p className="text-[11px] font-medium text-slate-500">Total Inspections</p>
          <p className="mt-1 text-xl font-bold text-slate-900">{summary.total}</p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-blue-700">Move-In / Move-Out</p>
          <p className="mt-1 text-xl font-bold text-blue-700">
            {summary.moveIn} / {summary.moveOut}
          </p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-emerald-700">Confirmed</p>
          <p className="mt-1 text-xl font-bold text-emerald-700">{summary.confirmed}</p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-amber-700">Pending / In Progress</p>
          <p className="mt-1 text-xl font-bold text-amber-700">{summary.pending}</p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-rose-700">Disputed</p>
          <p className="mt-1 text-xl font-bold text-rose-700">{summary.disputed}</p>
        </Card>
      </div>

      <Card padding="sm">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Select
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Inspection Types' },
              { value: 'Move-In', label: 'Move-In' },
              { value: 'Move-Out', label: 'Move-Out' },
            ]}
          />
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Statuses' },
              { value: 'Draft', label: 'Draft' },
              { value: 'In Progress', label: 'In Progress' },
              { value: 'Submitted', label: 'Submitted' },
              { value: 'Acknowledged', label: 'Acknowledged' },
              { value: 'Changes Requested', label: 'Changes Requested' },
            ]}
          />
        </div>
      </Card>

      {filtered.length === 0 ? (
        <EmptyState
          icon={<ClipboardCheck className="h-6 w-6" />}
          title="No inspections found"
          description="Create a move-in or move-out inspection to begin documenting property condition."
        />
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {filtered.map((insp) => {
            const totalItems = insp.rooms.reduce((sum, r) => sum + r.items.length, 0);
            const completedItems = insp.rooms.reduce(
              (sum, r) => sum + r.items.filter((i) => i.completed).length,
              0
            );
            return (
              <Card key={insp.id} className="flex flex-col justify-between">
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="flex items-center gap-2">
                        <Badge tone={insp.type === 'Move-In' ? 'blue' : 'indigo'}>
                          {insp.type}
                        </Badge>
                        <Badge tone={statusTone(insp.status)}>{insp.status}</Badge>
                      </div>
                      <h3 className="mt-2 text-base font-semibold text-slate-900">{insp.title}</h3>
                      <p className="text-xs text-slate-500">
                        {insp.propertyName} ({insp.unitNumber}) • Scheduled:{' '}
                        {formatDate(insp.scheduledDate)}
                      </p>
                    </div>
                  </div>

                  <div className="mt-4 flex flex-wrap gap-2">
                    {insp.rooms.map((r) => (
                      <span
                        key={r.id}
                        className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs text-slate-700"
                      >
                        <span className="font-medium">{r.name}:</span>
                        <Badge tone={statusTone(r.condition)}>{r.condition}</Badge>
                      </span>
                    ))}
                  </div>

                  <div className="mt-4">
                    <div className="mb-1 flex justify-between text-xs text-slate-500">
                      <span>Checklist Completion</span>
                      <span>
                        {completedItems} / {totalItems} items
                      </span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100">
                      <div
                        className="h-full rounded-full bg-blue-700 transition-all"
                        style={{
                          width: `${totalItems ? Math.round((completedItems / totalItems) * 100) : 0}%`,
                        }}
                      />
                    </div>
                  </div>
                </div>

                <div className="mt-4 flex justify-end gap-2 border-t border-slate-100 pt-3">
                  <Button
                    size="sm"
                    variant="ghost"
                    icon={<Eye className="h-3.5 w-3.5" />}
                    onClick={() => setViewing(insp)}
                  >
                    History &amp; Details
                  </Button>
                  {canCreateOrEdit && (
                    <Button
                      size="sm"
                      variant="outline"
                      icon={<Edit2 className="h-3.5 w-3.5" />}
                      onClick={() => openEditWizard(insp)}
                    >
                      Edit Checklist
                    </Button>
                  )}
                </div>
              </Card>
            );
          })}
        </div>
      )}

      {/* Step-by-Step Inspection Wizard */}
      <Modal
        open={wizardOpen}
        onClose={() => setWizardOpen(false)}
        title={editingId ? 'Edit Inspection Checklist' : `New ${type} Inspection`}
        subtitle={`Step ${step} of 3 — ${
          step === 1
            ? 'Property & Rental Setup'
            : step === 2
              ? 'Rooms & Checklist Items'
              : 'Review & Submit'
        }`}
        maxWidth="2xl"
      >
        {/* Step Indicator */}
        <div className="mb-6 grid grid-cols-3 gap-2">
          {[
            { num: 1, label: '1. Setup' },
            { num: 2, label: '2. Rooms & Checklist' },
            { num: 3, label: '3. Review & Submit' },
          ].map((s) => (
            <button
              key={s.num}
              type="button"
              onClick={() => setStep(s.num as 1 | 2 | 3)}
              className={`rounded-lg border px-3 py-2 text-xs font-semibold transition-colors cursor-pointer ${
                step === s.num
                  ? 'border-blue-700 bg-blue-700 text-white'
                  : 'border-slate-200 bg-slate-50 text-slate-600 hover:bg-slate-100'
              }`}
            >
              {s.label}
            </button>
          ))}
        </div>

        {wizardError && (
          <div className="mb-4 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
            {wizardError}
          </div>
        )}

        {step === 1 && (
          <div className="space-y-4">
            <Input
              label="Inspection Title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
            />
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <Select
                label="Inspection Type"
                value={type}
                onChange={(e) => setType(e.target.value as InspectionType)}
                options={[
                  { value: 'Move-In', label: 'Move-In' },
                  { value: 'Move-Out', label: 'Move-Out' },
                ]}
              />
              <Input
                label="Scheduled Date"
                type="date"
                value={scheduledDate}
                onChange={(e) => setScheduledDate(e.target.value)}
                required
              />
            </div>
            <Select
              label="Property & Rental"
              value={rentalId}
              onChange={(e) => setRentalId(e.target.value)}
              options={rentals.map((r) => ({
                value: r.id,
                label: `${r.propertyName} (${r.unitNumber}) — ${r.tenantName}`,
              }))}
            />
            <Select
              label="Linked Rental Agreement (Optional)"
              value={agreementId}
              onChange={(e) => setAgreementId(e.target.value)}
              options={[
                { value: '', label: 'None' },
                ...agreements.map((a) => ({
                  value: a.id,
                  label: `${a.title} (${a.status})`,
                })),
              ]}
            />
            <Textarea
              label="Overall Notes"
              rows={3}
              value={overallNotes}
              onChange={(e) => setOverallNotes(e.target.value)}
              placeholder="Summarize general property readiness or key observations..."
            />
          </div>
        )}

        {step === 2 && (
          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <p className="text-sm font-medium text-slate-700">
                Inspection Rooms ({rooms.length})
              </p>
              <Button size="sm" variant="outline" icon={<Plus className="h-3.5 w-3.5" />} onClick={addRoom}>
                Add Room
              </Button>
            </div>

            {rooms.map((room, rIdx) => (
              <div
                key={room.id}
                className="rounded-xl border border-slate-200 bg-slate-50/70 p-4 space-y-3"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-xs font-bold uppercase tracking-wider text-blue-700">
                    Room {rIdx + 1}
                  </span>
                  {rooms.length > 1 && (
                    <button
                      type="button"
                      onClick={() => removeRoom(room.id)}
                      className="inline-flex items-center gap-1 text-xs text-rose-600 hover:underline cursor-pointer"
                    >
                      <Trash2 className="h-3.5 w-3.5" /> Remove Room
                    </button>
                  )}
                </div>

                <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                  <Select
                    label="Category"
                    value={room.category}
                    onChange={(e) =>
                      updateRoom(room.id, { category: e.target.value as RoomCategory })
                    }
                    options={ROOM_CATEGORIES.map((c) => ({ value: c, label: c }))}
                  />
                  <Input
                    label="Room Name"
                    value={room.name}
                    onChange={(e) => updateRoom(room.id, { name: e.target.value })}
                  />
                  <Select
                    label="Room Condition"
                    value={room.condition}
                    onChange={(e) =>
                      updateRoom(room.id, { condition: e.target.value as ConditionRating })
                    }
                    options={CONDITIONS.map((c) => ({ value: c, label: c }))}
                  />
                </div>

                <Input
                  label="Room Notes"
                  value={room.notes}
                  onChange={(e) => updateRoom(room.id, { notes: e.target.value })}
                  placeholder="Condition observations for this room..."
                />

                <div className="space-y-2 pt-1">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-slate-600">Checklist Items</span>
                    <button
                      type="button"
                      onClick={() => addChecklistItem(room.id)}
                      className="text-xs font-medium text-blue-700 hover:underline cursor-pointer"
                    >
                      + Add Checklist Item
                    </button>
                  </div>

                  {room.items.map((item) => (
                    <div
                      key={item.id}
                      className="grid grid-cols-1 gap-2 rounded-lg border border-slate-200 bg-white p-2.5 sm:grid-cols-12 sm:items-center"
                    >
                      <label className="flex items-center gap-2 sm:col-span-4 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={item.completed}
                          onChange={(e) =>
                            updateChecklistItem(room.id, item.id, { completed: e.target.checked })
                          }
                          className="h-4 w-4 rounded border-slate-300 text-blue-700"
                        />
                        <input
                          type="text"
                          value={item.label}
                          onChange={(e) =>
                            updateChecklistItem(room.id, item.id, { label: e.target.value })
                          }
                          className="w-full text-xs font-medium text-slate-800 focus:outline-none"
                        />
                      </label>

                      <div className="sm:col-span-3">
                        <select
                          value={item.condition}
                          onChange={(e) =>
                            updateChecklistItem(room.id, item.id, {
                              condition: e.target.value as ConditionRating,
                            })
                          }
                          className="w-full rounded border border-slate-200 px-2 py-1 text-xs"
                        >
                          {CONDITIONS.map((c) => (
                            <option key={c} value={c}>
                              {c}
                            </option>
                          ))}
                        </select>
                      </div>

                      <div className="sm:col-span-4">
                        <input
                          type="text"
                          placeholder="Item note..."
                          value={item.notes}
                          onChange={(e) =>
                            updateChecklistItem(room.id, item.id, { notes: e.target.value })
                          }
                          className="w-full rounded border border-slate-200 px-2 py-1 text-xs"
                        />
                      </div>

                      <div className="flex justify-end sm:col-span-1">
                        <button
                          type="button"
                          onClick={() => removeChecklistItem(room.id, item.id)}
                          aria-label="Remove checklist item"
                          className="rounded p-1 text-slate-400 hover:bg-rose-50 hover:text-rose-600 cursor-pointer"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>
        )}

        {step === 3 && (
          <div className="space-y-4 text-sm">
            <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
              <h4 className="font-semibold text-slate-900">{title}</h4>
              <p className="mt-1 text-xs text-slate-600">
                Type: <strong>{type}</strong> • Scheduled: <strong>{formatDate(scheduledDate)}</strong>{' '}
                • Rooms: <strong>{rooms.length}</strong>
              </p>
              {overallNotes && <p className="mt-2 text-xs text-slate-700">{overallNotes}</p>}
            </div>

            <div className="space-y-2">
              {rooms.map((r) => (
                <div
                  key={r.id}
                  className="flex items-center justify-between rounded-lg border border-slate-200 px-4 py-2.5"
                >
                  <div>
                    <p className="font-medium text-slate-900">
                      {r.name} <span className="text-xs text-slate-500">({r.category})</span>
                    </p>
                    <p className="text-xs text-slate-500">
                      {r.items.filter((i) => i.completed).length} of {r.items.length} checklist items
                      completed
                    </p>
                  </div>
                  <Badge tone={statusTone(r.condition)}>{r.condition}</Badge>
                </div>
              ))}
            </div>
          </div>
        )}

        <div className="mt-6 flex flex-wrap items-center justify-between gap-2 border-t border-slate-200 pt-4">
          <Button
            type="button"
            variant="outline"
            disabled={step === 1}
            icon={<ChevronLeft className="h-4 w-4" />}
            onClick={() => setStep((s) => (s > 1 ? ((s - 1) as 1 | 2 | 3) : s))}
          >
            Previous
          </Button>

          <div className="flex flex-wrap gap-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => saveInspection('In Progress')}
            >
              Save Progress
            </Button>
            {step < 3 ? (
              <Button
                type="button"
                onClick={handleNextStep}
              >
                Next <ChevronRight className="h-4 w-4" />
              </Button>
            ) : (
              <Button
                type="button"
                icon={<Send className="h-4 w-4" />}
                onClick={() => saveInspection('Submitted')}
              >
                Submit Inspection
              </Button>
            )}
          </div>
        </div>
      </Modal>

      {/* Detail / History Modal */}
      <Modal
        open={Boolean(viewing)}
        onClose={() => setViewing(null)}
        title={viewing?.title || 'Inspection Details'}
        maxWidth="xl"
      >
        {viewing && (
          <div className="space-y-4 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
              <div className="space-y-0.5 text-xs text-slate-600">
                <p>
                  Inspector: <strong>{viewing.inspectorName}</strong> • Scheduled:{' '}
                  {formatDate(viewing.scheduledDate)}
                </p>
                {viewing.agreementTitle && (
                  <p>
                    Linked Agreement: <strong>{viewing.agreementTitle}</strong>
                  </p>
                )}
              </div>
              <div className="flex gap-2">
                <Badge tone="blue">{viewing.type}</Badge>
                <Badge tone={statusTone(viewing.status)}>{viewing.status}</Badge>
              </div>
            </div>

            {viewing.overallNotes && (
              <div className="rounded-lg bg-slate-50 p-3 text-xs text-slate-700">
                <strong>Overall Notes:</strong> {viewing.overallNotes}
              </div>
            )}

            {/* Confirmation Statuses */}
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs">
                <div className="flex items-center justify-between">
                  <span className="font-semibold text-slate-700">Tenant Confirmation</span>
                  <Badge tone={statusTone(viewing.tenantAck.status)}>
                    {viewing.tenantAck.status}
                  </Badge>
                </div>
                {viewing.tenantAck.comment && (
                  <p className="mt-1 italic text-slate-600">"{viewing.tenantAck.comment}"</p>
                )}
              </div>
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs">
                <div className="flex items-center justify-between">
                  <span className="font-semibold text-slate-700">Owner Confirmation</span>
                  <Badge tone={statusTone(viewing.ownerAck.status)}>
                    {viewing.ownerAck.status}
                  </Badge>
                </div>
                {viewing.ownerAck.comment && (
                  <p className="mt-1 italic text-slate-600">"{viewing.ownerAck.comment}"</p>
                )}
              </div>
            </div>

            <div className="space-y-3">
              {viewing.rooms.map((r) => {
                const roomPhotos = allEvidence.filter(
                  (ev) => ev.inspectionId === viewing.id && ev.roomId === r.id
                );
                return (
                  <div key={r.id} className="rounded-xl border border-slate-200 p-4">
                    <div className="flex items-center justify-between">
                      <h4 className="font-semibold text-slate-900">
                        {r.name} ({r.category})
                      </h4>
                      <Badge tone={statusTone(r.condition)}>{r.condition}</Badge>
                    </div>
                    {r.notes && <p className="mt-1 text-xs text-slate-600">{r.notes}</p>}
                    <ul className="mt-3 space-y-1.5">
                      {r.items.map((it) => (
                        <li key={it.id} className="flex items-center justify-between text-xs">
                          <span className="flex items-center gap-1.5 text-slate-700">
                            <CheckCircle2
                              className={`h-3.5 w-3.5 ${
                                it.completed ? 'text-emerald-600' : 'text-slate-300'
                              }`}
                            />
                            {it.label}
                            {it.notes && <span className="text-slate-400">— {it.notes}</span>}
                          </span>
                          <Badge tone={statusTone(it.condition)}>{it.condition}</Badge>
                        </li>
                      ))}
                    </ul>
                    {roomPhotos.length > 0 && (
                      <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-3">
                        {roomPhotos.map((ev) => (
                          <div
                            key={ev.id}
                            className="overflow-hidden rounded-lg border border-slate-200"
                          >
                            <img
                              src={ev.previewDataUrl}
                              alt={ev.description}
                              className="h-20 w-full object-cover"
                            />
                            <p className="truncate p-1 text-[10px] text-slate-500">
                              {ev.description}
                            </p>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>

            <div className="no-print flex flex-wrap justify-end gap-2 border-t border-slate-200 pt-3">
              <Button
                size="sm"
                variant="outline"
                icon={<Printer className="h-4 w-4" />}
                onClick={() => window.print()}
              >
                Print Report
              </Button>
              <Button
                size="sm"
                icon={<Download className="h-4 w-4" />}
                onClick={async () => {
                  try {
                    await exportInspectionConditionPDF(viewing, allEvidence);
                    notify('success', 'Condition report PDF downloaded.');
                  } catch {
                    notify('error', 'Failed to export condition report PDF.');
                  }
                }}
              >
                Download PDF Report
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
