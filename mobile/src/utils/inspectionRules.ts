import type { ConditionRating, MobileInspection } from '../types';
import { sanitizeMobileText } from './validation';

export interface MobileInspectionSummary {
  total: number;
  moveIn: number;
  moveOut: number;
  acknowledged: number;
  inProgress: number;
  completedItems: number;
  totalItems: number;
}

export function calculateMobileInspectionSummary(
  inspections: MobileInspection[]
): MobileInspectionSummary {
  return inspections.reduce<MobileInspectionSummary>(
    (acc, insp) => {
      acc.total += 1;
      if (insp.type === 'Move-In') acc.moveIn += 1;
      else acc.moveOut += 1;
      if (insp.status === 'Acknowledged') acc.acknowledged += 1;
      else acc.inProgress += 1;
      acc.totalItems += insp.items.length;
      acc.completedItems += insp.items.filter((i) => i.completed).length;
      return acc;
    },
    {
      total: 0,
      moveIn: 0,
      moveOut: 0,
      acknowledged: 0,
      inProgress: 0,
      completedItems: 0,
      totalItems: 0,
    }
  );
}

export function createMobileInspection(input: {
  title: string;
  type: 'Move-In' | 'Move-Out';
  propertyName: string;
  scheduledDate: string;
}): { success: boolean; inspection?: MobileInspection; message?: string } {
  const title = sanitizeMobileText(input.title, 120);
  if (!title) return { success: false, message: 'Inspection title is required.' };
  const propertyName = sanitizeMobileText(input.propertyName, 100);
  if (!propertyName) return { success: false, message: 'Property name is required.' };

  return {
    success: true,
    inspection: {
      id: `insp-${Date.now()}`,
      title,
      type: input.type,
      propertyName,
      scheduledDate: input.scheduledDate || new Date().toISOString().slice(0, 10),
      status: 'In Progress',
      items: [
        { id: `c-${Date.now()}-1`, label: 'Living Room Walls & Paint', condition: 'Good', completed: false },
        { id: `c-${Date.now()}-2`, label: 'Kitchen Appliances & Counters', condition: 'Good', completed: false },
        { id: `c-${Date.now()}-3`, label: 'Bathroom Plumbing & Tiles', condition: 'Good', completed: false },
      ],
    },
  };
}

export function addCustomChecklistItemToInspection(
  inspection: MobileInspection,
  label: string,
  condition: ConditionRating = 'Good'
): { success: boolean; updated?: MobileInspection; message?: string } {
  const cleanLabel = sanitizeMobileText(label, 120);
  if (!cleanLabel) return { success: false, message: 'Checklist item label is required.' };

  return {
    success: true,
    updated: {
      ...inspection,
      items: [
        ...inspection.items,
        {
          id: `c-${Date.now()}`,
          label: cleanLabel,
          condition,
          completed: false,
        },
      ],
    },
  };
}
