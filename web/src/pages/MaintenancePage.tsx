import React, { useMemo, useState } from 'react';
import { MessageSquare, Plus, Search, Wrench } from 'lucide-react';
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
import { authService } from '../services/authService';
import { maintenanceService } from '../services/maintenanceService';
import { propertyService } from '../services/propertyService';
import type { MaintenancePriority, MaintenanceRequest, MaintenanceStatus } from '../types';
import { formatDateTime } from '../utils/formatters';

export function MaintenancePage() {
  const { user, notify } = useAuth();
  const [requests, setRequests] = useState<MaintenanceRequest[]>(() => maintenanceService.list().data);
  const properties = useMemo(() => propertyService.list().data, []);
  const managers = useMemo(() => authService.getUsersByRole('manager'), []);

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');

  // Create modal
  const [createOpen, setCreateOpen] = useState(false);
  const [propertyId, setPropertyId] = useState(properties[0]?.id || '');
  const [roomName, setRoomName] = useState('Kitchen');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [priority, setPriority] = useState<MaintenancePriority>('Medium');
  const [imageUrl, setImageUrl] = useState('');
  const [formError, setFormError] = useState('');

  // Detail & status modal
  const [selected, setSelected] = useState<MaintenanceRequest | null>(null);
  const [commentText, setCommentText] = useState('');
  const [newStatus, setNewStatus] = useState<MaintenanceStatus>('Pending');
  const [assignedManagerId, setAssignedManagerId] = useState(managers[0]?.id || '');

  const canManageStatus = user?.role === 'manager' || user?.role === 'owner' || user?.role === 'admin';

  const refresh = () => setRequests(maintenanceService.list().data);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return requests.filter((r) => {
      const matchesQ =
        !q ||
        r.title.toLowerCase().includes(q) ||
        r.propertyName.toLowerCase().includes(q) ||
        r.roomName.toLowerCase().includes(q);
      const matchesStatus = statusFilter === 'ALL' || r.status === statusFilter;
      const matchesPriority = priorityFilter === 'ALL' || r.priority === priorityFilter;
      return matchesQ && matchesStatus && matchesPriority;
    });
  }, [requests, search, statusFilter, priorityFilter]);

  const handleImageChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setFormError('Please select a valid image file.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setImageUrl(reader.result);
        setFormError('');
      }
    };
    reader.readAsDataURL(file);
  };

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    if (!title.trim() || !description.trim()) {
      setFormError('Issue title and description are required.');
      return;
    }
    const prop = properties.find((p) => p.id === propertyId);
    const res = maintenanceService.create(
      {
        propertyId,
        propertyName: prop?.name || 'Property',
        roomName,
        title: title.trim(),
        description: description.trim(),
        priority,
        imageUrl: imageUrl || undefined,
        requestedById: user.id,
        requestedByName: user.name,
      },
      user
    );

    if (res.success) {
      notify('success', 'Maintenance request submitted.');
      refresh();
      setCreateOpen(false);
      setTitle('');
      setDescription('');
      setImageUrl('');
      setFormError('');
    }
  };

  const openDetail = (req: MaintenanceRequest) => {
    setSelected(req);
    setNewStatus(req.status);
    setAssignedManagerId(req.assignedManagerId || managers[0]?.id || '');
    setCommentText('');
  };

  const handleStatusUpdate = () => {
    if (!user || !selected) return;
    const mgr = managers.find((m) => m.id === assignedManagerId);
    const res = maintenanceService.updateStatus(
      selected.id,
      newStatus,
      user,
      mgr ? { id: mgr.id, name: mgr.name } : undefined
    );
    if (res.success && res.data) {
      notify('success', res.message || 'Status updated.');
      setSelected(res.data);
      refresh();
    }
  };

  const handleAddComment = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !selected || !commentText.trim()) return;
    const res = maintenanceService.addComment(selected.id, commentText, user);
    if (res.success && res.data) {
      notify('success', 'Comment added.');
      setSelected(res.data);
      setCommentText('');
      refresh();
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Maintenance Management
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Submit repair issues, attach supporting photos, assign managers, and track progress.
          </p>
        </div>
        <Button icon={<Plus className="h-4 w-4" />} onClick={() => setCreateOpen(true)}>
          New Maintenance Request
        </Button>
      </div>

      {/* Search & Filters */}
      <Card padding="sm">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search by issue title, property, or room..."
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
              { value: 'Pending', label: 'Pending' },
              { value: 'In Progress', label: 'In Progress' },
              { value: 'Completed', label: 'Completed' },
              { value: 'Rejected', label: 'Rejected' },
            ]}
          />
          <Select
            value={priorityFilter}
            onChange={(e) => setPriorityFilter(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Priorities' },
              { value: 'Low', label: 'Low' },
              { value: 'Medium', label: 'Medium' },
              { value: 'High', label: 'High' },
              { value: 'Urgent', label: 'Urgent' },
            ]}
          />
        </div>
      </Card>

      {filtered.length === 0 ? (
        <EmptyState
          icon={<Wrench className="h-6 w-6" />}
          title="No maintenance requests"
          description="No requests match your search or filters."
        />
      ) : (
        <div className="space-y-3">
          {filtered.map((req) => (
            <Card key={req.id} className="transition-colors hover:border-blue-200">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={statusTone(req.status)}>{req.status}</Badge>
                    <Badge tone={statusTone(req.priority)}>{req.priority} Priority</Badge>
                    <span className="text-xs text-slate-500">
                      {req.propertyName} • {req.roomName}
                    </span>
                  </div>
                  <h3 className="text-base font-semibold text-slate-900">{req.title}</h3>
                  <p className="text-xs text-slate-600">{req.description}</p>
                  <p className="text-[11px] text-slate-400">
                    Requested by {req.requestedByName} • {formatDateTime(req.createdAt)}
                    {req.assignedManagerName && ` • Assigned to ${req.assignedManagerName}`}
                  </p>
                </div>

                <div className="flex items-center gap-2">
                  <span className="inline-flex items-center gap-1 text-xs text-slate-500">
                    <MessageSquare className="h-3.5 w-3.5" />
                    {req.comments.length}
                  </span>
                  <Button size="sm" variant="outline" onClick={() => openDetail(req)}>
                    Manage / History
                  </Button>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Create Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="New Maintenance Request"
      >
        <form onSubmit={handleCreate} className="space-y-4">
          {formError && (
            <p className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {formError}
            </p>
          )}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Property"
              value={propertyId}
              onChange={(e) => setPropertyId(e.target.value)}
              options={properties.map((p) => ({ value: p.id, label: p.name }))}
            />
            <Select
              label="Room"
              value={roomName}
              onChange={(e) => setRoomName(e.target.value)}
              options={[
                { value: 'Living Room', label: 'Living Room' },
                { value: 'Bedroom', label: 'Bedroom' },
                { value: 'Kitchen', label: 'Kitchen' },
                { value: 'Bathroom', label: 'Bathroom' },
                { value: 'Balcony', label: 'Balcony' },
                { value: 'Other Areas', label: 'Other Areas' },
              ]}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div className="sm:col-span-2">
              <Input
                label="Issue Title"
                placeholder="e.g., Kitchen faucet leaking"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                required
              />
            </div>
            <Select
              label="Priority"
              value={priority}
              onChange={(e) => setPriority(e.target.value as MaintenancePriority)}
              options={[
                { value: 'Low', label: 'Low' },
                { value: 'Medium', label: 'Medium' },
                { value: 'High', label: 'High' },
                { value: 'Urgent', label: 'Urgent' },
              ]}
            />
          </div>

          <Textarea
            label="Issue Description"
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            required
          />

          <div>
            <label className="mb-1.5 block text-sm font-medium text-slate-700">
              Supporting Image (Optional)
            </label>
            <input
              type="file"
              accept="image/*"
              onChange={handleImageChange}
              className="block w-full text-xs text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-blue-50 file:px-3 file:py-2 file:text-xs file:font-semibold file:text-blue-700"
            />
            {imageUrl && (
              <img
                src={imageUrl}
                alt="Supporting preview"
                className="mt-2 h-32 w-full rounded-lg border border-slate-200 object-cover"
              />
            )}
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">Submit Request</Button>
          </div>
        </form>
      </Modal>

      {/* Detail & Status Modal */}
      <Modal
        open={Boolean(selected)}
        onClose={() => setSelected(null)}
        title={selected?.title || 'Maintenance Request'}
        maxWidth="lg"
      >
        {selected && (
          <div className="space-y-5 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs text-slate-500">
                {selected.propertyName} • {selected.roomName}
              </span>
              <div className="flex gap-2">
                <Badge tone={statusTone(selected.status)}>{selected.status}</Badge>
                <Badge tone={statusTone(selected.priority)}>{selected.priority}</Badge>
              </div>
            </div>

            <p className="rounded-lg bg-slate-50 p-3 text-slate-700">{selected.description}</p>

            {selected.imageUrl && (
              <img
                src={selected.imageUrl}
                alt={selected.title}
                className="max-h-52 w-full rounded-lg border border-slate-200 object-cover"
              />
            )}

            {canManageStatus && (
              <div className="rounded-xl border border-slate-200 p-4 space-y-3">
                <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Update Status &amp; Assignment
                </h4>
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <Select
                    label="Status"
                    value={newStatus}
                    onChange={(e) => setNewStatus(e.target.value as MaintenanceStatus)}
                    options={[
                      { value: 'Pending', label: 'Pending' },
                      { value: 'In Progress', label: 'In Progress' },
                      { value: 'Completed', label: 'Completed' },
                      { value: 'Rejected', label: 'Rejected' },
                    ]}
                  />
                  <Select
                    label="Assign Manager"
                    value={assignedManagerId}
                    onChange={(e) => setAssignedManagerId(e.target.value)}
                    options={managers.map((m) => ({ value: m.id, label: m.name }))}
                  />
                </div>
                <div className="flex justify-end">
                  <Button size="sm" onClick={handleStatusUpdate}>
                    Update Request
                  </Button>
                </div>
              </div>
            )}

            <div className="space-y-3 border-t border-slate-200 pt-4">
              <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Comments &amp; History ({selected.comments.length})
              </h4>
              {selected.comments.length === 0 ? (
                <p className="text-xs text-slate-500">No comments yet.</p>
              ) : (
                <div className="space-y-2">
                  {selected.comments.map((c) => (
                    <div key={c.id} className="rounded-lg border border-slate-100 bg-slate-50 p-3 text-xs">
                      <div className="flex justify-between font-semibold text-slate-800">
                        <span>
                          {c.authorName} ({c.authorRole})
                        </span>
                        <span className="font-normal text-slate-400">
                          {formatDateTime(c.createdAt)}
                        </span>
                      </div>
                      <p className="mt-1 text-slate-700">{c.text}</p>
                    </div>
                  ))}
                </div>
              )}

              <form onSubmit={handleAddComment} className="flex gap-2">
                <input
                  type="text"
                  placeholder="Write an update or comment..."
                  value={commentText}
                  onChange={(e) => setCommentText(e.target.value)}
                  className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-xs focus:border-blue-600 focus:outline-none"
                />
                <Button type="submit" size="sm">
                  Add Comment
                </Button>
              </form>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
