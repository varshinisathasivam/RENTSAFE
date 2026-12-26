import { useMemo, useState } from 'react';
import { AlertCircle, CheckCircle2, CheckSquare, MessageSquare, XCircle } from 'lucide-react';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Modal,
  statusTone,
  Textarea,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { evidenceService } from '../services/evidenceService';
import { inspectionService } from '../services/inspectionService';
import type { Inspection } from '../types';
import { formatDate, formatDateTime } from '../utils/formatters';

export function AcknowledgementsPage() {
  const { user, notify } = useAuth();
  const [inspections, setInspections] = useState<Inspection[]>(() => inspectionService.list().data);
  const allEvidence = useMemo(() => evidenceService.list().data, []);

  const [selected, setSelected] = useState<Inspection | null>(null);
  const [comment, setComment] = useState('');

  const refresh = () => setInspections(inspectionService.list().data);

  const submittedInspections = useMemo(
    () =>
      inspections.filter(
        (i) =>
          i.status === 'Submitted' ||
          i.status === 'Acknowledged' ||
          i.status === 'Changes Requested'
      ),
    [inspections]
  );

  const pendingForUser = useMemo(() => {
    if (!user) return [];
    return submittedInspections.filter((i) => {
      if (user.role === 'tenant') return i.tenantAck.status === 'Pending';
      if (user.role === 'owner') return i.ownerAck.status === 'Pending';
      return i.tenantAck.status === 'Pending' || i.ownerAck.status === 'Pending';
    });
  }, [submittedInspections, user]);

  const canActOn = (insp: Inspection) => {
    if (!user) return false;
    if (user.role === 'tenant') return insp.tenantAck.status === 'Pending' || insp.tenantAck.status === 'Changes Requested';
    if (user.role === 'owner') return insp.ownerAck.status === 'Pending' || insp.ownerAck.status === 'Changes Requested';
    return false;
  };

  const handleDecision = (decision: 'Accepted' | 'Changes Requested') => {
    if (!user || !selected) return;
    if (decision === 'Changes Requested' && !comment.trim()) {
      notify('error', 'Please enter a comment explaining the requested changes.');
      return;
    }
    const res = inspectionService.submitAcknowledgement(selected.id, user, decision, comment);
    if (res.success) {
      notify('success', res.message || 'Demo acknowledgement recorded.');
      refresh();
      setSelected(null);
      setComment('');
    }
  };

  const selectedEvidence = selected
    ? allEvidence.filter((e) => e.inspectionId === selected.id)
    : [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Inspection Acknowledgements
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Review submitted inspection reports, evidence, and record tenant or owner demo
          acknowledgements.
        </p>
      </div>

      {/* Demo Disclaimer */}
      <div className="flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-900">
        <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-blue-700" />
        <div>
          <p className="font-semibold">Demo Record Notice</p>
          <p className="mt-0.5 text-xs text-blue-800">
            All acknowledgements recorded here are <strong>frontend demo records</strong> stored in
            LocalStorage. They are not legally verified electronic signatures.
          </p>
        </div>
      </div>

      {pendingForUser.length > 0 && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900">
          <strong>Pending Acknowledgements ({pendingForUser.length}):</strong>{' '}
          {pendingForUser.map((p) => p.title).join(' • ')}
        </div>
      )}

      {submittedInspections.length === 0 ? (
        <EmptyState
          icon={<CheckSquare className="h-6 w-6" />}
          title="No submitted inspections yet"
          description="Submit an inspection from the Inspections module to review and acknowledge it here."
        />
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {submittedInspections.map((insp) => {
            const evCount = allEvidence.filter((e) => e.inspectionId === insp.id).length;
            return (
              <Card key={insp.id} className="flex flex-col justify-between">
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="flex items-center gap-2">
                        <Badge tone="blue">{insp.type}</Badge>
                        <Badge tone={statusTone(insp.status)}>{insp.status}</Badge>
                        <Badge tone="slate">Demo Record</Badge>
                      </div>
                      <h3 className="mt-2 text-base font-semibold text-slate-900">{insp.title}</h3>
                      <p className="text-xs text-slate-500">
                        Submitted: {formatDate(insp.submittedDate)} • {evCount} evidence photo(s)
                      </p>
                    </div>
                  </div>

                  <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-slate-700">Tenant Ack</span>
                        <Badge tone={statusTone(insp.tenantAck.status)}>
                          {insp.tenantAck.status}
                        </Badge>
                      </div>
                      {insp.tenantAck.date && (
                        <p className="mt-1 text-slate-500">
                          {insp.tenantAck.byUserName} • {formatDateTime(insp.tenantAck.date)}
                        </p>
                      )}
                      {insp.tenantAck.comment && (
                        <p className="mt-1 italic text-slate-600">"{insp.tenantAck.comment}"</p>
                      )}
                    </div>

                    <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-slate-700">Owner Ack</span>
                        <Badge tone={statusTone(insp.ownerAck.status)}>
                          {insp.ownerAck.status}
                        </Badge>
                      </div>
                      {insp.ownerAck.date && (
                        <p className="mt-1 text-slate-500">
                          {insp.ownerAck.byUserName} • {formatDateTime(insp.ownerAck.date)}
                        </p>
                      )}
                      {insp.ownerAck.comment && (
                        <p className="mt-1 italic text-slate-600">"{insp.ownerAck.comment}"</p>
                      )}
                    </div>
                  </div>
                </div>

                <div className="mt-4 flex justify-end border-t border-slate-100 pt-3">
                  <Button
                    size="sm"
                    onClick={() => {
                      setSelected(insp);
                      setComment('');
                    }}
                  >
                    {canActOn(insp) ? 'Review & Acknowledge' : 'View Record'}
                  </Button>
                </div>
              </Card>
            );
          })}
        </div>
      )}

      {/* Review & Acknowledge Modal */}
      <Modal
        open={Boolean(selected)}
        onClose={() => setSelected(null)}
        title={selected?.title || 'Inspection Acknowledgement'}
        subtitle="Demo acknowledgement record (not a legally binding electronic signature)"
        maxWidth="xl"
      >
        {selected && (
          <div className="space-y-5 text-sm">
            {selected.overallNotes && (
              <div className="rounded-lg bg-slate-50 p-3 text-xs text-slate-700">
                <strong>Inspector Notes:</strong> {selected.overallNotes}
              </div>
            )}

            <div>
              <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
                Room Conditions
              </h4>
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {selected.rooms.map((r) => (
                  <div
                    key={r.id}
                    className="flex items-center justify-between rounded-lg border border-slate-200 px-3 py-2 text-xs"
                  >
                    <div>
                      <p className="font-semibold text-slate-900">{r.name}</p>
                      {r.notes && <p className="text-slate-500">{r.notes}</p>}
                    </div>
                    <Badge tone={statusTone(r.condition)}>{r.condition}</Badge>
                  </div>
                ))}
              </div>
            </div>

            <div>
              <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
                Uploaded Evidence ({selectedEvidence.length})
              </h4>
              {selectedEvidence.length === 0 ? (
                <p className="text-xs text-slate-500">No evidence images attached to this inspection.</p>
              ) : (
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                  {selectedEvidence.map((ev) => (
                    <div key={ev.id} className="overflow-hidden rounded-lg border border-slate-200">
                      <img
                        src={ev.previewDataUrl}
                        alt={ev.description}
                        className="h-24 w-full object-cover"
                      />
                      <p className="truncate p-1.5 text-[11px] text-slate-600">{ev.roomName}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {canActOn(selected) ? (
              <div className="space-y-3 border-t border-slate-200 pt-4">
                <Textarea
                  label="Acknowledgement Comment"
                  rows={3}
                  placeholder="Add notes or describe any requested changes..."
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                />
                <div className="flex flex-wrap justify-end gap-2">
                  <Button
                    variant="outline"
                    className="text-rose-700 border-rose-200 hover:bg-rose-50"
                    icon={<XCircle className="h-4 w-4" />}
                    onClick={() => handleDecision('Changes Requested')}
                  >
                    Request Changes
                  </Button>
                  <Button
                    icon={<CheckCircle2 className="h-4 w-4" />}
                    onClick={() => handleDecision('Accepted')}
                  >
                    Accept Inspection (Demo Record)
                  </Button>
                </div>
              </div>
            ) : (
              <div className="flex items-center gap-2 rounded-lg bg-slate-50 p-3 text-xs text-slate-600">
                <MessageSquare className="h-4 w-4 text-slate-400" />
                <span>
                  {user?.role === 'manager' || user?.role === 'admin'
                    ? 'Switch to a Tenant or Property Owner demo account to submit an acknowledgement.'
                    : 'Your demo acknowledgement has already been recorded for this inspection.'}
                </span>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
