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

export interface MobileNotification {
  id: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}
