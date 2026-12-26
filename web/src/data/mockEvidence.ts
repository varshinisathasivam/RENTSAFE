import type { EvidenceItem } from '../types';
import { createLocalPlaceholderImage } from '../utils/formatters';

const livingImg = createLocalPlaceholderImage(
  'Living Room Baseline',
  'Oakwood Unit 4B • Move-In Photo',
  '#1d4ed8'
);
const kitchenImg = createLocalPlaceholderImage(
  'Kitchen Counter & Appliances',
  'Oakwood Unit 4B • Move-In Photo',
  '#0284c7'
);
const moveOutKitchenImg = createLocalPlaceholderImage(
  'Kitchen Move-Out Check',
  'Oakwood Unit 4B • Loose Hinge Noted',
  '#d97706'
);

export const MOCK_EVIDENCE: EvidenceItem[] = [
  {
    id: 'ev-1',
    propertyId: 'prop-1',
    propertyName: 'Oakwood Residences',
    inspectionId: 'insp-1',
    inspectionTitle: 'Oakwood Unit 4B — Move-In Inspection',
    roomId: 'room-101',
    roomName: 'Main Living Area',
    roomCategory: 'Living Room',
    description: 'Hardwood floor and south-facing window wall at move-in.',
    fileName: 'oakwood-4b-living-movein.svg',
    fileSize: 18420,
    mimeType: 'image/svg+xml',
    originalDataUrl: livingImg,
    previewDataUrl: livingImg,
    uploadedById: 'usr-manager-1',
    uploadedByName: 'Elena Rostova',
    uploadedAt: '2026-02-01T14:10:00Z',
    isOriginalPreserved: true,
  },
  {
    id: 'ev-2',
    propertyId: 'prop-1',
    propertyName: 'Oakwood Residences',
    inspectionId: 'insp-1',
    inspectionTitle: 'Oakwood Unit 4B — Move-In Inspection',
    roomId: 'room-102',
    roomName: 'Open Kitchen',
    roomCategory: 'Kitchen',
    description: 'Kitchen cabinets, stove, and sink baseline condition.',
    fileName: 'oakwood-4b-kitchen-movein.svg',
    fileSize: 19200,
    mimeType: 'image/svg+xml',
    originalDataUrl: kitchenImg,
    previewDataUrl: kitchenImg,
    uploadedById: 'usr-manager-1',
    uploadedByName: 'Elena Rostova',
    uploadedAt: '2026-02-01T14:18:00Z',
    isOriginalPreserved: true,
  },
  {
    id: 'ev-3',
    propertyId: 'prop-1',
    propertyName: 'Oakwood Residences',
    inspectionId: 'insp-2',
    inspectionTitle: 'Oakwood Unit 4B — Pre-Move-Out Inspection',
    roomId: 'room-202',
    roomName: 'Open Kitchen',
    roomCategory: 'Kitchen',
    description: 'Lower left cabinet hinge slightly loose during pre-move-out walkthrough.',
    fileName: 'oakwood-4b-kitchen-moveout.svg',
    fileSize: 20150,
    mimeType: 'image/svg+xml',
    originalDataUrl: moveOutKitchenImg,
    previewDataUrl: moveOutKitchenImg,
    uploadedById: 'usr-manager-1',
    uploadedByName: 'Elena Rostova',
    uploadedAt: '2026-12-20T15:45:00Z',
    isOriginalPreserved: true,
  },
];
