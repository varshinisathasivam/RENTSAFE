export type UserRole = 'tenant' | 'owner' | 'manager' | 'admin';

export interface MobileUser {
  id: string;
  name: string;
  email: string;
  password: string;
  role: UserRole;
  phone: string;
}

export interface MobileProperty {
  id: string;
  name: string;
  address: string;
  city: string;
  rooms: number;
  availableUnits: number;
  totalUnits: number;
  status: 'Available' | 'Occupied' | 'Maintenance';
  monthlyRent: number;
}

export interface MobileRental {
  id: string;
  propertyName: string;
  unitNumber: string;
  tenantId?: string;
  tenantName: string;
  startDate: string;
  endDate: string;
  monthlyRent: number;
  securityDeposit: number;
  status: 'Active' | 'Ending Soon' | 'Ended';
}

export type ConditionRating = 'Excellent' | 'Good' | 'Fair' | 'Damaged';

export interface MobileChecklistItem {
  id: string;
  label: string;
  condition: ConditionRating;
  completed: boolean;
}

export interface MobileInspection {
  id: string;
  title: string;
  type: 'Move-In' | 'Move-Out';
  propertyName: string;
  scheduledDate: string;
  status: 'In Progress' | 'Submitted' | 'Acknowledged';
  items: MobileChecklistItem[];
}

export interface MobileEvidence {
  id: string;
  inspectionTitle: string;
  roomName: string;
  description: string;
  uri: string;
  uploadedAt: string;
}

export interface MobileMaintenance {
  id: string;
  propertyName: string;
  roomName: string;
  title: string;
  priority: 'Low' | 'Medium' | 'High' | 'Urgent';
  status: 'Pending' | 'In Progress' | 'Completed';
  createdAt: string;
}

export type MobileNotificationCategory =
  | 'deposit'
  | 'inspection'
  | 'evidence'
  | 'maintenance'
  | 'system';

export interface MobileNotification {
  id: string;
  title: string;
  message: string;
  category?: MobileNotificationCategory;
  targetTab?: string;
  entityId?: string;
  read: boolean;
  createdAt: string;
}

export type DepositClaimStatus = 'Proposed' | 'Disputed' | 'Approved' | 'Rejected' | 'Settled';

export interface MobileDepositClaimEvent {
  id: string;
  action: string;
  actorName: string;
  actorRole: UserRole;
  note?: string;
  timestamp: string;
}

export interface MobileDepositClaim {
  id: string;
  rentalId: string;
  propertyName: string;
  unitNumber: string;
  tenantId: string;
  tenantName: string;
  roomName: string;
  title: string;
  description: string;
  amount: number;
  status: DepositClaimStatus;
  inspectionTitle?: string;
  evidenceRefs: string[];
  tenantResponse?: string;
  history: MobileDepositClaimEvent[];
  createdAt: string;
  updatedAt: string;
}

export interface MobileDepositSummary {
  totalSecurityDeposits: number;
  activeClaimed: number;
  disputedAmount: number;
  refundableBalance: number;
  deductionPct: number;
}

export type MobileAgreementStatus = 'Draft' | 'Pending Signature' | 'Signed' | 'Expired';

export interface MobileAgreementSignature {
  signedById: string;
  signedByName: string;
  role: 'tenant' | 'owner';
  signatureText: string;
  signedAt: string;
  isDemoRecord: true;
}

export interface MobileRentalAgreement {
  id: string;
  title: string;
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
  terms: string;
  status: MobileAgreementStatus;
  tenantSignature?: MobileAgreementSignature;
  ownerSignature?: MobileAgreementSignature;
  createdAt: string;
  updatedAt: string;
}

export type MobileDeductionCategory =
  | 'Property Damage'
  | 'Cleaning'
  | 'Maintenance'
  | 'Unpaid Rent'
  | 'Utility Bills'
  | 'Other';

export type MobileDeductionStatus =
  | 'Pending Review'
  | 'Accepted'
  | 'Disputed'
  | 'Owner Responded'
  | 'Resolved';

export type MobileSettlementStatus =
  | 'Draft'
  | 'Pending Tenant Review'
  | 'In Dispute'
  | 'Resolved'
  | 'Finalized';

export interface MobileSettlementHistoryEvent {
  id: string;
  action: string;
  actorName: string;
  actorRole: UserRole;
  note?: string;
  timestamp: string;
}

export interface MobileSettlementDeduction {
  id: string;
  title: string;
  category: MobileDeductionCategory;
  description: string;
  amount: number;
  evidenceUri?: string;
  status: MobileDeductionStatus;
  disputeReason?: string;
  disputeEvidenceUri?: string;
  ownerResponse?: string;
  ownerAcceptedDispute?: boolean;
}

export interface MobileDepositSettlement {
  id: string;
  propertyName: string;
  unitNumber: string;
  rentalId: string;
  tenantId: string;
  tenantName: string;
  ownerId: string;
  ownerName: string;
  securityDeposit: number;
  moveOutDate: string;
  notes?: string;
  deductions: MobileSettlementDeduction[];
  status: MobileSettlementStatus;
  history: MobileSettlementHistoryEvent[];
  createdAt: string;
  updatedAt: string;
}
