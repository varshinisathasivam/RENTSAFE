import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Download,
  Eye,
  Plus,
  Printer,
  Scale,
  Search,
  Send,
  Trash2,
  XCircle,
} from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  EmptyState,
  Input,
  Modal,
  Select,
  statusTone,
  Textarea,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { agreementService } from '../services/agreementService';
import { authService } from '../services/authService';
import { propertyService } from '../services/propertyService';
import {
  calculateDashboardSettlementMetrics,
  calculateSettlementTotals,
  exportSettlementPDF,
  settlementService,
} from '../services/settlementService';
import type { DeductionCategory, DepositSettlement, SettlementDeduction } from '../types';
import { formatCurrency, formatDate, formatDateTime } from '../utils/formatters';

const CATEGORIES: DeductionCategory[] = [
  'Property Damage',
  'Cleaning',
  'Maintenance',
  'Unpaid Rent',
  'Utility Bills',
  'Other',
];

export function DepositSettlementsPage() {
  const { user, notify } = useAuth();
  const [settlements, setSettlements] = useState<DepositSettlement[]>(() =>
    user ? settlementService.listForUser(user).data : []
  );
  const properties = useMemo(() => propertyService.list().data, []);
  const agreements = useMemo(() => agreementService.list().data, []);
  const tenants = useMemo(() => authService.getUsersByRole('tenant'), []);
  const owners = useMemo(() => authService.getUsersByRole('owner'), []);

  // Filters
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [fromDate, setFromDate] = useState('');

  // Create Settlement Modal
  const [createOpen, setCreateOpen] = useState(false);
  const [propertyId, setPropertyId] = useState(properties[0]?.id || '');
  const [agreementId, setAgreementId] = useState('');
  const [unitNumber, setUnitNumber] = useState('Unit 4B');
  const [tenantId, setTenantId] = useState(tenants[0]?.id || '');
  const [ownerId, setOwnerId] = useState(owners[0]?.id || '');
  const [securityDeposit, setSecurityDeposit] = useState('2250');
  const [moveOutDate, setMoveOutDate] = useState('2026-12-31');
  const [notes, setNotes] = useState('');
  const [createError, setCreateError] = useState('');

  // Active Settlement Review Modal
  const [active, setActive] = useState<DepositSettlement | null>(null);
  const [dedTitle, setDedTitle] = useState('');
  const [dedCategory, setDedCategory] = useState<DeductionCategory>('Property Damage');
  const [dedDesc, setDedDesc] = useState('');
  const [dedAmount, setDedAmount] = useState('');
  const [dedEvidence, setDedEvidence] = useState('');
  const [dedError, setDedError] = useState('');

  // Per-deduction response / dispute inputs
  const [noteByDed, setNoteByDed] = useState<Record<string, string>>({});
  const [disputeEvidenceByDed, setDisputeEvidenceByDed] = useState<Record<string, string>>({});
  const [confirmFinalize, setConfirmFinalize] = useState<DepositSettlement | null>(null);
  const [deletingDed, setDeletingDed] = useState<SettlementDeduction | null>(null);

  const canManage = user?.role === 'owner' || user?.role === 'manager' || user?.role === 'admin';

  const refresh = (keepActiveId?: string) => {
    if (!user) return;
    const list = settlementService.listForUser(user).data;
    setSettlements(list);
    if (keepActiveId) {
      setActive(list.find((s) => s.id === keepActiveId) || null);
    }
  };

  const metrics = useMemo(
    () => calculateDashboardSettlementMetrics(settlements),
    [settlements]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return settlements.filter((s) => {
      const matchStatus = statusFilter === 'ALL' || s.status === statusFilter;
      const matchDate = !fromDate || s.moveOutDate >= fromDate;
      const matchQ =
        !q ||
        s.propertyName.toLowerCase().includes(q) ||
        s.tenantName.toLowerCase().includes(q) ||
        s.unitNumber.toLowerCase().includes(q);
      return matchStatus && matchDate && matchQ;
    });
  }, [settlements, search, statusFilter, fromDate]);

  const handleImagePick = (
    e: React.ChangeEvent<HTMLInputElement>,
    cb: (dataUrl: string) => void
  ) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      notify('error', 'Please select a valid image file.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') cb(reader.result);
    };
    reader.readAsDataURL(file);
  };

  const handleCreateSettlement = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    const prop = properties.find((p) => p.id === propertyId);
    const agr = agreements.find((a) => a.id === agreementId);
    const tenant = tenants.find((t) => t.id === tenantId);
    const owner = owners.find((o) => o.id === ownerId);

    const res = settlementService.create(
      {
        propertyId,
        propertyName: prop?.name || 'Property',
        unitNumber,
        agreementId: agr?.id,
        agreementTitle: agr?.title,
        tenantId,
        tenantName: tenant?.name || 'Tenant',
        ownerId,
        ownerName: owner?.name || 'Owner',
        securityDeposit: Number(securityDeposit),
        moveOutDate,
        notes,
      },
      user
    );
    if (!res.success) {
      setCreateError(res.message || 'Unable to create settlement.');
      return;
    }
    notify('success', 'Deposit settlement created.');
    setCreateOpen(false);
    setCreateError('');
    refresh();
  };

  const handleAddDeduction = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !active) return;
    const res = settlementService.addDeduction(
      active.id,
      {
        title: dedTitle,
        category: dedCategory,
        description: dedDesc,
        amount: Number(dedAmount),
        evidenceDataUrl: dedEvidence || undefined,
      },
      user
    );
    if (!res.success) {
      setDedError(res.message || 'Unable to add deduction.');
      return;
    }
    setDedTitle('');
    setDedDesc('');
    setDedAmount('');
    setDedEvidence('');
    setDedError('');
    notify('success', 'Deduction added.');
    refresh(active.id);
  };

  const handleRemoveDeduction = () => {
    if (!user || !active || !deletingDed) return;
    const res = settlementService.removeDeduction(active.id, deletingDed.id, user);
    if (res.success) {
      notify('info', 'Deduction removed.');
      refresh(active.id);
    } else {
      notify('error', res.message || 'Failed to remove deduction.');
    }
    setDeletingDed(null);
  };

  const handleFinalize = () => {
    if (!user || !confirmFinalize) return;
    const res = settlementService.finalize(confirmFinalize.id, user);
    if (res.success) {
      notify('success', 'Settlement finalized.');
      refresh(confirmFinalize.id);
    } else {
      notify('error', res.message || 'Cannot finalize yet.');
    }
    setConfirmFinalize(null);
  };

  const handleDownloadPDF = async (s: DepositSettlement) => {
    try {
      await exportSettlementPDF(s);
      notify('success', 'Settlement PDF downloaded.');
    } catch {
      notify('error', 'Failed to export settlement PDF.');
    }
  };

  return (
    <div className="space-y-6">
      <div className="no-print flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Smart Deposit Settlement &amp; Disputes
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Calculate move-out refunds, manage itemized deductions, and resolve disputes with full
            audit history.
          </p>
        </div>
        {canManage && (
          <Button icon={<Plus className="h-4 w-4" />} onClick={() => setCreateOpen(true)}>
            New Settlement
          </Button>
        )}
      </div>

      <div className="no-print flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-xs text-blue-900">
        <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-blue-700" />
        <span>
          <strong>Local Demo Settlement Notice:</strong> Data persists locally in browser
          LocalStorage with no cross-device sync, escrow, or automatic money transfers.
        </span>
      </div>

      {/* KPI Dashboard */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
        <Card padding="sm">
          <p className="text-[11px] font-medium text-slate-500">Total Deposits</p>
          <p className="mt-1 text-lg font-bold text-slate-900">
            {formatCurrency(metrics.totalDeposits)}
          </p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-blue-700">Total Deductions</p>
          <p className="mt-1 text-lg font-bold text-blue-700">
            {formatCurrency(metrics.totalDeductions)}
          </p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-emerald-700">Total Refundable</p>
          <p className="mt-1 text-lg font-bold text-emerald-700">
            {formatCurrency(metrics.totalRefundable)}
          </p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-amber-700">Pending Reviews</p>
          <p className="mt-1 text-lg font-bold text-amber-700">{metrics.pendingReviews}</p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-rose-700">Active Disputes</p>
          <p className="mt-1 text-lg font-bold text-rose-700">{metrics.activeDisputes}</p>
        </Card>
        <Card padding="sm">
          <p className="text-[11px] font-medium text-emerald-700">Resolved Disputes</p>
          <p className="mt-1 text-lg font-bold text-emerald-700">{metrics.resolvedDisputes}</p>
        </Card>
      </div>

      {/* Filters */}
      <Card padding="sm" className="no-print">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search by property, tenant, or unit..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm focus:border-blue-600 focus:outline-none"
            />
          </div>
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Statuses' },
              { value: 'Draft', label: 'Draft' },
              { value: 'Pending Tenant Review', label: 'Pending Tenant Review' },
              { value: 'In Dispute', label: 'In Dispute' },
              { value: 'Finalized', label: 'Finalized' },
            ]}
          />
          <input
            type="date"
            aria-label="Filter move-out date from"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          />
        </div>
      </Card>

      {/* Settlement List */}
      {filtered.length === 0 ? (
        <EmptyState
          icon={<Scale className="h-6 w-6" />}
          title="No settlements found"
          description="Create a move-out deposit settlement or adjust your search filters."
        />
      ) : (
        <div className="space-y-4">
          {filtered.map((s) => {
            const t = calculateSettlementTotals(s);
            return (
              <Card key={s.id} className="rs-card-lift">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone={statusTone(s.status)}>{s.status}</Badge>
                      <span className="text-xs text-slate-500">
                        Move-Out: {formatDate(s.moveOutDate)}
                      </span>
                    </div>
                    <h3 className="text-base font-semibold text-slate-900">
                      {s.propertyName} — {s.unitNumber}
                    </h3>
                    <p className="text-xs text-slate-500">
                      Owner: {s.ownerName} • Tenant: {s.tenantName} • {s.deductions.length}{' '}
                      deduction(s)
                    </p>
                    <p className="text-xs font-medium text-slate-700">
                      Deposit: {formatCurrency(t.securityDeposit)} • Deductions:{' '}
                      <span className="text-blue-700">{formatCurrency(t.totalDeductions)}</span> •
                      Refundable:{' '}
                      <span className="text-emerald-700">{formatCurrency(t.refundableAmount)}</span>
                    </p>
                  </div>

                  <div className="flex flex-wrap gap-1.5">
                    <Button
                      size="sm"
                      variant="outline"
                      icon={<Eye className="h-3.5 w-3.5" />}
                      onClick={() => setActive(s)}
                    >
                      Manage / Review
                    </Button>
                    <Button
                      size="sm"
                      variant="secondary"
                      icon={<Download className="h-3.5 w-3.5" />}
                      onClick={() => handleDownloadPDF(s)}
                    >
                      PDF
                    </Button>
                    {canManage && s.status === 'Draft' && (
                      <Button
                        size="sm"
                        icon={<Send className="h-3.5 w-3.5" />}
                        onClick={() => {
                          const res = settlementService.submitForReview(s.id, user!);
                          if (res.success) {
                            notify('success', 'Sent for tenant review.');
                            refresh();
                          }
                        }}
                      >
                        Submit
                      </Button>
                    )}
                  </div>
                </div>
              </Card>
            );
          })}
        </div>
      )}

      {/* Create Settlement Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Deposit Settlement"
        subtitle="Initialize a move-out settlement ledger backed by LocalStorage."
      >
        <form onSubmit={handleCreateSettlement} className="space-y-4">
          {createError && (
            <p className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {createError}
            </p>
          )}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Property"
              value={propertyId}
              onChange={(e) => {
                setPropertyId(e.target.value);
                const prop = properties.find((p) => p.id === e.target.value);
                if (prop) setSecurityDeposit(String(prop.monthlyRentDefault));
              }}
              options={properties.map((p) => ({ value: p.id, label: p.name }))}
            />
            <Input
              label="Unit Number"
              value={unitNumber}
              onChange={(e) => setUnitNumber(e.target.value)}
              required
            />
          </div>

          <Select
            label="Rental Agreement (Optional)"
            value={agreementId}
            onChange={(e) => setAgreementId(e.target.value)}
            options={[
              { value: '', label: 'None' },
              ...agreements.map((a) => ({ value: a.id, label: a.title })),
            ]}
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Tenant"
              value={tenantId}
              onChange={(e) => setTenantId(e.target.value)}
              options={tenants.map((t) => ({ value: t.id, label: t.name }))}
            />
            <Select
              label="Owner"
              value={ownerId}
              onChange={(e) => setOwnerId(e.target.value)}
              options={owners.map((o) => ({ value: o.id, label: o.name }))}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Security Deposit ($)"
              type="number"
              min={1}
              value={securityDeposit}
              onChange={(e) => setSecurityDeposit(e.target.value)}
              required
            />
            <Input
              label="Move-Out Date"
              type="date"
              value={moveOutDate}
              onChange={(e) => setMoveOutDate(e.target.value)}
              required
            />
          </div>

          <Textarea
            label="Additional Notes"
            rows={2}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">Create Settlement</Button>
          </div>
        </form>
      </Modal>

      {/* Settlement Review, Deductions & Dispute Resolution Modal */}
      <Modal
        open={Boolean(active)}
        onClose={() => setActive(null)}
        title={active ? `${active.propertyName} (${active.unitNumber}) — Settlement` : 'Settlement'}
        maxWidth="2xl"
      >
        {active && (() => {
          const totals = calculateSettlementTotals(active);
          return (
            <div className="space-y-5 text-sm">
              <div className="grid grid-cols-3 gap-3 rounded-xl bg-slate-50 p-3 text-center text-xs">
                <div>
                  <span className="block text-slate-500">Security Deposit</span>
                  <span className="text-base font-bold text-slate-900">
                    {formatCurrency(totals.securityDeposit)}
                  </span>
                </div>
                <div>
                  <span className="block text-blue-700">Total Deductions</span>
                  <span className="text-base font-bold text-blue-700">
                    {formatCurrency(totals.totalDeductions)}
                  </span>
                </div>
                <div>
                  <span className="block text-emerald-700">Refundable Balance</span>
                  <span className="text-base font-bold text-emerald-700">
                    {formatCurrency(totals.refundableAmount)}
                  </span>
                </div>
              </div>

              {/* Add Deduction Form (Owner/Manager/Admin) */}
              {canManage && active.status !== 'Finalized' && (
                <form
                  onSubmit={handleAddDeduction}
                  className="space-y-3 rounded-xl border border-slate-200 bg-slate-50/70 p-4"
                >
                  <h4 className="text-xs font-bold uppercase tracking-wider text-slate-600">
                    Add Itemized Deduction
                  </h4>
                  {dedError && (
                    <p className="rounded bg-rose-50 px-2.5 py-1.5 text-xs text-rose-700">
                      {dedError}
                    </p>
                  )}
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                    <Input
                      label="Title"
                      value={dedTitle}
                      onChange={(e) => setDedTitle(e.target.value)}
                      required
                    />
                    <Select
                      label="Category"
                      value={dedCategory}
                      onChange={(e) => setDedCategory(e.target.value as DeductionCategory)}
                      options={CATEGORIES.map((c) => ({ value: c, label: c }))}
                    />
                    <Input
                      label="Amount ($)"
                      type="number"
                      min={1}
                      value={dedAmount}
                      onChange={(e) => setDedAmount(e.target.value)}
                      required
                    />
                  </div>
                  <Textarea
                    label="Description"
                    rows={2}
                    value={dedDesc}
                    onChange={(e) => setDedDesc(e.target.value)}
                    required
                  />
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <input
                      type="file"
                      accept="image/*"
                      onChange={(e) => handleImagePick(e, setDedEvidence)}
                      className="text-xs text-slate-600 file:mr-2 file:rounded file:border-0 file:bg-blue-50 file:px-2.5 file:py-1 file:text-xs file:font-semibold file:text-blue-700"
                    />
                    <Button type="submit" size="sm" icon={<Plus className="h-3.5 w-3.5" />}>
                      Add Deduction
                    </Button>
                  </div>
                </form>
              )}

              {/* Deductions List */}
              <div className="space-y-3">
                <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                  Itemized Deductions ({active.deductions.length})
                </h4>
                {active.deductions.length === 0 ? (
                  <p className="text-xs text-slate-500">No deductions added yet.</p>
                ) : (
                  active.deductions.map((d) => (
                    <div key={d.id} className="space-y-2 rounded-xl border border-slate-200 p-4">
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <Badge tone={statusTone(d.status)}>{d.status}</Badge>
                            <Badge tone="slate">{d.category}</Badge>
                          </div>
                          <p className="mt-1 font-semibold text-slate-900">{d.title}</p>
                          <p className="text-xs text-slate-600">{d.description}</p>
                        </div>
                        <div className="flex items-center gap-2">
                          <span className="text-base font-bold text-slate-900">
                            {formatCurrency(d.amount)}
                          </span>
                          {canManage && active.status !== 'Finalized' && (
                            <button
                              type="button"
                              aria-label={`Remove ${d.title}`}
                              onClick={() => setDeletingDed(d)}
                              className="rounded p-1 text-rose-600 hover:bg-rose-50 cursor-pointer"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          )}
                        </div>
                      </div>

                      {d.evidenceDataUrl && (
                        <img
                          src={d.evidenceDataUrl}
                          alt={d.title}
                          className="h-24 rounded-lg border border-slate-200 object-cover"
                        />
                      )}
                      {d.disputeReason && (
                        <p className="rounded bg-rose-50 px-2.5 py-1.5 text-xs text-rose-800">
                          <strong>Tenant Dispute:</strong> {d.disputeReason}
                        </p>
                      )}
                      {d.tenantEvidenceDataUrl && (
                        <img
                          src={d.tenantEvidenceDataUrl}
                          alt="Tenant dispute evidence"
                          className="h-20 rounded-lg border border-rose-200 object-cover"
                        />
                      )}
                      {d.ownerResponse && (
                        <p className="rounded bg-blue-50 px-2.5 py-1.5 text-xs text-blue-900">
                          <strong>Owner Response:</strong> {d.ownerResponse}
                        </p>
                      )}

                      {/* Tenant Review Controls */}
                      {user?.role === 'tenant' &&
                        active.status !== 'Finalized' &&
                        d.status !== 'Resolved' &&
                        d.status !== 'Accepted' && (
                          <div className="space-y-2 border-t border-slate-100 pt-2">
                            <input
                              type="text"
                              placeholder="Dispute reason (required if disputing)..."
                              value={noteByDed[d.id] || ''}
                              onChange={(e) =>
                                setNoteByDed((p) => ({ ...p, [d.id]: e.target.value }))
                              }
                              className="w-full rounded border border-slate-300 px-2.5 py-1.5 text-xs"
                            />
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <input
                                type="file"
                                accept="image/*"
                                onChange={(e) =>
                                  handleImagePick(e, (url) =>
                                    setDisputeEvidenceByDed((p) => ({ ...p, [d.id]: url }))
                                  )
                                }
                                className="text-[11px] text-slate-500"
                              />
                              <div className="flex gap-2">
                                <Button
                                  size="sm"
                                  variant="outline"
                                  className="border-rose-200 text-rose-700 hover:bg-rose-50"
                                  icon={<XCircle className="h-3.5 w-3.5" />}
                                  onClick={() => {
                                    const res = settlementService.tenantRespondDeduction(
                                      active.id,
                                      d.id,
                                      'Disputed',
                                      noteByDed[d.id] || '',
                                      disputeEvidenceByDed[d.id],
                                      user
                                    );
                                    if (!res.success) notify('error', res.message || '');
                                    else {
                                      notify('success', 'Dispute submitted.');
                                      refresh(active.id);
                                    }
                                  }}
                                >
                                  Dispute
                                </Button>
                                <Button
                                  size="sm"
                                  icon={<CheckCircle2 className="h-3.5 w-3.5" />}
                                  onClick={() => {
                                    const res = settlementService.tenantRespondDeduction(
                                      active.id,
                                      d.id,
                                      'Accepted',
                                      noteByDed[d.id] || '',
                                      undefined,
                                      user
                                    );
                                    if (res.success) {
                                      notify('success', 'Deduction accepted.');
                                      refresh(active.id);
                                    }
                                  }}
                                >
                                  Accept
                                </Button>
                              </div>
                            </div>
                          </div>
                        )}

                      {/* Owner Dispute Response Controls */}
                      {canManage &&
                        active.status !== 'Finalized' &&
                        (d.status === 'Disputed' || d.status === 'Owner Responded') && (
                          <div className="space-y-2 border-t border-slate-100 pt-2">
                            <input
                              type="text"
                              placeholder="Owner response / explanation..."
                              value={noteByDed[d.id] || ''}
                              onChange={(e) =>
                                setNoteByDed((p) => ({ ...p, [d.id]: e.target.value }))
                              }
                              className="w-full rounded border border-slate-300 px-2.5 py-1.5 text-xs"
                            />
                            <div className="flex flex-wrap justify-end gap-2">
                              <Button
                                size="sm"
                                variant="outline"
                                onClick={() => {
                                  const res = settlementService.ownerRespondDispute(
                                    active.id,
                                    d.id,
                                    'rejected_dispute',
                                    noteByDed[d.id] || '',
                                    user!
                                  );
                                  if (!res.success) notify('error', res.message || '');
                                  else {
                                    notify('success', 'Response saved.');
                                    refresh(active.id);
                                  }
                                }}
                              >
                                Reject Dispute
                              </Button>
                              <Button
                                size="sm"
                                variant="secondary"
                                onClick={() => {
                                  const res = settlementService.ownerRespondDispute(
                                    active.id,
                                    d.id,
                                    'accepted_dispute',
                                    noteByDed[d.id] || '',
                                    user!
                                  );
                                  if (res.success) {
                                    notify('success', 'Dispute accepted; deduction waived.');
                                    refresh(active.id);
                                  }
                                }}
                              >
                                Accept Dispute (Waive)
                              </Button>
                              <Button
                                size="sm"
                                onClick={() => {
                                  const res = settlementService.resolveDeduction(
                                    active.id,
                                    d.id,
                                    noteByDed[d.id] || '',
                                    user!
                                  );
                                  if (res.success) {
                                    notify('success', 'Dispute resolved.');
                                    refresh(active.id);
                                  }
                                }}
                              >
                                Mark Resolved
                              </Button>
                            </div>
                          </div>
                        )}
                    </div>
                  ))
                )}
              </div>

              {/* History */}
              <div className="border-t border-slate-200 pt-3">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                  Settlement History ({active.history.length})
                </h4>
                <ul className="space-y-1.5 text-xs">
                  {active.history.map((h) => (
                    <li key={h.id} className="text-slate-600">
                      <strong>{h.action}</strong> — {h.actorName} ({h.actorRole}) •{' '}
                      {formatDateTime(h.timestamp)}
                    </li>
                  ))}
                </ul>
              </div>

              <div className="no-print flex flex-wrap justify-between gap-2 border-t border-slate-200 pt-3">
                <div className="flex gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    icon={<Printer className="h-4 w-4" />}
                    onClick={() => window.print()}
                  >
                    Print
                  </Button>
                  <Button
                    size="sm"
                    variant="secondary"
                    icon={<Download className="h-4 w-4" />}
                    onClick={() => handleDownloadPDF(active)}
                  >
                    Download PDF
                  </Button>
                </div>
                {canManage && active.status !== 'Finalized' && (
                  <Button size="sm" onClick={() => setConfirmFinalize(active)}>
                    Finalize Settlement
                  </Button>
                )}
              </div>
            </div>
          );
        })()}
      </Modal>

      <ConfirmDialog
        open={Boolean(deletingDed)}
        onClose={() => setDeletingDed(null)}
        onConfirm={handleRemoveDeduction}
        title="Remove Deduction"
        message={`Remove "${deletingDed?.title}" (${deletingDed ? formatCurrency(deletingDed.amount) : ''}) from this settlement?`}
        confirmLabel="Remove"
      />

      <ConfirmDialog
        open={Boolean(confirmFinalize)}
        onClose={() => setConfirmFinalize(null)}
        onConfirm={handleFinalize}
        title="Finalize Settlement"
        message="Finalize this settlement? Finalized settlements are locked from further deductions or dispute edits."
        confirmLabel="Finalize Settlement"
        danger={false}
      />
    </div>
  );
}
