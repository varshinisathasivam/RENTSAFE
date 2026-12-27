import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  Camera,
  CheckCircle2,
  Edit2,
  Eye,
  History,
  Plus,
  Search,
  ShieldCheck,
  Trash2,
  XCircle,
} from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  CardHeader,
  ConfirmDialog,
  EmptyState,
  Input,
  Modal,
  Select,
  statusTone,
  Textarea,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { depositService } from '../services/depositService';
import { evidenceService } from '../services/evidenceService';
import { inspectionService } from '../services/inspectionService';
import { rentalService } from '../services/rentalService';
import type { DepositClaim, DepositClaimStatus, RoomCategory } from '../types';
import { formatCurrency, formatDateTime } from '../utils/formatters';

const ROOM_CATEGORIES: RoomCategory[] = [
  'Living Room',
  'Bedroom',
  'Kitchen',
  'Bathroom',
  'Balcony',
  'Other Areas',
];

export function DepositProtectionPage() {
  const { user, notify } = useAuth();
  const [claims, setClaims] = useState<DepositClaim[]>(() =>
    user ? depositService.listForUser(user).data : []
  );
  const rentals = useMemo(() => (user ? rentalService.listForUser(user).data : []), [user]);
  const evidence = useMemo(() => evidenceService.list().data, []);
  const inspections = useMemo(() => inspectionService.list().data, []);

  const [selectedRentalId, setSelectedRentalId] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [search, setSearch] = useState('');

  // Create / Edit modal state
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [rentalId, setRentalId] = useState(rentals[0]?.id || '');
  const [roomCategory, setRoomCategory] = useState<RoomCategory>('Kitchen');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [amount, setAmount] = useState('');
  const [inspectionId, setInspectionId] = useState('');
  const [evidenceIds, setEvidenceIds] = useState<string[]>([]);
  const [formError, setFormError] = useState('');

  // Detail / Respond / Resolve modal
  const [viewing, setViewing] = useState<DepositClaim | null>(null);
  const [responseNote, setResponseNote] = useState('');
  const [deleting, setDeleting] = useState<DepositClaim | null>(null);

  const canManage = user?.role === 'owner' || user?.role === 'manager' || user?.role === 'admin';

  const refresh = () => {
    if (user) setClaims(depositService.listForUser(user).data);
  };

  const summaries = useMemo(() => {
    return rentals.map((r) => ({
      rental: r,
      summary: depositService.calculateSummary(r),
    }));
  }, [rentals, claims]);

  const totals = useMemo(() => {
    return summaries.reduce(
      (acc, item) => ({
        deposit: acc.deposit + item.summary.securityDeposit,
        claimed: acc.claimed + item.summary.activeClaimed,
        disputed: acc.disputed + item.summary.disputedAmount,
        refundable: acc.refundable + item.summary.refundableBalance,
      }),
      { deposit: 0, claimed: 0, disputed: 0, refundable: 0 }
    );
  }, [summaries]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return claims.filter((c) => {
      const matchRental = selectedRentalId === 'ALL' || c.rentalId === selectedRentalId;
      const matchStatus = statusFilter === 'ALL' || c.status === statusFilter;
      const matchSearch =
        !q ||
        c.title.toLowerCase().includes(q) ||
        c.propertyName.toLowerCase().includes(q) ||
        c.tenantName.toLowerCase().includes(q) ||
        c.roomCategory.toLowerCase().includes(q);
      return matchRental && matchStatus && matchSearch;
    });
  }, [claims, selectedRentalId, statusFilter, search]);

  const selectedRentalForForm = rentals.find((r) => r.id === rentalId);
  const matchingEvidence = evidence.filter(
    (e) => !selectedRentalForForm || e.propertyId === selectedRentalForForm.propertyId
  );
  const matchingInspections = inspections.filter(
    (i) => !selectedRentalForForm || i.rentalId === selectedRentalForForm.id
  );

  const openCreate = () => {
    const defaultRental = rentals.find((r) => r.status !== 'Ended') || rentals[0];
    setEditingId(null);
    setRentalId(defaultRental?.id || '');
    setRoomCategory('Kitchen');
    setTitle('');
    setDescription('');
    setAmount('');
    setInspectionId('');
    setEvidenceIds([]);
    setFormError('');
    setFormOpen(true);
  };

  const openEdit = (claim: DepositClaim) => {
    setEditingId(claim.id);
    setRentalId(claim.rentalId);
    setRoomCategory(claim.roomCategory);
    setTitle(claim.title);
    setDescription(claim.description);
    setAmount(String(claim.amount));
    setInspectionId(claim.inspectionId || '');
    setEvidenceIds(claim.evidenceIds);
    setFormError('');
    setFormOpen(true);
  };

  const toggleEvidenceId = (id: string) => {
    setEvidenceIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const handleSubmitClaim = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    const numericAmount = Number(amount);
    if (!title.trim() || !description.trim()) {
      setFormError('Title and description are required.');
      return;
    }
    if (!Number.isFinite(numericAmount) || numericAmount <= 0) {
      setFormError('Enter a valid deduction amount greater than zero.');
      return;
    }

    if (editingId) {
      const res = depositService.update(
        editingId,
        { roomCategory, title, description, amount: numericAmount, evidenceIds },
        user
      );
      if (!res.success) {
        setFormError(res.message || 'Unable to update claim.');
        return;
      }
      notify('success', 'Deposit claim updated.');
    } else {
      const res = depositService.create(
        {
          rentalId,
          roomCategory,
          title,
          description,
          amount: numericAmount,
          evidenceIds,
          inspectionId: inspectionId || undefined,
        },
        user
      );
      if (!res.success) {
        setFormError(res.message || 'Unable to create claim.');
        return;
      }
      notify('success', 'Deposit claim created and notification sent.');
    }

    refresh();
    setFormOpen(false);
  };

  const handleTenantResponse = (decision: 'Approved' | 'Disputed') => {
    if (!user || !viewing) return;
    const res = depositService.respondAsTenant(viewing.id, decision, responseNote, user);
    if (!res.success) {
      notify('error', res.message || 'Unable to record response.');
      return;
    }
    notify('success', res.message || `Claim marked as ${decision}.`);
    setViewing(res.data);
    setResponseNote('');
    refresh();
  };

  const handleManagerStatus = (status: Exclude<DepositClaimStatus, 'Proposed'>) => {
    if (!user || !viewing) return;
    const res = depositService.updateStatus(viewing.id, status, responseNote, user);
    if (!res.success) {
      notify('error', res.message || 'Unable to update status.');
      return;
    }
    notify('success', res.message || `Claim marked as ${status}.`);
    setViewing(res.data);
    setResponseNote('');
    refresh();
  };

  const confirmDelete = () => {
    if (!user || !deleting) return;
    const res = depositService.remove(deleting.id, user);
    if (res.success) {
      notify('info', 'Deposit claim deleted.');
      refresh();
      if (viewing?.id === deleting.id) setViewing(null);
    } else {
      notify('error', res.message || 'Unable to delete claim.');
    }
    setDeleting(null);
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Deposit Protection &amp; Claims
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Track security deposit balances, link inspection evidence to claims, resolve disputes,
            and monitor refundable amounts.
          </p>
        </div>
        {canManage && rentals.length > 0 && (
          <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
            New Deposit Claim
          </Button>
        )}
      </div>

      {/* Demo Notice */}
      <div className="flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-900">
        <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-blue-700" />
        <p className="text-xs leading-relaxed text-blue-800">
          <strong>Demo Ledger Notice:</strong> Deposit claims, disputes, and settlements are stored
          locally in browser LocalStorage for demonstration purposes. They are not legally binding
          escrow transactions or financial advice.
        </p>
      </div>

      {/* Summary KPIs */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <p className="text-xs font-medium text-slate-500">Total Security Deposits</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">
            {formatCurrency(totals.deposit)}
          </p>
        </Card>
        <Card>
          <p className="text-xs font-medium text-blue-700">Active Claims / Deductions</p>
          <p className="mt-1 text-2xl font-bold text-blue-700">
            {formatCurrency(totals.claimed)}
          </p>
        </Card>
        <Card>
          <p className="text-xs font-medium text-rose-700">Disputed Amount</p>
          <p className="mt-1 text-2xl font-bold text-rose-700">
            {formatCurrency(totals.disputed)}
          </p>
        </Card>
        <Card>
          <p className="text-xs font-medium text-emerald-700">Protected / Refundable Balance</p>
          <p className="mt-1 text-2xl font-bold text-emerald-700">
            {formatCurrency(totals.refundable)}
          </p>
        </Card>
      </div>

      {/* Per-Rental Protection Bars */}
      {summaries.length > 0 && (
        <Card>
          <CardHeader
            title="Deposit Protection by Rental"
            subtitle="Live balance reflecting active (non-rejected) claims"
          />
          <div className="space-y-4">
            {summaries.map(({ rental, summary }) => (
              <div
                key={rental.id}
                className="rounded-lg border border-slate-100 bg-slate-50 p-3.5"
              >
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <div>
                    <span className="font-semibold text-slate-900">
                      {rental.propertyName} — {rental.unitNumber}
                    </span>
                    <span className="ml-2 text-slate-500">Tenant: {rental.tenantName}</span>
                  </div>
                  <div className="flex items-center gap-3 font-medium">
                    <span className="text-blue-700">
                      Claimed: {formatCurrency(summary.activeClaimed)}
                    </span>
                    <span className="text-emerald-700">
                      Refundable: {formatCurrency(summary.refundableBalance)} /{' '}
                      {formatCurrency(summary.securityDeposit)}
                    </span>
                  </div>
                </div>
                <div className="mt-2 h-2 w-full overflow-hidden rounded-full bg-slate-200">
                  <div
                    className="h-full rounded-full bg-blue-700 transition-all duration-300"
                    style={{ width: `${summary.deductionPct}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </Card>
      )}

      {/* Filters */}
      <Card padding="sm">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search claims by title, property, tenant, or room..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          </div>
          <Select
            value={selectedRentalId}
            onChange={(e) => setSelectedRentalId(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Rentals' },
              ...rentals.map((r) => ({
                value: r.id,
                label: `${r.propertyName} (${r.unitNumber})`,
              })),
            ]}
          />
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Statuses' },
              { value: 'Proposed', label: 'Proposed' },
              { value: 'Disputed', label: 'Disputed' },
              { value: 'Approved', label: 'Approved' },
              { value: 'Rejected', label: 'Rejected' },
              { value: 'Settled', label: 'Settled' },
            ]}
          />
        </div>
      </Card>

      {/* Claims List */}
      {filtered.length === 0 ? (
        <EmptyState
          icon={<ShieldCheck className="h-6 w-6" />}
          title="No deposit claims found"
          description="No claims match your current filter. All unencumbered deposits remain protected."
          action={
            canManage && rentals.length > 0 ? (
              <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
                New Deposit Claim
              </Button>
            ) : undefined
          }
        />
      ) : (
        <div className="space-y-3">
          {filtered.map((claim) => (
            <Card key={claim.id} className="transition-colors hover:border-blue-200">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={statusTone(claim.status)}>{claim.status}</Badge>
                    <Badge tone="slate">{claim.roomCategory}</Badge>
                    <span className="text-xs text-slate-500">
                      {claim.propertyName} ({claim.unitNumber}) • Tenant: {claim.tenantName}
                    </span>
                  </div>
                  <h3 className="text-base font-semibold text-slate-900">{claim.title}</h3>
                  <p className="text-xs text-slate-600">{claim.description}</p>
                  <div className="flex flex-wrap items-center gap-3 pt-1 text-[11px] text-slate-500">
                    <span className="inline-flex items-center gap-1">
                      <Camera className="h-3.5 w-3.5" />
                      {claim.evidenceIds.length} evidence item(s)
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <History className="h-3.5 w-3.5" />
                      {claim.history.length} event(s)
                    </span>
                    <span>Updated {formatDateTime(claim.updatedAt)}</span>
                  </div>
                </div>

                <div className="flex flex-col items-end gap-2">
                  <span className="text-lg font-bold text-slate-900">
                    {formatCurrency(claim.amount)}
                  </span>
                  <div className="flex items-center gap-1.5">
                    <Button
                      size="sm"
                      variant="outline"
                      icon={<Eye className="h-3.5 w-3.5" />}
                      onClick={() => {
                        setViewing(claim);
                        setResponseNote('');
                      }}
                    >
                      {user?.role === 'tenant' && claim.status === 'Proposed'
                        ? 'Respond'
                        : 'Review'}
                    </Button>
                    {canManage && claim.status !== 'Settled' && (
                      <>
                        <Button
                          size="sm"
                          variant="ghost"
                          icon={<Edit2 className="h-3.5 w-3.5" />}
                          onClick={() => openEdit(claim)}
                        >
                          Edit
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          className="text-rose-600 hover:bg-rose-50"
                          icon={<Trash2 className="h-3.5 w-3.5" />}
                          onClick={() => setDeleting(claim)}
                        >
                          Delete
                        </Button>
                      </>
                    )}
                  </div>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Create / Edit Claim Modal */}
      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editingId ? 'Edit Deposit Claim' : 'New Deposit Claim'}
        subtitle="Claims are validated against the rental's remaining security deposit balance."
      >
        <form onSubmit={handleSubmitClaim} className="space-y-4">
          {formError && (
            <p className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {formError}
            </p>
          )}

          {!editingId && (
            <Select
              label="Rental Agreement"
              value={rentalId}
              onChange={(e) => {
                setRentalId(e.target.value);
                setEvidenceIds([]);
                setInspectionId('');
              }}
              options={rentals.map((r) => ({
                value: r.id,
                label: `${r.propertyName} (${r.unitNumber}) — Deposit: ${formatCurrency(r.securityDeposit)}`,
              }))}
            />
          )}

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Room Category"
              value={roomCategory}
              onChange={(e) => setRoomCategory(e.target.value as RoomCategory)}
              options={ROOM_CATEGORIES.map((c) => ({ value: c, label: c }))}
            />
            <Input
              label="Deduction Amount ($)"
              type="number"
              min={1}
              step="0.01"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              required
            />
          </div>

          <Input
            label="Claim Title"
            placeholder="e.g., Wall repainting in living room"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />

          <Textarea
            label="Claim Description"
            rows={3}
            placeholder="Describe the documented issue and repair estimate basis..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            required
          />

          {!editingId && matchingInspections.length > 0 && (
            <Select
              label="Related Inspection (Optional)"
              value={inspectionId}
              onChange={(e) => setInspectionId(e.target.value)}
              options={[
                { value: '', label: 'None' },
                ...matchingInspections.map((i) => ({ value: i.id, label: i.title })),
              ]}
            />
          )}

          <div>
            <span className="mb-1.5 block text-sm font-medium text-slate-700">
              Attach Supporting Evidence ({evidenceIds.length} selected)
            </span>
            {matchingEvidence.length === 0 ? (
              <p className="text-xs text-slate-500">
                No uploaded evidence found for this property yet.
              </p>
            ) : (
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {matchingEvidence.map((ev) => {
                  const checked = evidenceIds.includes(ev.id);
                  return (
                    <label
                      key={ev.id}
                      className={`flex cursor-pointer items-center gap-2 rounded-lg border p-2 text-xs transition-colors ${
                        checked ? 'border-blue-500 bg-blue-50/70' : 'border-slate-200 bg-white'
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleEvidenceId(ev.id)}
                        className="h-4 w-4 rounded border-slate-300 text-blue-700"
                      />
                      <img
                        src={ev.previewDataUrl}
                        alt={ev.roomName}
                        className="h-8 w-10 rounded object-cover"
                      />
                      <span className="min-w-0 flex-1 truncate">
                        <strong className="block text-slate-800">{ev.roomName}</strong>
                        <span className="text-slate-500">{ev.fileName}</span>
                      </span>
                    </label>
                  );
                })}
              </div>
            )}
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">{editingId ? 'Save Changes' : 'Create Claim'}</Button>
          </div>
        </form>
      </Modal>

      {/* Review / Dispute / Resolve Modal */}
      <Modal
        open={Boolean(viewing)}
        onClose={() => setViewing(null)}
        title={viewing?.title || 'Deposit Claim Details'}
        subtitle="Demo deposit protection record with full status audit history"
        maxWidth="xl"
      >
        {viewing && (
          <div className="space-y-5 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
              <div className="space-y-0.5">
                <p className="text-xs text-slate-500">
                  {viewing.propertyName} ({viewing.unitNumber}) • Tenant: {viewing.tenantName}
                </p>
                <p className="text-xl font-bold text-slate-900">{formatCurrency(viewing.amount)}</p>
              </div>
              <div className="flex gap-2">
                <Badge tone="slate">{viewing.roomCategory}</Badge>
                <Badge tone={statusTone(viewing.status)}>{viewing.status}</Badge>
              </div>
            </div>

            <p className="rounded-lg bg-slate-50 p-3 text-xs text-slate-700">
              {viewing.description}
            </p>

            {/* Attached Evidence */}
            <div>
              <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
                Linked Evidence ({viewing.evidenceIds.length})
              </h4>
              {viewing.evidenceIds.length === 0 ? (
                <p className="text-xs text-slate-500">No evidence attached to this claim.</p>
              ) : (
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                  {viewing.evidenceIds.map((id) => {
                    const ev = evidence.find((e) => e.id === id);
                    if (!ev) return null;
                    return (
                      <div
                        key={id}
                        className="overflow-hidden rounded-lg border border-slate-200"
                      >
                        <img
                          src={ev.previewDataUrl}
                          alt={ev.description}
                          className="h-24 w-full object-cover"
                        />
                        <p className="truncate p-1.5 text-[11px] text-slate-600">
                          {ev.roomName} — {ev.fileName}
                        </p>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Tenant Response Section */}
            {user?.role === 'tenant' &&
              viewing.status !== 'Settled' &&
              viewing.status !== 'Rejected' && (
                <div className="space-y-3 border-t border-slate-200 pt-4">
                  <Textarea
                    label="Tenant Response / Dispute Reason"
                    rows={2}
                    placeholder="Add a comment or explain why you are disputing this claim..."
                    value={responseNote}
                    onChange={(e) => setResponseNote(e.target.value)}
                  />
                  <div className="flex flex-wrap justify-end gap-2">
                    <Button
                      variant="outline"
                      className="border-rose-200 text-rose-700 hover:bg-rose-50"
                      icon={<XCircle className="h-4 w-4" />}
                      onClick={() => handleTenantResponse('Disputed')}
                    >
                      Dispute Claim
                    </Button>
                    <Button
                      icon={<CheckCircle2 className="h-4 w-4" />}
                      onClick={() => handleTenantResponse('Approved')}
                    >
                      Accept Claim
                    </Button>
                  </div>
                </div>
              )}

            {/* Manager / Owner Resolution Section */}
            {canManage && viewing.status !== 'Settled' && (
              <div className="space-y-3 border-t border-slate-200 pt-4">
                <Textarea
                  label="Resolution Note (Optional)"
                  rows={2}
                  placeholder="Document reasoning for approving, rejecting, or settling..."
                  value={responseNote}
                  onChange={(e) => setResponseNote(e.target.value)}
                />
                <div className="flex flex-wrap justify-end gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    className="border-rose-200 text-rose-700 hover:bg-rose-50"
                    onClick={() => handleManagerStatus('Rejected')}
                  >
                    Reject Claim
                  </Button>
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => handleManagerStatus('Approved')}
                  >
                    Approve Claim
                  </Button>
                  <Button
                    size="sm"
                    icon={<CheckCircle2 className="h-4 w-4" />}
                    onClick={() => handleManagerStatus('Settled')}
                  >
                    Mark as Settled
                  </Button>
                </div>
              </div>
            )}

            {/* Audit History */}
            <div className="space-y-2 border-t border-slate-200 pt-4">
              <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Audit History ({viewing.history.length})
              </h4>
              <ul className="space-y-2">
                {viewing.history.map((ev) => (
                  <li
                    key={ev.id}
                    className="rounded-lg border border-slate-100 bg-slate-50 p-2.5 text-xs"
                  >
                    <div className="flex flex-wrap justify-between gap-2 font-semibold text-slate-800">
                      <span>{ev.action}</span>
                      <span className="font-normal text-slate-400">
                        {formatDateTime(ev.timestamp)}
                      </span>
                    </div>
                    <p className="mt-0.5 text-slate-500">
                      {ev.actorName} ({ev.actorRole})
                      {ev.note && ` — ${ev.note}`}
                    </p>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(deleting)}
        onClose={() => setDeleting(null)}
        onConfirm={confirmDelete}
        title="Delete Deposit Claim"
        message={`Remove "${deleting?.title}" (${deleting ? formatCurrency(deleting.amount) : ''}) from the local deposit ledger?`}
        confirmLabel="Delete Claim"
      />
    </div>
  );
}
