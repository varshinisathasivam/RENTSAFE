import React, { useMemo, useState } from 'react';
import { Calendar, Edit2, Eye, FileText, Plus, Search } from 'lucide-react';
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
import { authService } from '../services/authService';
import { propertyService } from '../services/propertyService';
import { rentalService } from '../services/rentalService';
import type { Rental, RentalStatus } from '../types';
import { formatCurrency, formatDate } from '../utils/formatters';

interface RentalFormState {
  propertyId: string;
  unitNumber: string;
  tenantId: string;
  startDate: string;
  endDate: string;
  monthlyRent: string;
  securityDeposit: string;
  status: RentalStatus;
  notes: string;
}

export function RentalsPage() {
  const { user, notify } = useAuth();
  const [rentals, setRentals] = useState<Rental[]>(() =>
    user ? rentalService.listForUser(user).data : []
  );
  const properties = useMemo(() => propertyService.list().data, []);
  const tenants = useMemo(() => authService.getUsersByRole('tenant'), []);

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [tab, setTab] = useState<'all' | 'history'>('all');

  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [viewingRental, setViewingRental] = useState<Rental | null>(null);
  const [endingRental, setEndingRental] = useState<Rental | null>(null);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const [form, setForm] = useState<RentalFormState>({
    propertyId: properties[0]?.id || '',
    unitNumber: 'Unit 1A',
    tenantId: tenants[0]?.id || '',
    startDate: '2026-04-01',
    endDate: '2027-03-31',
    monthlyRent: String(properties[0]?.monthlyRentDefault || 2000),
    securityDeposit: String(properties[0]?.monthlyRentDefault || 2000),
    status: 'Active',
    notes: '',
  });

  const canManage = user?.role === 'owner' || user?.role === 'manager' || user?.role === 'admin';

  const refresh = () => {
    if (user) setRentals(rentalService.listForUser(user).data);
  };

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return rentals.filter((r) => {
      if (tab === 'history' && r.status !== 'Ended') return false;
      const matchesQ =
        !q ||
        r.propertyName.toLowerCase().includes(q) ||
        r.tenantName.toLowerCase().includes(q) ||
        r.unitNumber.toLowerCase().includes(q);
      const matchesStatus = statusFilter === 'ALL' || r.status === statusFilter;
      return matchesQ && matchesStatus;
    });
  }, [rentals, search, statusFilter, tab]);

  const openCreate = () => {
    const defaultProp = properties[0];
    setEditingId(null);
    setForm({
      propertyId: defaultProp?.id || '',
      unitNumber: '',
      tenantId: tenants[0]?.id || '',
      startDate: '2026-05-01',
      endDate: '2027-04-30',
      monthlyRent: String(defaultProp?.monthlyRentDefault || 2000),
      securityDeposit: String(defaultProp?.monthlyRentDefault || 2000),
      status: 'Active',
      notes: '',
    });
    setErrors({});
    setModalOpen(true);
  };

  const openEdit = (r: Rental) => {
    setEditingId(r.id);
    setForm({
      propertyId: r.propertyId,
      unitNumber: r.unitNumber,
      tenantId: r.tenantId,
      startDate: r.startDate,
      endDate: r.endDate,
      monthlyRent: String(r.monthlyRent),
      securityDeposit: String(r.securityDeposit),
      status: r.status,
      notes: r.notes || '',
    });
    setErrors({});
    setModalOpen(true);
  };

  const validate = () => {
    const next: Record<string, string> = {};
    if (!form.propertyId) next.propertyId = 'Select a property.';
    if (!form.unitNumber.trim()) next.unitNumber = 'Unit number is required.';
    if (!form.tenantId) next.tenantId = 'Select a tenant.';
    if (!form.startDate) next.startDate = 'Start date is required.';
    if (!form.endDate) next.endDate = 'End date is required.';
    if (form.startDate && form.endDate && new Date(form.endDate) <= new Date(form.startDate)) {
      next.endDate = 'End date must be after start date.';
    }
    if (Number(form.monthlyRent) <= 0) next.monthlyRent = 'Monthly rent must be greater than 0.';
    if (Number(form.securityDeposit) < 0) next.securityDeposit = 'Deposit cannot be negative.';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !validate()) return;

    const prop = properties.find((p) => p.id === form.propertyId);
    const tenant = tenants.find((t) => t.id === form.tenantId);

    const payload = {
      propertyId: form.propertyId,
      propertyName: prop?.name || 'Property',
      unitNumber: form.unitNumber.trim(),
      tenantId: form.tenantId,
      tenantName: tenant?.name || 'Tenant',
      ownerId: prop?.ownerId || 'usr-owner-1',
      managerId: prop?.managerId || 'usr-manager-1',
      startDate: form.startDate,
      endDate: form.endDate,
      monthlyRent: Number(form.monthlyRent),
      securityDeposit: Number(form.securityDeposit),
      status: form.status,
      notes: form.notes.trim(),
    };

    if (editingId) {
      const res = rentalService.update(editingId, payload, user);
      if (res.success) {
        notify('success', 'Rental updated.');
        refresh();
        setModalOpen(false);
      }
    } else {
      const res = rentalService.create(payload, user);
      if (res.success) {
        notify('success', 'Rental created and notification sent.');
        refresh();
        setModalOpen(false);
      }
    }
  };

  const confirmEndRental = () => {
    if (!user || !endingRental) return;
    const res = rentalService.endRental(endingRental.id, user);
    if (res.success) {
      notify('info', 'Rental marked as Ended.');
      refresh();
    }
    setEndingRental(null);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Rental Management</h1>
          <p className="mt-1 text-sm text-slate-500">
            Track active leases, security deposits, tenant assignments, and rental history.
          </p>
        </div>
        {canManage && (
          <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
            Create Rental
          </Button>
        )}
      </div>

      {/* Tabs & Filters */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1">
          <button
            type="button"
            onClick={() => setTab('all')}
            className={`rounded-md px-3 py-1.5 text-xs font-medium cursor-pointer ${
              tab === 'all' ? 'bg-blue-700 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            All Rentals ({rentals.length})
          </button>
          <button
            type="button"
            onClick={() => setTab('history')}
            className={`rounded-md px-3 py-1.5 text-xs font-medium cursor-pointer ${
              tab === 'history' ? 'bg-blue-700 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Rental History ({rentals.filter((r) => r.status === 'Ended').length})
          </button>
        </div>
      </div>

      <Card padding="sm">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search by property, unit, or tenant..."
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
              { value: 'Active', label: 'Active' },
              { value: 'Pending', label: 'Pending' },
              { value: 'Ending Soon', label: 'Ending Soon' },
              { value: 'Ended', label: 'Ended' },
            ]}
          />
        </div>
      </Card>

      {filtered.length === 0 ? (
        <EmptyState
          icon={<FileText className="h-6 w-6" />}
          title="No rentals found"
          description="No rentals match your current filter criteria."
        />
      ) : (
        <Card padding="none" className="overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3.5">Property &amp; Unit</th>
                  <th className="px-5 py-3.5">Tenant</th>
                  <th className="px-5 py-3.5">Term</th>
                  <th className="px-5 py-3.5">Monthly Rent</th>
                  <th className="px-5 py-3.5">Security Deposit</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {filtered.map((r) => (
                  <tr key={r.id} className="hover:bg-slate-50/70">
                    <td className="px-5 py-3.5">
                      <p className="font-semibold text-slate-900">{r.propertyName}</p>
                      <p className="text-xs text-slate-500">{r.unitNumber}</p>
                    </td>
                    <td className="px-5 py-3.5 text-slate-700">{r.tenantName}</td>
                    <td className="px-5 py-3.5 text-xs text-slate-600">
                      <span className="flex items-center gap-1">
                        <Calendar className="h-3.5 w-3.5 text-slate-400" />
                        {formatDate(r.startDate)} → {formatDate(r.endDate)}
                      </span>
                    </td>
                    <td className="px-5 py-3.5 font-medium text-slate-900">
                      {formatCurrency(r.monthlyRent)}
                    </td>
                    <td className="px-5 py-3.5 font-medium text-blue-700">
                      {formatCurrency(r.securityDeposit)}
                    </td>
                    <td className="px-5 py-3.5">
                      <Badge tone={statusTone(r.status)}>{r.status}</Badge>
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      <div className="inline-flex items-center gap-1">
                        <Button
                          size="sm"
                          variant="ghost"
                          icon={<Eye className="h-3.5 w-3.5" />}
                          onClick={() => setViewingRental(r)}
                        >
                          View
                        </Button>
                        {canManage && r.status !== 'Ended' && (
                          <>
                            <Button
                              size="sm"
                              variant="outline"
                              icon={<Edit2 className="h-3.5 w-3.5" />}
                              onClick={() => openEdit(r)}
                            >
                              Edit
                            </Button>
                            <Button
                              size="sm"
                              variant="ghost"
                              className="text-rose-600 hover:bg-rose-50"
                              onClick={() => setEndingRental(r)}
                            >
                              End
                            </Button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {/* Create / Edit Modal */}
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editingId ? 'Edit Rental Agreement' : 'Create Rental Agreement'}
      >
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Property"
              value={form.propertyId}
              onChange={(e) => {
                const prop = properties.find((p) => p.id === e.target.value);
                setForm({
                  ...form,
                  propertyId: e.target.value,
                  monthlyRent: prop ? String(prop.monthlyRentDefault) : form.monthlyRent,
                });
              }}
              error={errors.propertyId}
              options={properties.map((p) => ({ value: p.id, label: p.name }))}
            />
            <Input
              label="Unit Number"
              placeholder="Unit 4B"
              value={form.unitNumber}
              onChange={(e) => setForm({ ...form, unitNumber: e.target.value })}
              error={errors.unitNumber}
              required
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Assign Tenant"
              value={form.tenantId}
              onChange={(e) => setForm({ ...form, tenantId: e.target.value })}
              error={errors.tenantId}
              options={tenants.map((t) => ({ value: t.id, label: `${t.name} (${t.email})` }))}
            />
            <Select
              label="Rental Status"
              value={form.status}
              onChange={(e) => setForm({ ...form, status: e.target.value as RentalStatus })}
              options={[
                { value: 'Active', label: 'Active' },
                { value: 'Pending', label: 'Pending' },
                { value: 'Ending Soon', label: 'Ending Soon' },
                { value: 'Ended', label: 'Ended' },
              ]}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Start Date"
              type="date"
              value={form.startDate}
              onChange={(e) => setForm({ ...form, startDate: e.target.value })}
              error={errors.startDate}
              required
            />
            <Input
              label="End Date"
              type="date"
              value={form.endDate}
              onChange={(e) => setForm({ ...form, endDate: e.target.value })}
              error={errors.endDate}
              required
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Monthly Rent ($)"
              type="number"
              min={1}
              value={form.monthlyRent}
              onChange={(e) => setForm({ ...form, monthlyRent: e.target.value })}
              error={errors.monthlyRent}
              required
            />
            <Input
              label="Security Deposit ($)"
              type="number"
              min={0}
              value={form.securityDeposit}
              onChange={(e) => setForm({ ...form, securityDeposit: e.target.value })}
              error={errors.securityDeposit}
              required
            />
          </div>

          <Textarea
            label="Lease Notes"
            rows={3}
            value={form.notes}
            onChange={(e) => setForm({ ...form, notes: e.target.value })}
          />

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">{editingId ? 'Save Changes' : 'Create Rental'}</Button>
          </div>
        </form>
      </Modal>

      {/* View Modal */}
      <Modal
        open={Boolean(viewingRental)}
        onClose={() => setViewingRental(null)}
        title="Rental Agreement Details"
      >
        {viewingRental && (
          <div className="space-y-4 text-sm">
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <div>
                <h3 className="text-base font-semibold text-slate-900">
                  {viewingRental.propertyName} — {viewingRental.unitNumber}
                </h3>
                <p className="text-xs text-slate-500">Tenant: {viewingRental.tenantName}</p>
              </div>
              <Badge tone={statusTone(viewingRental.status)}>{viewingRental.status}</Badge>
            </div>

            <div className="grid grid-cols-2 gap-4 rounded-xl bg-slate-50 p-4">
              <div>
                <span className="block text-xs text-slate-500">Start Date</span>
                <span className="font-semibold text-slate-900">
                  {formatDate(viewingRental.startDate)}
                </span>
              </div>
              <div>
                <span className="block text-xs text-slate-500">End Date</span>
                <span className="font-semibold text-slate-900">
                  {formatDate(viewingRental.endDate)}
                </span>
              </div>
              <div>
                <span className="block text-xs text-slate-500">Monthly Rent</span>
                <span className="font-semibold text-slate-900">
                  {formatCurrency(viewingRental.monthlyRent)}
                </span>
              </div>
              <div>
                <span className="block text-xs text-slate-500">Security Deposit</span>
                <span className="font-semibold text-blue-700">
                  {formatCurrency(viewingRental.securityDeposit)}
                </span>
              </div>
            </div>

            {viewingRental.notes && (
              <div>
                <span className="block text-xs font-medium text-slate-500">Notes</span>
                <p className="mt-1 text-slate-700">{viewingRental.notes}</p>
              </div>
            )}
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(endingRental)}
        onClose={() => setEndingRental(null)}
        onConfirm={confirmEndRental}
        title="End Rental Agreement"
        message={`Mark "${endingRental?.propertyName} (${endingRental?.unitNumber})" as Ended? This moves the lease to rental history.`}
        confirmLabel="End Rental"
      />
    </div>
  );
}
