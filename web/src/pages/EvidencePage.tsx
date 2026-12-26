import React, { useMemo, useState } from 'react';
import { AlertTriangle, Camera, Eye, ShieldAlert, Trash2, Upload } from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  Select,
  Textarea,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { evidenceService } from '../services/evidenceService';
import { inspectionService } from '../services/inspectionService';
import { propertyService } from '../services/propertyService';
import type { EvidenceItem, RoomCategory } from '../types';
import { formatDateTime, formatFileSize } from '../utils/formatters';

export function EvidencePage() {
  const { user, notify } = useAuth();
  const [items, setItems] = useState<EvidenceItem[]>(() => evidenceService.list().data);
  const properties = useMemo(() => propertyService.list().data, []);
  const inspections = useMemo(() => inspectionService.list().data, []);

  const [filterInspection, setFilterInspection] = useState('ALL');
  const [filterRoom, setFilterRoom] = useState('ALL');

  // Upload modal state
  const [uploadOpen, setUploadOpen] = useState(false);
  const [propertyId, setPropertyId] = useState(properties[0]?.id || '');
  const [inspectionId, setInspectionId] = useState(inspections[0]?.id || '');
  const [roomId, setRoomId] = useState(inspections[0]?.rooms[0]?.id || '');
  const [description, setDescription] = useState('');
  const [fileMeta, setFileMeta] = useState<{
    name: string;
    size: number;
    type: string;
    originalDataUrl: string;
    previewDataUrl: string;
  } | null>(null);
  const [uploadError, setUploadError] = useState('');

  // Preview & Authorized Removal state
  const [previewItem, setPreviewItem] = useState<EvidenceItem | null>(null);
  const [removingItem, setRemovingItem] = useState<EvidenceItem | null>(null);
  const [removeReason, setRemoveReason] = useState('');

  const refresh = () => setItems(evidenceService.list().data);

  const selectedInspection = inspections.find((i) => i.id === inspectionId);
  const availableRooms = selectedInspection?.rooms || [];

  const filtered = useMemo(() => {
    return items.filter((ev) => {
      const matchInsp = filterInspection === 'ALL' || ev.inspectionId === filterInspection;
      const matchRoom = filterRoom === 'ALL' || ev.roomCategory === filterRoom;
      return matchInsp && matchRoom;
    });
  }, [items, filterInspection, filterRoom]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setUploadError('Please select a valid image file (PNG, JPG, WebP, SVG).');
      return;
    }

    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        const originalDataUrl = reader.result;
        // Create a distinct preview copy (without modifying the originalDataUrl)
        setFileMeta({
          name: file.name,
          size: file.size,
          type: file.type,
          originalDataUrl,
          previewDataUrl: originalDataUrl,
        });
        setUploadError('');
      }
    };
    reader.readAsDataURL(file);
  };

  const handleSaveEvidence = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    if (!fileMeta) {
      setUploadError('Please select an image file first.');
      return;
    }
    if (!description.trim()) {
      setUploadError('Please add a brief description of the evidence.');
      return;
    }

    const prop = properties.find((p) => p.id === propertyId);
    const insp = inspections.find((i) => i.id === inspectionId);
    const room = insp?.rooms.find((r) => r.id === roomId);

    const res = evidenceService.add(
      {
        propertyId,
        propertyName: prop?.name || insp?.propertyName || 'Property',
        inspectionId,
        inspectionTitle: insp?.title || 'Inspection',
        roomId: room?.id || 'room-other',
        roomName: room?.name || 'General Area',
        roomCategory: (room?.category || 'Other Areas') as RoomCategory,
        description: description.trim(),
        fileName: fileMeta.name,
        fileSize: fileMeta.size,
        mimeType: fileMeta.type,
        originalDataUrl: fileMeta.originalDataUrl,
        previewDataUrl: fileMeta.previewDataUrl,
        uploadedById: user.id,
        uploadedByName: user.name,
      },
      user
    );

    if (res.success) {
      notify('success', 'Evidence saved locally with original file preserved.');
      refresh();
      setUploadOpen(false);
      setFileMeta(null);
      setDescription('');
    }
  };

  const handleAuthorizedRemove = (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !removingItem) return;
    const res = evidenceService.removeAuthorized(removingItem.id, user, removeReason);
    if (res.success) {
      notify('info', res.message || 'Evidence removed.');
      refresh();
      setRemovingItem(null);
      setRemoveReason('');
    } else {
      notify('error', res.message || 'Unauthorized removal.');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Evidence Management</h1>
          <p className="mt-1 text-sm text-slate-500">
            Upload local inspection photos with browser File API. Original files are never altered.
          </p>
        </div>
        <Button icon={<Upload className="h-4 w-4" />} onClick={() => setUploadOpen(true)}>
          Upload Evidence
        </Button>
      </div>

      {/* Privacy Warning Banner */}
      <div className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
        <ShieldAlert className="mt-0.5 h-5 w-5 shrink-0 text-amber-700" />
        <div>
          <p className="font-semibold">Privacy Notice Before Image Capture or Upload</p>
          <p className="mt-0.5 text-xs text-amber-800">
            Please avoid capturing people, identity documents or unrelated personal belongings.
          </p>
        </div>
      </div>

      {/* Filters */}
      <Card padding="sm">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Select
            value={filterInspection}
            onChange={(e) => setFilterInspection(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Inspections' },
              ...inspections.map((i) => ({ value: i.id, label: i.title })),
            ]}
          />
          <Select
            value={filterRoom}
            onChange={(e) => setFilterRoom(e.target.value)}
            options={[
              { value: 'ALL', label: 'All Room Categories' },
              { value: 'Living Room', label: 'Living Room' },
              { value: 'Bedroom', label: 'Bedroom' },
              { value: 'Kitchen', label: 'Kitchen' },
              { value: 'Bathroom', label: 'Bathroom' },
              { value: 'Balcony', label: 'Balcony' },
              { value: 'Other Areas', label: 'Other Areas' },
            ]}
          />
        </div>
      </Card>

      {/* Gallery */}
      {filtered.length === 0 ? (
        <EmptyState
          icon={<Camera className="h-6 w-6" />}
          title="No evidence found"
          description="Upload inspection photos or adjust your room and inspection filters."
          action={
            <Button icon={<Upload className="h-4 w-4" />} onClick={() => setUploadOpen(true)}>
              Upload Evidence
            </Button>
          }
        />
      ) : (
        <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {filtered.map((ev) => (
            <Card key={ev.id} padding="none" className="flex flex-col overflow-hidden">
              <div
                className="relative h-48 cursor-pointer bg-slate-100"
                onClick={() => setPreviewItem(ev)}
              >
                <img
                  src={ev.previewDataUrl}
                  alt={ev.description}
                  className="h-full w-full object-cover"
                />
                <div className="absolute left-3 top-3 flex gap-1.5">
                  <Badge tone="blue">{ev.roomCategory}</Badge>
                  <Badge tone="green">Original Preserved</Badge>
                </div>
              </div>

              <div className="flex flex-1 flex-col p-4">
                <p className="text-xs font-semibold text-blue-700">{ev.propertyName}</p>
                <h3 className="mt-0.5 text-sm font-semibold text-slate-900">{ev.roomName}</h3>
                <p className="mt-1 line-clamp-2 text-xs text-slate-600">{ev.description}</p>

                <div className="mt-3 space-y-0.5 border-t border-slate-100 pt-2.5 text-[11px] text-slate-500">
                  <p className="truncate">Inspection: {ev.inspectionTitle}</p>
                  <p>
                    Uploaded: {formatDateTime(ev.uploadedAt)} by {ev.uploadedByName}
                  </p>
                </div>

                <div className="mt-3 flex justify-end gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    icon={<Eye className="h-3.5 w-3.5" />}
                    onClick={() => setPreviewItem(ev)}
                  >
                    Preview
                  </Button>
                  {(user?.role === 'manager' || user?.role === 'admin') && (
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-rose-600 hover:bg-rose-50"
                      icon={<Trash2 className="h-3.5 w-3.5" />}
                      onClick={() => setRemovingItem(ev)}
                    >
                      Remove
                    </Button>
                  )}
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Upload Modal */}
      <Modal
        open={uploadOpen}
        onClose={() => setUploadOpen(false)}
        title="Upload Evidence Image"
        subtitle="Stored locally in browser LocalStorage using File API — zero cloud uploads."
      >
        <form onSubmit={handleSaveEvidence} className="space-y-4">
          <div className="flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" />
            <span>
              <strong>Privacy Warning:</strong> Please avoid capturing people, identity documents or
              unrelated personal belongings.
            </span>
          </div>

          {uploadError && (
            <p className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {uploadError}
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
              label="Inspection"
              value={inspectionId}
              onChange={(e) => {
                const nextInsp = inspections.find((i) => i.id === e.target.value);
                setInspectionId(e.target.value);
                setRoomId(nextInsp?.rooms[0]?.id || '');
              }}
              options={inspections.map((i) => ({ value: i.id, label: i.title }))}
            />
          </div>

          <Select
            label="Room"
            value={roomId}
            onChange={(e) => setRoomId(e.target.value)}
            options={
              availableRooms.length > 0
                ? availableRooms.map((r) => ({
                    value: r.id,
                    label: `${r.name} (${r.category})`,
                  }))
                : [{ value: 'room-other', label: 'Other Areas' }]
            }
          />

          <div>
            <label className="mb-1.5 block text-sm font-medium text-slate-700">
              Select Image from Device <span className="text-rose-600">*</span>
            </label>
            <input
              type="file"
              accept="image/*"
              onChange={handleFileChange}
              className="block w-full text-xs text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-blue-50 file:px-3 file:py-2 file:text-xs file:font-semibold file:text-blue-700 hover:file:bg-blue-100"
            />
          </div>

          {fileMeta && (
            <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
              <div className="mb-2 flex items-center justify-between text-xs">
                <span className="font-semibold text-slate-700">
                  Preview Image (Before Saving)
                </span>
                <Badge tone="blue">
                  {fileMeta.name} ({formatFileSize(fileMeta.size)})
                </Badge>
              </div>
              <img
                src={fileMeta.previewDataUrl}
                alt="Local upload preview"
                className="h-44 w-full rounded-lg object-cover border border-slate-200"
              />
            </div>
          )}

          <Textarea
            label="Evidence Description"
            rows={3}
            placeholder="Describe what this image documents..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            required
          />

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setUploadOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">Save Evidence</Button>
          </div>
        </form>
      </Modal>

      {/* Preview Modal */}
      <Modal
        open={Boolean(previewItem)}
        onClose={() => setPreviewItem(null)}
        title={previewItem ? `${previewItem.roomName} — Evidence Preview` : 'Evidence Preview'}
        maxWidth="xl"
      >
        {previewItem && (
          <div className="space-y-4">
            <img
              src={previewItem.originalDataUrl}
              alt={previewItem.description}
              className="max-h-[60vh] w-full rounded-xl border border-slate-200 bg-slate-100 object-contain"
            />
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
              <span>
                <strong>File:</strong> {previewItem.fileName} ({formatFileSize(previewItem.fileSize)})
              </span>
              <Badge tone="green">
                Original Evidence Preserved (Unmodified)
              </Badge>
            </div>
            <p className="text-sm text-slate-800">{previewItem.description}</p>
            <p className="text-xs text-slate-500">
              Uploaded {formatDateTime(previewItem.uploadedAt)} by {previewItem.uploadedByName} •{' '}
              {previewItem.inspectionTitle}
            </p>
          </div>
        )}
      </Modal>

      {/* Authorized Removal Modal */}
      <Modal
        open={Boolean(removingItem)}
        onClose={() => setRemovingItem(null)}
        title="Authorized Demo Evidence Removal"
        subtitle="Removals are restricted to Managers/Admins and recorded in the local activity log."
        maxWidth="sm"
      >
        <form onSubmit={handleAuthorizedRemove} className="space-y-4">
          <p className="text-sm text-slate-600">
            Confirm authorized removal of <strong>{removingItem?.fileName}</strong>.
          </p>
          <Input
            label="Reason for Removal"
            placeholder="e.g., Duplicate upload or accidental personal item"
            value={removeReason}
            onChange={(e) => setRemoveReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => setRemovingItem(null)}>
              Cancel
            </Button>
            <Button type="submit" variant="danger">
              Confirm Authorized Removal
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
