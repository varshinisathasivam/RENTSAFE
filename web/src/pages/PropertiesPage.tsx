import React, { useMemo, useState } from 'react';
import { Building2, Plus, RotateCcw, Search } from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { PropertyCard } from '../components/PropertyCard';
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
import { propertyService } from '../services/propertyService';
import type { Property, PropertyStatus } from '../types';
import { formatCurrency } from '../utils/formatters';
import {
  buildPropertySearchParams,
  DEFAULT_PROPERTY_FILTERS,
  filterAndSortProperties,
  getAvailablePropertyCities,
  hasActivePropertyFilters,
  parsePropertyFiltersFromSearchParams,
  PROPERTY_SORT_LABELS,
  type PropertyFilters,
  type PropertySortOption,
} from '../utils/propertyFilters';

interface PropertyFormState {
  name: string;
  address: string;
  city: string;
  state: string;
  postalCode: string;
  type: Property['type'];
  rooms: string;
  totalUnits: string;
  availableUnits: string;
  status: PropertyStatus;
  monthlyRentDefault: string;
  description: string;
  imageUrl: string;
}

const EMPTY_FORM: PropertyFormState = {
  name: '',
  address: '',
  city: '',
  state: '',
  postalCode: '',
  type: 'Apartment',
  rooms: '3',
  totalUnits: '1',
  availableUnits: '1',
  status: 'Available',
  monthlyRentDefault: '2000',
  description: '',
  imageUrl: '',
};

export function PropertiesPage() {
  const { user, notify } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [properties, setProperties] = useState<Property[]>(() => propertyService.list().data);

  const filters = useMemo(
    () => parsePropertyFiltersFromSearchParams(searchParams),
    [searchParams]
  );

  const updateFilters = (patch: Partial<PropertyFilters>, replace = false) => {
    const nextFilters: PropertyFilters = { ...filters, ...patch };
    const nextParams = buildPropertySearchParams(nextFilters);
    if (nextParams.toString() === searchParams.toString()) return;
    setSearchParams(nextParams, { replace });
  };

  const clearFilters = () => {
    const emptyParams = buildPropertySearchParams(DEFAULT_PROPERTY_FILTERS);
    if (emptyParams.toString() === searchParams.toString()) return;
    setSearchParams(emptyParams, { replace: false });
  };

  const [formModalOpen, setFormModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<PropertyFormState>(EMPTY_FORM);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const [viewingProperty, setViewingProperty] = useState<Property | null>(null);
  const [deletingProperty, setDeletingProperty] = useState<Property | null>(null);

  const canManage = user?.role === 'owner' || user?.role === 'manager' || user?.role === 'admin';

  const refresh = () => setProperties(propertyService.list().data);

  const cityOptions = useMemo(() => getAvailablePropertyCities(properties), [properties]);

  const filtered = useMemo(
    () => filterAndSortProperties(properties, filters),
    [properties, filters]
  );

  const filtersActive = hasActivePropertyFilters(filters);

  const openCreate = () => {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setErrors({});
    setFormModalOpen(true);
  };

  const openEdit = (prop: Property) => {
    setEditingId(prop.id);
    setForm({
      name: prop.name,
      address: prop.address,
      city: prop.city,
      state: prop.state,
      postalCode: prop.postalCode,
      type: prop.type,
      rooms: String(prop.rooms),
      totalUnits: String(prop.totalUnits),
      availableUnits: String(prop.availableUnits),
      status: prop.status,
      monthlyRentDefault: String(prop.monthlyRentDefault),
      description: prop.description,
      imageUrl: prop.imageUrl,
    });
    setErrors({});
    setFormModalOpen(true);
  };

  const handleImageUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      notify('error', 'Please select a valid image file.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setForm((prev) => ({ ...prev, imageUrl: reader.result as string }));
      }
    };
    reader.readAsDataURL(file);
  };

  const validate = () => {
    const next: Record<string, string> = {};
    if (!form.name.trim()) next.name = 'Property name is required.';
    if (!form.address.trim()) next.address = 'Address is required.';
    if (!form.city.trim()) next.city = 'City is required.';
    if (Number(form.rooms) < 1) next.rooms = 'Rooms must be at least 1.';
    if (Number(form.totalUnits) < 1) next.totalUnits = 'Total units must be at least 1.';
    if (Number(form.availableUnits) < 0 || Number(form.availableUnits) > Number(form.totalUnits)) {
      next.availableUnits = 'Available units must be between 0 and total units.';
    }
    if (Number(form.monthlyRentDefault) <= 0) {
      next.monthlyRentDefault = 'Monthly rent must be positive.';
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !validate()) return;

    const payload = {
      name: form.name.trim(),
      address: form.address.trim(),
      city: form.city.trim(),
      state: form.state.trim() || 'TX',
      postalCode: form.postalCode.trim() || '00000',
      type: form.type,
      rooms: Number(form.rooms),
      totalUnits: Number(form.totalUnits),
      availableUnits: Number(form.availableUnits),
      status: form.status,
      monthlyRentDefault: Number(form.monthlyRentDefault),
      description: form.description.trim(),
      ...(form.imageUrl ? { imageUrl: form.imageUrl } : {}),
      ownerId: user.role === 'owner' ? user.id : 'usr-owner-1',
      managerId: user.role === 'manager' ? user.id : 'usr-manager-1',
    };

    if (editingId) {
      const res = propertyService.update(editingId, payload, user);
      if (res.success) {
        notify('success', 'Property updated.');
        refresh();
        setFormModalOpen(false);
      }
    } else {
      const res = propertyService.create(payload, user);
      if (res.success) {
        notify('success', 'Property added to local storage.');
        refresh();
        setFormModalOpen(false);
      }
    }
  };

  const confirmDelete = () => {
    if (!user || !deletingProperty) return;
    const res = propertyService.remove(deletingProperty.id, user);
    if (res.success) {
      notify('info', `Deleted "${deletingProperty.name}".`);
      refresh();
    }
    setDeletingProperty(null);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Property Management</h1>
          <p className="mt-1 text-sm text-slate-500">
            Browse, search, and manage residential properties stored in LocalStorage.
          </p>
        </div>
        {canManage && (
          <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
            Add Property
          </Button>
        )}
      </div>

      {/* Filters & Sorting */}
      <Card padding="sm">
        <div className="space-y-3">
          <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
            <div className="relative md:col-span-2">
              <Search
                aria-hidden="true"
                className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400"
              />
              <input
                type="text"
                aria-label="Search properties"
                placeholder="Search by property name, address, or city..."
                value={filters.search}
                onChange={(e) => updateFilters({ search: e.target.value }, true)}
                className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
              />
            </div>
            <Select
              aria-label="Filter by status"
              value={filters.status}
              onChange={(e) =>
                updateFilters({ status: e.target.value as PropertyFilters['status'] })
              }
              options={[
                { value: 'ALL', label: 'All Statuses' },
                { value: 'Available', label: 'Available' },
                { value: 'Occupied', label: 'Occupied' },
                { value: 'Maintenance', label: 'Maintenance' },
                { value: 'Inactive', label: 'Inactive' },
              ]}
            />
            <Select
              aria-label="Filter by property type"
              value={filters.type}
              onChange={(e) =>
                updateFilters({ type: e.target.value as PropertyFilters['type'] })
              }
              options={[
                { value: 'ALL', label: 'All Types' },
                { value: 'Apartment', label: 'Apartment' },
                { value: 'House', label: 'House' },
                { value: 'Condo', label: 'Condo' },
                { value: 'Townhouse', label: 'Townhouse' },
                { value: 'Studio', label: 'Studio' },
              ]}
            />
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Select
              aria-label="Filter by city"
              value={filters.city}
              onChange={(e) => updateFilters({ city: e.target.value })}
              options={[
                { value: 'ALL', label: 'All Cities' },
                ...cityOptions.map((city) => ({ value: city, label: city })),
              ]}
            />
            <input
              type="number"
              min={0}
              aria-label="Minimum monthly rent"
              placeholder="Min rent ($)"
              value={filters.minPrice}
              onChange={(e) => updateFilters({ minPrice: e.target.value }, true)}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
            <input
              type="number"
              min={0}
              aria-label="Maximum monthly rent"
              placeholder="Max rent ($)"
              value={filters.maxPrice}
              onChange={(e) => updateFilters({ maxPrice: e.target.value }, true)}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
            <Select
              aria-label="Sort properties"
              value={filters.sort}
              onChange={(e) =>
                updateFilters({ sort: e.target.value as PropertySortOption })
              }
              options={[
                { value: 'default', label: PROPERTY_SORT_LABELS.default },
                { value: 'price_asc', label: PROPERTY_SORT_LABELS.price_asc },
                { value: 'price_desc', label: PROPERTY_SORT_LABELS.price_desc },
                { value: 'newest', label: PROPERTY_SORT_LABELS.newest },
              ]}
            />
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 pt-1 text-xs text-slate-500">
            <span aria-live="polite">
              Showing <strong className="font-semibold text-slate-800">{filtered.length}</strong> of{' '}
              {properties.length} properties
              {filters.sort !== 'default' ? ` · Sorted by ${PROPERTY_SORT_LABELS[filters.sort]}` : ''}
            </span>
            {filtersActive && (
              <Button
                type="button"
                size="sm"
                variant="ghost"
                icon={<RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />}
                onClick={clearFilters}
              >
                Clear Filters
              </Button>
            )}
          </div>
        </div>
      </Card>

      {/* Grid */}
      {filtered.length === 0 ? (
        <div
          key={`empty-${filters.status}-${filters.type}-${filters.city}-${filters.search}`}
          className="rs-prop-listing-enter"
        >
          <EmptyState
            icon={<Building2 className="h-6 w-6" />}
            title="No matching properties"
            description="Try clearing your search filters or add a new property."
            action={
              filtersActive ? (
                <Button
                  variant="outline"
                  icon={<RotateCcw className="h-4 w-4" aria-hidden="true" />}
                  onClick={clearFilters}
                >
                  Clear Filters
                </Button>
              ) : canManage ? (
                <Button icon={<Plus className="h-4 w-4" />} onClick={openCreate}>
                  Add Property
                </Button>
              ) : undefined
            }
          />
        </div>
      ) : (
        <div
          key={`grid-${filters.status}-${filters.type}-${filters.city}-${filters.sort}`}
          className="grid grid-cols-1 gap-5 md:grid-cols-2 xl:grid-cols-3"
        >
          {filtered.map((prop, index) => (
            <PropertyCard
              key={prop.id}
              property={prop}
              index={index}
              canManage={canManage}
              onView={setViewingProperty}
              onEdit={openEdit}
              onDelete={setDeletingProperty}
            />
          ))}
        </div>
      )}

      {/* Create / Edit Modal */}
      <Modal
        open={formModalOpen}
        onClose={() => setFormModalOpen(false)}
        title={editingId ? 'Edit Property' : 'Add New Property'}
        subtitle="All changes persist locally in browser LocalStorage."
      >
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Property Name"
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              error={errors.name}
              required
            />
            <Select
              label="Property Type"
              value={form.type}
              onChange={(e) => setForm({ ...form, type: e.target.value as Property['type'] })}
              options={[
                { value: 'Apartment', label: 'Apartment' },
                { value: 'House', label: 'House' },
                { value: 'Condo', label: 'Condo' },
                { value: 'Townhouse', label: 'Townhouse' },
                { value: 'Studio', label: 'Studio' },
              ]}
            />
          </div>

          <Input
            label="Street Address"
            value={form.address}
            onChange={(e) => setForm({ ...form, address: e.target.value })}
            error={errors.address}
            required
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Input
              label="City"
              value={form.city}
              onChange={(e) => setForm({ ...form, city: e.target.value })}
              error={errors.city}
              required
            />
            <Input
              label="State"
              value={form.state}
              onChange={(e) => setForm({ ...form, state: e.target.value })}
            />
            <Input
              label="Postal Code"
              value={form.postalCode}
              onChange={(e) => setForm({ ...form, postalCode: e.target.value })}
            />
          </div>

          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <Input
              label="Rooms"
              type="number"
              min={1}
              value={form.rooms}
              onChange={(e) => setForm({ ...form, rooms: e.target.value })}
              error={errors.rooms}
              required
            />
            <Input
              label="Total Units"
              type="number"
              min={1}
              value={form.totalUnits}
              onChange={(e) => setForm({ ...form, totalUnits: e.target.value })}
              error={errors.totalUnits}
              required
            />
            <Input
              label="Available Units"
              type="number"
              min={0}
              value={form.availableUnits}
              onChange={(e) => setForm({ ...form, availableUnits: e.target.value })}
              error={errors.availableUnits}
              required
            />
            <Input
              label="Monthly Rent ($)"
              type="number"
              min={100}
              value={form.monthlyRentDefault}
              onChange={(e) => setForm({ ...form, monthlyRentDefault: e.target.value })}
              error={errors.monthlyRentDefault}
              required
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Status"
              value={form.status}
              onChange={(e) => setForm({ ...form, status: e.target.value as PropertyStatus })}
              options={[
                { value: 'Available', label: 'Available' },
                { value: 'Occupied', label: 'Occupied' },
                { value: 'Maintenance', label: 'Maintenance' },
                { value: 'Inactive', label: 'Inactive' },
              ]}
            />
            <div>
              <label className="mb-1.5 block text-sm font-medium text-slate-700">
                Property Image (Local File API)
              </label>
              <input
                type="file"
                accept="image/*"
                onChange={handleImageUpload}
                className="block w-full text-xs text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-blue-50 file:px-3 file:py-2 file:text-xs file:font-semibold file:text-blue-700 hover:file:bg-blue-100"
              />
            </div>
          </div>

          {form.imageUrl && (
            <div className="rounded-lg border border-slate-200 p-2">
              <img
                src={form.imageUrl}
                alt="Property preview"
                className="h-32 w-full rounded-md object-cover"
              />
            </div>
          )}

          <Textarea
            label="Description"
            rows={3}
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
          />

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">{editingId ? 'Save Changes' : 'Create Property'}</Button>
          </div>
        </form>
      </Modal>

      {/* Detail Modal */}
      <Modal
        open={Boolean(viewingProperty)}
        onClose={() => setViewingProperty(null)}
        title={viewingProperty?.name || 'Property Details'}
      >
        {viewingProperty && (
          <div className="space-y-4">
            <img
              src={viewingProperty.imageUrl}
              alt={viewingProperty.name}
              className="h-52 w-full rounded-xl border border-slate-200 object-cover"
            />
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="text-sm font-medium text-slate-700">
                {viewingProperty.address}, {viewingProperty.city}, {viewingProperty.state}{' '}
                {viewingProperty.postalCode}
              </p>
              <Badge tone={statusTone(viewingProperty.status)}>{viewingProperty.status}</Badge>
            </div>
            <p className="text-sm leading-relaxed text-slate-600">{viewingProperty.description}</p>
            <div className="grid grid-cols-2 gap-3 rounded-xl bg-slate-50 p-4 text-sm sm:grid-cols-4">
              <div>
                <span className="block text-xs text-slate-500">Type</span>
                <span className="font-semibold text-slate-900">{viewingProperty.type}</span>
              </div>
              <div>
                <span className="block text-xs text-slate-500">Rooms</span>
                <span className="font-semibold text-slate-900">{viewingProperty.rooms}</span>
              </div>
              <div>
                <span className="block text-xs text-slate-500">Units Available</span>
                <span className="font-semibold text-slate-900">
                  {viewingProperty.availableUnits} / {viewingProperty.totalUnits}
                </span>
              </div>
              <div>
                <span className="block text-xs text-slate-500">Default Rent</span>
                <span className="font-semibold text-slate-900">
                  {formatCurrency(viewingProperty.monthlyRentDefault)}
                </span>
              </div>
            </div>
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(deletingProperty)}
        onClose={() => setDeletingProperty(null)}
        onConfirm={confirmDelete}
        title="Delete Property"
        message={`Are you sure you want to remove "${deletingProperty?.name}" from local storage? This action cannot be undone.`}
        confirmLabel="Delete Property"
      />
    </div>
  );
}
