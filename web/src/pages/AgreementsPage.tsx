import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  Download,
  Edit2,
  Eye,
  FileSignature,
  Plus,
  Printer,
  Search,
  Send,
  Trash2,
} from 'lucide-react';
import { SignaturePad } from '../components/SignaturePad';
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
import { AGREEMENT_TEMPLATES } from '../data/mockAgreements';
import { agreementService, exportAgreementPDF } from '../services/agreementService';
import { authService } from '../services/authService';
import { propertyService } from '../services/propertyService';
import type { AgreementClause, RentalAgreement } from '../types';
import { formatCurrency, formatDate, formatDateTime } from '../utils/formatters';
import { generateId } from '../utils/storage';

export function AgreementsPage() {
  const { user, notify } = useAuth();
  const [agreements, setAgreements] = useState<RentalAgreement[]>(() =>
    user ? agreementService.listForUser(user).data : []
  );
  const properties = useMemo(() => propertyService.list().data, []);
  const tenants = useMemo(() => authService.getUsersByRole('tenant'), []);
  const owners = useMemo(() => authService.getUsersByRole('owner'), []);

  // Filters
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [fromDate, setFromDate] = useState('');

  // Create / Edit Draft modal
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [templateId, setTemplateId] = useState(AGREEMENT_TEMPLATES[0].id);
  const [title, setTitle] = useState('');
  const [propertyId, setPropertyId] = useState(properties[0]?.id || '');
  const [unitNumber, setUnitNumber] = useState('Unit 1A');
  const [propertyAddress, setPropertyAddress] = useState('');
  const [tenantId, setTenantId] = useState(tenants[0]?.id || '');
  const [ownerId, setOwnerId] = useState(owners[0]?.id || '');
  const [monthlyRent, setMonthlyRent] = useState('2200');
  const [securityDeposit, setSecurityDeposit] = useState('2200');
  const [startDate, setStartDate] = useState('2027-01-01');
  const [endDate, setEndDate] = useState('2027-12-31');
  const [paymentDueDay, setPaymentDueDay] = useState('1');
  const [additionalTerms, setAdditionalTerms] = useState('');
  const [clauses, setClauses] = useState<AgreementClause[]>([]);
  const [formError, setFormError] = useState('');

  // Preview, Sign, Delete modals
  const [previewing, setPreviewing] = useState<RentalAgreement | null>(null);
  const [signingTarget, setSigningTarget] = useState<RentalAgreement | null>(null);
  const [sigDataUrl, setSigDataUrl] = useState('');
  const [deleting, setDeleting] = useState<RentalAgreement | null>(null);

  const canManage = user?.role === 'owner' || user?.role === 'manager' || user?.role === 'admin';

  const refresh = () => {
    if (user) setAgreements(agreementService.listForUser(user).data);
  };

  const applyTemplate = (tplId: string) => {
    const tpl = AGREEMENT_TEMPLATES.find((t) => t.id === tplId) || AGREEMENT_TEMPLATES[0];
    setTemplateId(tpl.id);
    setPaymentDueDay(String(tpl.defaultPaymentDueDay));
    setClauses(tpl.clauses.map((c) => ({ id: generateId('cl'), ...c })));
  };

  const openCreate = () => {
    const defaultProp = properties[0];
    const tpl = AGREEMENT_TEMPLATES[0];
    setEditingId(null);
    setTemplateId(tpl.id);
    setTitle(defaultProp ? `${defaultProp.name} — Residential Lease Agreement` : 'New Agreement');
    setPropertyId(defaultProp?.id || '');
    setPropertyAddress(
      defaultProp ? `${defaultProp.address}, ${defaultProp.city}, ${defaultProp.state}` : ''
    );
    setUnitNumber('Unit 1A');
    setTenantId(tenants[0]?.id || '');
    setOwnerId(owners[0]?.id || '');
    setMonthlyRent(String(defaultProp?.monthlyRentDefault || 2200));
    setSecurityDeposit(String(defaultProp?.monthlyRentDefault || 2200));
    setStartDate('2027-01-01');
    setEndDate('2027-12-31');
    setPaymentDueDay(String(tpl.defaultPaymentDueDay));
    setAdditionalTerms('');
    setClauses(tpl.clauses.map((c) => ({ id: generateId('cl'), ...c })));
    setFormError('');
    setFormOpen(true);
  };

  const openEdit = (agr: RentalAgreement) => {
    setEditingId(agr.id);
    setTitle(agr.title);
    setPropertyId(agr.propertyId);
    setPropertyAddress(agr.propertyAddress);
    setUnitNumber(agr.unitNumber);
    setTenantId(agr.tenantId);
    setOwnerId(agr.ownerId);
    setMonthlyRent(String(agr.monthlyRent));
    setSecurityDeposit(String(agr.securityDeposit));
    setStartDate(agr.startDate);
    setEndDate(agr.endDate);
    setPaymentDueDay(String(agr.paymentDueDay));
    setAdditionalTerms(agr.additionalTerms);
    setClauses(agr.clauses.map((c) => ({ ...c })));
    setFormError('');
    setFormOpen(true);
  };

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return agreements.filter((a) => {
      const matchStatus = statusFilter === 'ALL' || a.status === statusFilter;
      const matchDate = !fromDate || a.startDate >= fromDate;
      const matchQ =
        !q ||
        a.title.toLowerCase().includes(q) ||
        a.propertyName.toLowerCase().includes(q) ||
        a.tenantName.toLowerCase().includes(q) ||
        a.ownerName.toLowerCase().includes(q);
      return matchStatus && matchDate && matchQ;
    });
  }, [agreements, search, statusFilter, fromDate]);

  const handleSaveDraft = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    const prop = properties.find((p) => p.id === propertyId);
    const tenant = tenants.find((t) => t.id === tenantId);
    const owner = owners.find((o) => o.id === ownerId);
    const tpl = AGREEMENT_TEMPLATES.find((t) => t.id === templateId);

    const payload = {
      title,
      templateName: tpl?.name || 'Custom Agreement',
      propertyId,
      propertyName: prop?.name || 'Property',
      propertyAddress,
      unitNumber,
      tenantId,
      tenantName: tenant?.name || 'Tenant',
      ownerId,
      ownerName: owner?.name || 'Owner',
      monthlyRent: Number(monthlyRent),
      securityDeposit: Number(securityDeposit),
      startDate,
      endDate,
      paymentDueDay: Number(paymentDueDay),
      additionalTerms,
      clauses,
    };

    const res = editingId
      ? agreementService.updateDraft(editingId, payload, user)
      : agreementService.createDraft(payload, user);

    if (!res.success) {
      setFormError(res.message || 'Unable to save agreement.');
      return;
    }
    notify('success', res.message || 'Agreement saved.');
    refresh();
    setFormOpen(false);
  };

  const handleSubmitForSignature = (agr: RentalAgreement) => {
    if (!user) return;
    const res = agreementService.submitForSignature(agr.id, user);
    if (res.success) {
      notify('success', res.message || 'Submitted for signature.');
      refresh();
    } else {
      notify('error', res.message || 'Unable to submit.');
    }
  };

  const canUserSign = (agr: RentalAgreement) => {
    if (!user || agr.status !== 'Pending Signature') return false;
    if (user.role === 'tenant' && agr.tenantId === user.id && !agr.tenantSignature) return true;
    if (user.role === 'owner' && agr.ownerId === user.id && !agr.ownerSignature) return true;
    return false;
  };

  const handleConfirmSign = () => {
    if (!user || !signingTarget) return;
    const res = agreementService.sign(signingTarget.id, user, sigDataUrl);
    if (!res.success) {
      notify('error', res.message || 'Unable to record signature.');
      return;
    }
    notify('success', res.message || 'Signature recorded.');
    setSigningTarget(null);
    setSigDataUrl('');
    refresh();
  };

  const handleDownloadPDF = async (agr: RentalAgreement) => {
    try {
      await exportAgreementPDF(agr);
      notify('success', 'Agreement PDF downloaded.');
    } catch {
      notify('error', 'Failed to generate agreement PDF.');
    }
  };

  const confirmDelete = () => {
    if (!user || !deleting) return;
    const res = agreementService.deleteDraft(deleting.id, user);
    if (res.success) {
      notify('info', 'Draft agreement deleted.');
      refresh();
    } else {
      notify('error', res.message || 'Unable to delete.');
    }
    setDeleting(null);
  };

  const addClause = () =>
    setClauses((prev) => [...prev, { id: generateId('cl'), title: 'New Clause', content: '' }]);

  const updateClause = (id: string, patch: Partial<AgreementClause>) =>
    setClauses((prev) => prev.map((c) => (c.id === id ? { ...c, ...patch } : c)));

  const removeClause = (id: string) =>
    setClauses((prev) => (prev.length > 1 ? prev.filter((c) => c.id !== id) : prev));

  return (
    <div className="space-y-6">
      <div className="no-print flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Rental Agreements &amp; E-Sign
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Generate agreements from templates, preview documents, capture demo signatures, and
            export PDFs.
          </p>
        </div>
        {canManage && (
          <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
            New Agreement
          </Button>
        )}
      </div>

      {/* Demo Signature Disclaimer */}
      <div className="no-print flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-900">
        <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-blue-700" />
        <p className="text-xs leading-relaxed text-blue-800">
          <strong>Demo E-Signature Notice:</strong> Agreements and signatures are stored locally in
          LocalStorage. This is a <strong>demo electronic-signature workflow</strong>, not a legally
          certified e-signature service.
        </p>
      </div>

      {/* Filters */}
      <Card padding="sm" className="no-print">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search by title, property, tenant, or owner..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          </div>
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Statuses' },
              { value: 'Draft', label: 'Draft' },
              { value: 'Pending Signature', label: 'Pending Signature' },
              { value: 'Signed', label: 'Signed' },
              { value: 'Expired', label: 'Expired' },
            ]}
          />
          <input
            type="date"
            aria-label="Filter start date from"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
          />
        </div>
      </Card>

      {/* Agreements List */}
      {filtered.length === 0 ? (
        <EmptyState
          icon={<FileSignature className="h-6 w-6" />}
          title="No rental agreements found"
          description="Create a new agreement from a template or adjust your filters."
          action={
            canManage ? (
              <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
                New Agreement
              </Button>
            ) : undefined
          }
        />
      ) : (
        <div className="space-y-4">
          {filtered.map((agr) => (
            <Card key={agr.id} className="rs-card-lift">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={statusTone(agr.status)}>{agr.status}</Badge>
                    <Badge tone="slate">{agr.templateName}</Badge>
                  </div>
                  <h3 className="text-base font-semibold text-slate-900">{agr.title}</h3>
                  <p className="text-xs text-slate-500">
                    {agr.propertyName} ({agr.unitNumber}) • Tenant: {agr.tenantName} • Owner:{' '}
                    {agr.ownerName}
                  </p>
                  <p className="text-xs text-slate-600">
                    {formatDate(agr.startDate)} → {formatDate(agr.endDate)} • Rent:{' '}
                    <strong>{formatCurrency(agr.monthlyRent)}/mo</strong> (Due day{' '}
                    {agr.paymentDueDay}) • Deposit:{' '}
                    <strong>{formatCurrency(agr.securityDeposit)}</strong>
                  </p>
                  <div className="flex flex-wrap gap-3 pt-1 text-[11px] text-slate-500">
                    <span>
                      Tenant Sig:{' '}
                      {agr.tenantSignature
                        ? `Signed ${formatDateTime(agr.tenantSignature.signedAt)}`
                        : 'Pending'}
                    </span>
                    <span>
                      Owner Sig:{' '}
                      {agr.ownerSignature
                        ? `Signed ${formatDateTime(agr.ownerSignature.signedAt)}`
                        : 'Pending'}
                    </span>
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-1.5">
                  <Button
                    size="sm"
                    variant="outline"
                    icon={<Eye className="h-3.5 w-3.5" />}
                    onClick={() => setPreviewing(agr)}
                  >
                    Preview
                  </Button>
                  <Button
                    size="sm"
                    variant="secondary"
                    icon={<Download className="h-3.5 w-3.5" />}
                    onClick={() => handleDownloadPDF(agr)}
                  >
                    PDF
                  </Button>
                  {canUserSign(agr) && (
                    <Button
                      size="sm"
                      icon={<FileSignature className="h-3.5 w-3.5" />}
                      onClick={() => {
                        setSigningTarget(agr);
                        setSigDataUrl('');
                      }}
                    >
                      Sign
                    </Button>
                  )}
                  {canManage && agr.status === 'Draft' && (
                    <>
                      <Button
                        size="sm"
                        variant="ghost"
                        icon={<Edit2 className="h-3.5 w-3.5" />}
                        onClick={() => openEdit(agr)}
                      >
                        Edit
                      </Button>
                      <Button
                        size="sm"
                        icon={<Send className="h-3.5 w-3.5" />}
                        onClick={() => handleSubmitForSignature(agr)}
                      >
                        Submit
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        className="text-rose-600 hover:bg-rose-50"
                        icon={<Trash2 className="h-3.5 w-3.5" />}
                        onClick={() => setDeleting(agr)}
                      >
                        Delete
                      </Button>
                    </>
                  )}
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Create / Edit Draft Modal */}
      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editingId ? 'Edit Draft Agreement' : 'Generate Rental Agreement'}
        subtitle="Customize template clauses and terms before submitting for signatures."
        maxWidth="2xl"
      >
        <form onSubmit={handleSaveDraft} className="space-y-4">
          {formError && (
            <p className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {formError}
            </p>
          )}

          {!editingId && (
            <Select
              label="Agreement Template"
              value={templateId}
              onChange={(e) => applyTemplate(e.target.value)}
              options={AGREEMENT_TEMPLATES.map((t) => ({ value: t.id, label: t.name }))}
            />
          )}

          <Input
            label="Agreement Title"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Property"
              value={propertyId}
              onChange={(e) => {
                const prop = properties.find((p) => p.id === e.target.value);
                setPropertyId(e.target.value);
                if (prop) {
                  setPropertyAddress(`${prop.address}, ${prop.city}, ${prop.state}`);
                  setMonthlyRent(String(prop.monthlyRentDefault));
                  setSecurityDeposit(String(prop.monthlyRentDefault));
                }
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

          <Input
            label="Property Address"
            value={propertyAddress}
            onChange={(e) => setPropertyAddress(e.target.value)}
            required
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Tenant"
              value={tenantId}
              onChange={(e) => setTenantId(e.target.value)}
              options={tenants.map((t) => ({ value: t.id, label: t.name }))}
            />
            <Select
              label="Property Owner"
              value={ownerId}
              onChange={(e) => setOwnerId(e.target.value)}
              options={owners.map((o) => ({ value: o.id, label: o.name }))}
            />
          </div>

          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <Input
              label="Monthly Rent ($)"
              type="number"
              min={1}
              value={monthlyRent}
              onChange={(e) => setMonthlyRent(e.target.value)}
              required
            />
            <Input
              label="Deposit ($)"
              type="number"
              min={0}
              value={securityDeposit}
              onChange={(e) => setSecurityDeposit(e.target.value)}
              required
            />
            <Input
              label="Due Day (1-28)"
              type="number"
              min={1}
              max={28}
              value={paymentDueDay}
              onChange={(e) => setPaymentDueDay(e.target.value)}
              required
            />
            <div />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Start Date"
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              required
            />
            <Input
              label="End Date"
              type="date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              required
            />
          </div>

          <div className="space-y-2 border-t border-slate-200 pt-3">
            <div className="flex items-center justify-between">
              <span className="text-sm font-semibold text-slate-800">
                Editable Clauses ({clauses.length})
              </span>
              <Button type="button" size="sm" variant="outline" onClick={addClause}>
                + Add Clause
              </Button>
            </div>
            {clauses.map((cl) => (
              <div key={cl.id} className="space-y-2 rounded-lg border border-slate-200 bg-slate-50 p-3">
                <div className="flex items-center gap-2">
                  <input
                    type="text"
                    value={cl.title}
                    onChange={(e) => updateClause(cl.id, { title: e.target.value })}
                    className="flex-1 rounded border border-slate-300 bg-white px-2.5 py-1 text-xs font-semibold"
                  />
                  {clauses.length > 1 && (
                    <button
                      type="button"
                      onClick={() => removeClause(cl.id)}
                      className="text-xs text-rose-600 hover:underline cursor-pointer"
                    >
                      Remove
                    </button>
                  )}
                </div>
                <textarea
                  rows={2}
                  value={cl.content}
                  onChange={(e) => updateClause(cl.id, { content: e.target.value })}
                  className="w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                />
              </div>
            ))}
          </div>

          <Textarea
            label="Additional Terms (Optional)"
            rows={2}
            value={additionalTerms}
            onChange={(e) => setAdditionalTerms(e.target.value)}
          />

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">{editingId ? 'Save Draft' : 'Create Draft'}</Button>
          </div>
        </form>
      </Modal>

      {/* Document Preview Modal */}
      <Modal
        open={Boolean(previewing)}
        onClose={() => setPreviewing(null)}
        title="Agreement Document Preview"
        maxWidth="xl"
      >
        {previewing && (
          <div className="space-y-5 text-sm">
            <div className="rounded-xl border border-slate-200 bg-slate-50 p-5 space-y-4">
              <div className="flex flex-wrap items-start justify-between gap-2 border-b border-slate-200 pb-3">
                <div>
                  <p className="text-[11px] font-bold uppercase tracking-wider text-blue-700">
                    RENTSAFE Residential Lease (Demo Document)
                  </p>
                  <h3 className="mt-1 text-lg font-bold text-slate-900">{previewing.title}</h3>
                  <p className="text-xs text-slate-500">{previewing.templateName}</p>
                </div>
                <Badge tone={statusTone(previewing.status)}>{previewing.status}</Badge>
              </div>

              <div className="grid grid-cols-1 gap-3 text-xs sm:grid-cols-2">
                <p><strong>Property:</strong> {previewing.propertyName} ({previewing.unitNumber})</p>
                <p><strong>Address:</strong> {previewing.propertyAddress}</p>
                <p><strong>Owner:</strong> {previewing.ownerName}</p>
                <p><strong>Tenant:</strong> {previewing.tenantName}</p>
                <p><strong>Monthly Rent:</strong> {formatCurrency(previewing.monthlyRent)} (Due day {previewing.paymentDueDay})</p>
                <p><strong>Security Deposit:</strong> {formatCurrency(previewing.securityDeposit)}</p>
                <p><strong>Start Date:</strong> {formatDate(previewing.startDate)}</p>
                <p><strong>End Date:</strong> {formatDate(previewing.endDate)}</p>
              </div>

              <div className="space-y-2 border-t border-slate-200 pt-3">
                <h4 className="text-xs font-bold uppercase tracking-wider text-slate-600">
                  Agreement Clauses
                </h4>
                {previewing.clauses.map((cl, i) => (
                  <div key={cl.id} className="text-xs">
                    <p className="font-semibold text-slate-900">{i + 1}. {cl.title}</p>
                    <p className="mt-0.5 text-slate-600">{cl.content}</p>
                  </div>
                ))}
              </div>

              {previewing.additionalTerms && (
                <div className="border-t border-slate-200 pt-3 text-xs">
                  <p className="font-semibold text-slate-900">Additional Terms</p>
                  <p className="mt-0.5 text-slate-600">{previewing.additionalTerms}</p>
                </div>
              )}

              <div className="grid grid-cols-1 gap-3 border-t border-slate-200 pt-4 sm:grid-cols-2">
                <div className="rounded-lg border border-slate-200 bg-white p-3 text-xs">
                  <p className="font-semibold text-slate-700">Tenant Signature (Demo)</p>
                  {previewing.tenantSignature ? (
                    <>
                      <img
                        src={previewing.tenantSignature.signatureDataUrl}
                        alt="Tenant signature"
                        className="my-2 h-14 object-contain"
                      />
                      <p className="text-slate-500">
                        {previewing.tenantSignature.signedByName} •{' '}
                        {formatDateTime(previewing.tenantSignature.signedAt)}
                      </p>
                    </>
                  ) : (
                    <p className="mt-3 italic text-slate-400">Pending signature</p>
                  )}
                </div>

                <div className="rounded-lg border border-slate-200 bg-white p-3 text-xs">
                  <p className="font-semibold text-slate-700">Owner Signature (Demo)</p>
                  {previewing.ownerSignature ? (
                    <>
                      <img
                        src={previewing.ownerSignature.signatureDataUrl}
                        alt="Owner signature"
                        className="my-2 h-14 object-contain"
                      />
                      <p className="text-slate-500">
                        {previewing.ownerSignature.signedByName} •{' '}
                        {formatDateTime(previewing.ownerSignature.signedAt)}
                      </p>
                    </>
                  ) : (
                    <p className="mt-3 italic text-slate-400">Pending signature</p>
                  )}
                </div>
              </div>
            </div>

            <div className="no-print flex flex-wrap justify-end gap-2">
              <Button variant="outline" icon={<Printer className="h-4 w-4" />} onClick={() => window.print()}>
                Print
              </Button>
              <Button icon={<Download className="h-4 w-4" />} onClick={() => handleDownloadPDF(previewing)}>
                Download PDF
              </Button>
            </div>
          </div>
        )}
      </Modal>

      {/* Sign Modal */}
      <Modal
        open={Boolean(signingTarget)}
        onClose={() => setSigningTarget(null)}
        title={`Sign Agreement as ${user?.role === 'owner' ? 'Owner' : 'Tenant'}`}
        subtitle="Demo electronic signature stored locally in LocalStorage (not legally certified)."
      >
        <div className="space-y-4">
          <p className="text-xs text-slate-600">
            Signing: <strong>{signingTarget?.title}</strong>
          </p>
          <SignaturePad onChange={setSigDataUrl} />
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => setSigningTarget(null)}>
              Cancel
            </Button>
            <Button icon={<FileSignature className="h-4 w-4" />} onClick={handleConfirmSign}>
              Confirm Demo Signature
            </Button>
          </div>
        </div>
      </Modal>

      <ConfirmDialog
        open={Boolean(deleting)}
        onClose={() => setDeleting(null)}
        onConfirm={confirmDelete}
        title="Delete Draft Agreement"
        message={`Delete draft "${deleting?.title}"? This cannot be undone.`}
        confirmLabel="Delete Draft"
      />
    </div>
  );
}
