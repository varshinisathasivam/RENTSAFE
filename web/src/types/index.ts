export type UserRole = 'tenant' | 'owner' | 'manager' | 'admin';

export interface NotificationPreferences {
  inspectionReminders: boolean;
  maintenanceUpdates: boolean;
  rentalAlerts: boolean;
  acknowledgementAlerts: boolean;
}

export interface PrivacySettings {
  sharePhoneWithCounterparty: boolean;
  stripExifWarningAcknowledged: boolean;
  activityVisibility: 'team' | 'private';
}

export interface User {
  id: string;
  name: string;
  email: string;
  password: string; // Demo only - never use plaintext passwords in production
  role: UserRole;
  phoneCountryCode?: string;
  phoneCallingCode?: string;
  phone: string;
  avatarUrl?: string;
  bio?: string;
  createdAt: string;
  notificationPreferences: NotificationPreferences;
  privacySettings: PrivacySettings;
}

export type PropertyStatus = 'Available' | 'Occupied' | 'Maintenance' | 'Inactive';

export interface Property {
  id: string;
  name: string;
  address: string;
  city: string;
  state: string;
  postalCode: string;
  type: 'Apartment' | 'House' | 'Condo' | 'Townhouse' | 'Studio';
  rooms: number;
  totalUnits: number;
  availableUnits: number;
  status: PropertyStatus;
  description: string;
  imageUrl: string;
  ownerId: string;
  managerId: string;
  monthlyRentDefault: number;
  createdAt: string;
}

export type RentalStatus = 'Active' | 'Pending' | 'Ending Soon' | 'Ended';

export interface Rental {
  id: string;
  propertyId: string;
  propertyName: string;
  unitNumber: string;
  tenantId: string;
  tenantName: string;
  ownerId: string;
  managerId: string;
  startDate: string;
  endDate: string;
  monthlyRent: number;
  securityDeposit: number;
  status: RentalStatus;
  notes?: string;
  createdAt: string;
}

export type RoomCategory =
  | 'Living Room'
  | 'Bedroom'
  | 'Kitchen'
  | 'Bathroom'
  | 'Balcony'
  | 'Other Areas';

export type ConditionRating = 'Excellent' | 'Good' | 'Fair' | 'Damaged';

export interface ChecklistItem {
  id: string;
  label: string;
  condition: ConditionRating;
  notes: string;
  completed: boolean;
}

export interface InspectionRoom {
  id: string;
  category: RoomCategory;
  name: string;
  condition: ConditionRating;
  notes: string;
  items: ChecklistItem[];
}

export type InspectionType = 'Move-In' | 'Move-Out';

export type InspectionStatus =
  | 'Draft'
  | 'In Progress'
  | 'Submitted'
  | 'Acknowledged'
  | 'Changes Requested';

export type AcknowledgementStatus = 'Pending' | 'Accepted' | 'Changes Requested';

export interface AcknowledgementRecord {
  status: AcknowledgementStatus;
  byUserId?: string;
  byUserName?: string;
  byRole?: UserRole;
  comment: string;
  date?: string;
  isDemoRecord: true;
}

export interface Inspection {
  id: string;
  title: string;
  type: InspectionType;
  propertyId: string;
  propertyName: string;
  rentalId: string;
  agreementId?: string;
  agreementTitle?: string;
  unitNumber: string;
  inspectorId: string;
  inspectorName: string;
  scheduledDate: string;
  submittedDate?: string;
  status: InspectionStatus;
  overallNotes: string;
  rooms: InspectionRoom[];
  tenantAck: AcknowledgementRecord;
  ownerAck: AcknowledgementRecord;
  createdAt: string;
  updatedAt: string;
}

export interface EvidenceItem {
  id: string;
  propertyId: string;
  propertyName: string;
  inspectionId: string;
  inspectionTitle: string;
  roomId: string;
  roomName: string;
  roomCategory: RoomCategory;
  description: string;
  fileName: string;
  fileSize: number;
  mimeType: string;
  /** Original image data URL preserved untouched */
  originalDataUrl: string;
  /** Separate preview copy (e.g. thumbnail or display copy) */
  previewDataUrl: string;
  uploadedById: string;
  uploadedByName: string;
  uploadedAt: string;
  isOriginalPreserved: true;
}

export type MaintenancePriority = 'Low' | 'Medium' | 'High' | 'Urgent';
export type MaintenanceStatus = 'Pending' | 'In Progress' | 'Completed' | 'Rejected';

export interface MaintenanceComment {
  id: string;
  authorId: string;
  authorName: string;
  authorRole: UserRole;
  text: string;
  createdAt: string;
}

export interface MaintenanceRequest {
  id: string;
  propertyId: string;
  propertyName: string;
  roomName: string;
  title: string;
  description: string;
  priority: MaintenancePriority;
  status: MaintenanceStatus;
  imageUrl?: string;
  requestedById: string;
  requestedByName: string;
  assignedManagerId?: string;
  assignedManagerName?: string;
  comments: MaintenanceComment[];
  createdAt: string;
  updatedAt: string;
}

export type NotificationType =
  | 'rental'
  | 'inspection'
  | 'acknowledgement'
  | 'evidence'
  | 'maintenance'
  | 'deposit'
  | 'settlement'
  | 'agreement'
  | 'system';

export interface AppNotification {
  id: string;
  targetRoles: UserRole[];
  targetUserId?: string;
  type: NotificationType;
  title: string;
  message: string;
  link?: string;
  entityId?: string;
  read: boolean;
  createdAt: string;
}

export type DepositClaimStatus = 'Proposed' | 'Disputed' | 'Approved' | 'Rejected' | 'Settled';

export interface DepositClaimEvent {
  id: string;
  action: string;
  actorName: string;
  actorRole: UserRole;
  note?: string;
  timestamp: string;
}

export interface DepositClaim {
  id: string;
  rentalId: string;
  propertyId: string;
  propertyName: string;
  unitNumber: string;
  tenantId: string;
  tenantName: string;
  roomCategory: RoomCategory;
  title: string;
  description: string;
  amount: number;
  status: DepositClaimStatus;
  evidenceIds: string[];
  inspectionId?: string;
  tenantResponse?: string;
  createdById: string;
  createdByName: string;
  history: DepositClaimEvent[];
  createdAt: string;
  updatedAt: string;
}

export type AgreementStatus = 'Draft' | 'Pending Signature' | 'Signed' | 'Expired';

export interface AgreementClause {
  id: string;
  title: string;
  content: string;
}

export interface AgreementSignature {
  signedById: string;
  signedByName: string;
  role: 'tenant' | 'owner';
  signatureDataUrl: string;
  signedAt: string;
  isDemoRecord: true;
}

export interface RentalAgreement {
  id: string;
  title: string;
  templateName: string;
  propertyId: string;
  propertyName: string;
  propertyAddress: string;
  unitNumber: string;
  tenantId: string;
  tenantName: string;
  ownerId: string;
  ownerName: string;
  monthlyRent: number;
  securityDeposit: number;
  startDate: string;
  endDate: string;
  paymentDueDay: number;
  additionalTerms: string;
  clauses: AgreementClause[];
  status: AgreementStatus;
  tenantSignature?: AgreementSignature;
  ownerSignature?: AgreementSignature;
  createdById: string;
  createdByName: string;
  createdAt: string;
  updatedAt: string;
}

export type DeductionCategory =
  | 'Property Damage'
  | 'Cleaning'
  | 'Maintenance'
  | 'Unpaid Rent'
  | 'Utility Bills'
  | 'Other';

export type DeductionStatus =
  | 'Pending Review'
  | 'Accepted'
  | 'Disputed'
  | 'Owner Responded'
  | 'Resolved';

export type SettlementStatus =
  | 'Draft'
  | 'Pending Tenant Review'
  | 'In Dispute'
  | 'Finalized';

export interface SettlementHistoryEvent {
  id: string;
  action: string;
  actorName: string;
  actorRole: UserRole;
  note?: string;
  timestamp: string;
}

export interface SettlementDeduction {
  id: string;
  title: string;
  category: DeductionCategory;
  description: string;
  amount: number;
  evidenceDataUrl?: string;
  status: DeductionStatus;
  disputeReason?: string;
  tenantEvidenceDataUrl?: string;
  ownerResponse?: string;
  resolvedOutcome?: 'accepted_dispute' | 'rejected_dispute';
  history: SettlementHistoryEvent[];
}

export interface DepositSettlement {
  id: string;
  propertyId: string;
  propertyName: string;
  unitNumber: string;
  agreementId?: string;
  agreementTitle?: string;
  tenantId: string;
  tenantName: string;
  ownerId: string;
  ownerName: string;
  securityDeposit: number;
  moveOutDate: string;
  notes: string;
  deductions: SettlementDeduction[];
  status: SettlementStatus;
  history: SettlementHistoryEvent[];
  createdAt: string;
  updatedAt: string;
}

export interface ActivityLog {
  id: string;
  action: string;
  entityType:
    | 'property'
    | 'rental'
    | 'inspection'
    | 'evidence'
    | 'maintenance'
    | 'deposit'
    | 'settlement'
    | 'agreement'
    | 'auth';
  entityId: string;
  actorName: string;
  actorRole: UserRole;
  timestamp: string;
}

export interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
}
