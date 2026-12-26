import { useMemo, useState } from 'react';
import {
  AlertCircle,
  ArrowDownRight,
  ArrowLeftRight,
  ArrowUpRight,
  Minus,
} from 'lucide-react';
import { Badge, Card, CardHeader, EmptyState, Select, statusTone } from '../components/ui';
import { evidenceService } from '../services/evidenceService';
import { inspectionService } from '../services/inspectionService';
import type { ConditionRating } from '../types';
import { CONDITION_SCORE, formatDate } from '../utils/formatters';

interface RoomComparisonRow {
  roomName: string;
  category: string;
  moveInCondition?: ConditionRating;
  moveOutCondition?: ConditionRating;
  moveInNotes: string;
  moveOutNotes: string;
  delta: number; // >0 improved, <0 deteriorated, 0 unchanged
  statusLabel: 'Improved' | 'Unchanged' | 'Deteriorated' | 'Not Comparable';
}

export function ComparisonPage() {
  const inspections = useMemo(() => inspectionService.list().data, []);
  const evidence = useMemo(() => evidenceService.list().data, []);

  const moveInList = inspections.filter((i) => i.type === 'Move-In');
  const moveOutList = inspections.filter((i) => i.type === 'Move-Out');

  const [moveInId, setMoveInId] = useState(moveInList[0]?.id || '');
  const [moveOutId, setMoveOutId] = useState(moveOutList[0]?.id || '');

  const moveInInsp = moveInList.find((i) => i.id === moveInId);
  const moveOutInsp = moveOutList.find((i) => i.id === moveOutId);

  const comparison = useMemo(() => {
    if (!moveInInsp || !moveOutInsp) return null;

    const rows: RoomComparisonRow[] = [];
    const seen = new Set<string>();

    moveInInsp.rooms.forEach((inRoom) => {
      const key = `${inRoom.category}::${inRoom.name}`.toLowerCase();
      seen.add(key);
      const outRoom =
        moveOutInsp.rooms.find(
          (r) => `${r.category}::${r.name}`.toLowerCase() === key
        ) || moveOutInsp.rooms.find((r) => r.category === inRoom.category);

      if (!outRoom) {
        rows.push({
          roomName: inRoom.name,
          category: inRoom.category,
          moveInCondition: inRoom.condition,
          moveInNotes: inRoom.notes,
          moveOutNotes: 'Not recorded in move-out inspection.',
          delta: 0,
          statusLabel: 'Not Comparable',
        });
        return;
      }

      const delta = CONDITION_SCORE[outRoom.condition] - CONDITION_SCORE[inRoom.condition];
      rows.push({
        roomName: inRoom.name,
        category: inRoom.category,
        moveInCondition: inRoom.condition,
        moveOutCondition: outRoom.condition,
        moveInNotes: inRoom.notes,
        moveOutNotes: outRoom.notes,
        delta,
        statusLabel: delta > 0 ? 'Improved' : delta < 0 ? 'Deteriorated' : 'Unchanged',
      });
    });

    moveOutInsp.rooms.forEach((outRoom) => {
      const key = `${outRoom.category}::${outRoom.name}`.toLowerCase();
      if (!seen.has(key) && !rows.some((r) => r.category === outRoom.category)) {
        rows.push({
          roomName: outRoom.name,
          category: outRoom.category,
          moveOutCondition: outRoom.condition,
          moveInNotes: 'Not recorded in move-in inspection.',
          moveOutNotes: outRoom.notes,
          delta: 0,
          statusLabel: 'Not Comparable',
        });
      }
    });

    const deteriorated = rows.filter((r) => r.statusLabel === 'Deteriorated').length;
    const improved = rows.filter((r) => r.statusLabel === 'Improved').length;
    const unchanged = rows.filter((r) => r.statusLabel === 'Unchanged').length;

    return { rows, deteriorated, improved, unchanged };
  }, [moveInInsp, moveOutInsp]);

  const moveInEvidence = evidence.filter((e) => e.inspectionId === moveInId);
  const moveOutEvidence = evidence.filter((e) => e.inspectionId === moveOutId);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Move-In / Move-Out Comparison
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Compare baseline move-in conditions against move-out inspections using local comparison
          logic.
        </p>
      </div>

      {/* Important Liability Disclaimer */}
      <div className="flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-900">
        <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-blue-700" />
        <div>
          <p className="font-semibold">Objective Comparison Notice</p>
          <p className="mt-0.5 text-xs text-blue-800">
            This comparison summarizes manually entered inspection conditions and evidence using
            local frontend logic. It highlights differences but{' '}
            <strong>does not prove who caused any damage</strong>.
          </p>
        </div>
      </div>

      {/* Selectors */}
      <Card>
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <Select
            label="Select Move-In Inspection"
            value={moveInId}
            onChange={(e) => setMoveInId(e.target.value)}
            options={
              moveInList.length > 0
                ? moveInList.map((i) => ({
                    value: i.id,
                    label: `${i.title} (${formatDate(i.scheduledDate)})`,
                  }))
                : [{ value: '', label: 'No Move-In inspections available' }]
            }
          />
          <Select
            label="Select Move-Out Inspection"
            value={moveOutId}
            onChange={(e) => setMoveOutId(e.target.value)}
            options={
              moveOutList.length > 0
                ? moveOutList.map((i) => ({
                    value: i.id,
                    label: `${i.title} (${formatDate(i.scheduledDate)})`,
                  }))
                : [{ value: '', label: 'No Move-Out inspections available' }]
            }
          />
        </div>
      </Card>

      {!comparison ? (
        <EmptyState
          icon={<ArrowLeftRight className="h-6 w-6" />}
          title="Select both inspections to compare"
          description="Create at least one Move-In and one Move-Out inspection to view side-by-side condition differences."
        />
      ) : (
        <>
          {/* Summary */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Card>
              <p className="text-xs font-medium text-slate-500">Unchanged Rooms</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">{comparison.unchanged}</p>
            </Card>
            <Card>
              <p className="text-xs font-medium text-emerald-700">Improved Rooms</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">{comparison.improved}</p>
            </Card>
            <Card>
              <p className="text-xs font-medium text-rose-700">Condition Deteriorations</p>
              <p className="mt-1 text-2xl font-bold text-rose-700">{comparison.deteriorated}</p>
            </Card>
          </div>

          {/* Room-by-Room Comparison */}
          <Card>
            <CardHeader
              title="Room Condition Comparison"
              subtitle="Differences between Move-In and Move-Out ratings are highlighted below."
            />
            <div className="space-y-3">
              {comparison.rows.map((row) => (
                <div
                  key={`${row.category}-${row.roomName}`}
                  className={`rounded-xl border p-4 ${
                    row.statusLabel === 'Deteriorated'
                      ? 'border-rose-200 bg-rose-50/40'
                      : row.statusLabel === 'Improved'
                        ? 'border-emerald-200 bg-emerald-50/40'
                        : 'border-slate-200 bg-white'
                  }`}
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h4 className="font-semibold text-slate-900">
                      {row.roomName}{' '}
                      <span className="text-xs font-normal text-slate-500">({row.category})</span>
                    </h4>
                    <span
                      className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        row.statusLabel === 'Deteriorated'
                          ? 'bg-rose-100 text-rose-800'
                          : row.statusLabel === 'Improved'
                            ? 'bg-emerald-100 text-emerald-800'
                            : 'bg-slate-100 text-slate-700'
                      }`}
                    >
                      {row.statusLabel === 'Deteriorated' && (
                        <ArrowDownRight className="h-3.5 w-3.5" />
                      )}
                      {row.statusLabel === 'Improved' && <ArrowUpRight className="h-3.5 w-3.5" />}
                      {row.statusLabel === 'Unchanged' && <Minus className="h-3.5 w-3.5" />}
                      {row.statusLabel}
                    </span>
                  </div>

                  <div className="mt-3 grid grid-cols-1 gap-4 md:grid-cols-2">
                    <div className="rounded-lg border border-slate-200 bg-white p-3 text-xs">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-slate-600">Move-In</span>
                        {row.moveInCondition && (
                          <Badge tone={statusTone(row.moveInCondition)}>
                            {row.moveInCondition}
                          </Badge>
                        )}
                      </div>
                      <p className="mt-1.5 text-slate-600">{row.moveInNotes || 'No notes.'}</p>
                    </div>

                    <div className="rounded-lg border border-slate-200 bg-white p-3 text-xs">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-slate-600">Move-Out</span>
                        {row.moveOutCondition && (
                          <Badge tone={statusTone(row.moveOutCondition)}>
                            {row.moveOutCondition}
                          </Badge>
                        )}
                      </div>
                      <p className="mt-1.5 text-slate-600">{row.moveOutNotes || 'No notes.'}</p>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </Card>

          {/* Evidence Side-by-Side */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <Card>
              <CardHeader title={`Move-In Evidence (${moveInEvidence.length})`} />
              {moveInEvidence.length === 0 ? (
                <p className="text-xs text-slate-500">No Move-In evidence uploaded.</p>
              ) : (
                <div className="grid grid-cols-2 gap-3">
                  {moveInEvidence.map((ev) => (
                    <div key={ev.id} className="overflow-hidden rounded-lg border border-slate-200">
                      <img
                        src={ev.previewDataUrl}
                        alt={ev.description}
                        className="h-28 w-full object-cover"
                      />
                      <div className="p-2 text-[11px]">
                        <p className="font-semibold text-slate-800">{ev.roomName}</p>
                        <p className="truncate text-slate-500">{ev.description}</p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>

            <Card>
              <CardHeader title={`Move-Out Evidence (${moveOutEvidence.length})`} />
              {moveOutEvidence.length === 0 ? (
                <p className="text-xs text-slate-500">No Move-Out evidence uploaded.</p>
              ) : (
                <div className="grid grid-cols-2 gap-3">
                  {moveOutEvidence.map((ev) => (
                    <div key={ev.id} className="overflow-hidden rounded-lg border border-slate-200">
                      <img
                        src={ev.previewDataUrl}
                        alt={ev.description}
                        className="h-28 w-full object-cover"
                      />
                      <div className="p-2 text-[11px]">
                        <p className="font-semibold text-slate-800">{ev.roomName}</p>
                        <p className="truncate text-slate-500">{ev.description}</p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>
          </div>
        </>
      )}
    </div>
  );
}
