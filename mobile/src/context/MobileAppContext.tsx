import AsyncStorage from '@react-native-async-storage/async-storage';
import React, { createContext, useContext, useEffect, useState } from 'react';
import {
  DEMO_USERS,
  INITIAL_AGREEMENTS,
  INITIAL_DEPOSIT_CLAIMS,
  INITIAL_INSPECTIONS,
  INITIAL_MAINTENANCE,
  INITIAL_NOTIFICATIONS,
  INITIAL_PROPERTIES,
  INITIAL_RENTALS,
} from '../data/mockData';
import type { ThemeMode } from '../theme';
import type {
  ConditionRating,
  DepositClaimStatus,
  MobileDepositClaim,
  MobileEvidence,
  MobileInspection,
  MobileMaintenance,
  MobileNotification,
  MobileProperty,
  MobileRental,
  MobileRentalAgreement,
  MobileUser,
  UserRole,
} from '../types';
import {
  createMobileAgreementDraft,
  signMobileAgreement,
  submitMobileAgreement,
} from '../utils/agreementRules';
import { applyManagerClaimStatus, applyTenantClaimResponse } from '../utils/depositRules';
import {
  addCustomChecklistItemToInspection,
  createMobileInspection,
} from '../utils/inspectionRules';
import {
  appendUniqueNotification,
  deleteMobileNotification,
  markAllMobileNotificationsRead,
} from '../utils/notificationRules';
import { isNonEmptyArray, isPlainObject, isValidMobileEmail, sanitizeMobileText } from '../utils/validation';

const STORAGE_KEY = 'rentsafe_mobile_state_v1';

interface MobileStateContextValue {
  user: MobileUser | null;
  theme: ThemeMode;
  setTheme: (mode: ThemeMode) => void;
  toggleTheme: () => void;
  loading: boolean;
  storageError: string | null;
  properties: MobileProperty[];
  rentals: MobileRental[];
  inspections: MobileInspection[];
  evidence: MobileEvidence[];
  maintenance: MobileMaintenance[];
  depositClaims: MobileDepositClaim[];
  agreements: MobileRentalAgreement[];
  notifications: MobileNotification[];
  login: (email: string, password: string) => { success: boolean; message?: string };
  loginDemo: (role: UserRole) => void;
  register: (
    name: string,
    email: string,
    password: string,
    role: UserRole
  ) => { success: boolean; message?: string };
  logout: () => void;
  toggleChecklistItem: (inspectionId: string, itemId: string) => void;
  updateItemCondition: (inspectionId: string, itemId: string, condition: ConditionRating) => void;
  addInspection: (input: {
    title: string;
    type: 'Move-In' | 'Move-Out';
    propertyName: string;
    scheduledDate: string;
  }) => { success: boolean; message?: string };
  addCustomChecklistItem: (
    inspectionId: string,
    label: string,
    condition?: ConditionRating
  ) => { success: boolean; message?: string };
  addEvidence: (item: Omit<MobileEvidence, 'id' | 'uploadedAt'>) => void;
  createMaintenance: (item: Omit<MobileMaintenance, 'id' | 'status' | 'createdAt'>) => void;
  cycleMaintenanceStatus: (id: string) => void;
  respondToDepositClaim: (
    claimId: string,
    decision: 'Approved' | 'Disputed',
    note: string
  ) => { success: boolean; message?: string };
  updateDepositClaimStatus: (
    claimId: string,
    status: Exclude<DepositClaimStatus, 'Proposed'>,
    note?: string
  ) => { success: boolean; message?: string };
  createAgreement: (input: {
    title: string;
    propertyName: string;
    propertyAddress: string;
    unitNumber: string;
    monthlyRent: number;
    securityDeposit: number;
    startDate: string;
    endDate: string;
    paymentDueDay: number;
    terms: string;
  }) => { success: boolean; message?: string };
  submitAgreement: (id: string) => { success: boolean; message?: string };
  signAgreement: (id: string, signatureText: string) => { success: boolean; message?: string };
  markNotificationRead: (id: string) => void;
  markAllNotificationsRead: () => void;
  deleteNotification: (id: string) => void;
}

const MobileAppContext = createContext<MobileStateContextValue | null>(null);

export function MobileAppProvider({ children }: { children: React.ReactNode }) {
  const [loading, setLoading] = useState(true);
  const [storageError, setStorageError] = useState<string | null>(null);
  const [theme, setThemeState] = useState<ThemeMode>('light');
  const [users, setUsers] = useState<MobileUser[]>(DEMO_USERS);
  const [user, setUser] = useState<MobileUser | null>(null);
  const [properties] = useState<MobileProperty[]>(INITIAL_PROPERTIES);
  const [rentals] = useState<MobileRental[]>(INITIAL_RENTALS);
  const [inspections, setInspections] = useState<MobileInspection[]>(INITIAL_INSPECTIONS);
  const [evidence, setEvidence] = useState<MobileEvidence[]>([]);
  const [maintenance, setMaintenance] = useState<MobileMaintenance[]>(INITIAL_MAINTENANCE);
  const [depositClaims, setDepositClaims] = useState<MobileDepositClaim[]>(INITIAL_DEPOSIT_CLAIMS);
  const [agreements, setAgreements] = useState<MobileRentalAgreement[]>(INITIAL_AGREEMENTS);
  const [notifications, setNotifications] = useState<MobileNotification[]>(INITIAL_NOTIFICATIONS);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const raw = await AsyncStorage.getItem(STORAGE_KEY);
        if (!raw || !active) return;
        const parsed: unknown = JSON.parse(raw);
        if (!isPlainObject(parsed)) return;

        if (parsed.theme === 'dark' || parsed.theme === 'light') {
          setThemeState(parsed.theme);
        }
        if (isNonEmptyArray<MobileUser>(parsed.users)) {
          setUsers(parsed.users);
          if (isPlainObject(parsed.user) && typeof parsed.user.id === 'string') {
            const parsedUserId = parsed.user.id;
            const matched = parsed.users.find((u) => u.id === parsedUserId) ?? null;
            setUser(matched || (parsed.user as unknown as MobileUser));
          }
        } else if (isPlainObject(parsed.user) && typeof parsed.user.id === 'string') {
          setUser(parsed.user as unknown as MobileUser);
        }
        if (Array.isArray(parsed.inspections)) {
          setInspections(parsed.inspections as MobileInspection[]);
        }
        if (Array.isArray(parsed.evidence)) {
          setEvidence(parsed.evidence as MobileEvidence[]);
        }
        if (Array.isArray(parsed.maintenance)) {
          setMaintenance(parsed.maintenance as MobileMaintenance[]);
        }
        if (Array.isArray(parsed.depositClaims)) {
          setDepositClaims(parsed.depositClaims as MobileDepositClaim[]);
        }
        if (Array.isArray(parsed.agreements)) {
          setAgreements(parsed.agreements as MobileRentalAgreement[]);
        }
        if (Array.isArray(parsed.notifications)) {
          setNotifications(parsed.notifications as MobileNotification[]);
        }
      } catch {
        if (active) setStorageError('Unable to restore saved local demo data.');
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (loading) return;
    AsyncStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({
        user,
        theme,
        users,
        inspections,
        evidence,
        maintenance,
        depositClaims,
        agreements,
        notifications,
      })
    )
      .then(() => setStorageError(null))
      .catch(() => setStorageError('Unable to save local demo changes.'));
  }, [loading, user, theme, users, inspections, evidence, maintenance, depositClaims, agreements, notifications]);

  const setTheme = (mode: ThemeMode) => setThemeState(mode);
  const toggleTheme = () => setThemeState((prev) => (prev === 'dark' ? 'light' : 'dark'));

  const login = (email: string, password: string) => {
    if (!isValidMobileEmail(email) || !password) {
      return { success: false, message: 'Enter a valid email and password.' };
    }
    const found = users.find(
      (u) => u.email.toLowerCase() === email.trim().toLowerCase() && u.password === password
    );
    if (!found) return { success: false, message: 'Invalid demo credentials.' };
    setUser(found);
    return { success: true };
  };

  const loginDemo = (role: UserRole) => {
    const found = users.find((u) => u.role === role);
    if (found) setUser(found);
  };

  const register = (name: string, email: string, password: string, role: UserRole) => {
    const cleanName = sanitizeMobileText(name, 100);
    if (!cleanName) return { success: false, message: 'Full name is required.' };
    if (!isValidMobileEmail(email)) return { success: false, message: 'Enter a valid email.' };
    if (password.length < 6) {
      return { success: false, message: 'Password must be at least 6 characters.' };
    }
    const normalized = email.trim().toLowerCase();
    if (users.some((u) => u.email.toLowerCase() === normalized)) {
      return { success: false, message: 'Email already registered locally.' };
    }
    // Disallow self-registering as admin on mobile demo
    const safeRole: UserRole = role === 'owner' || role === 'manager' ? role : 'tenant';
    const newUser: MobileUser = {
      id: `usr-${Date.now()}`,
      name: cleanName,
      email: normalized,
      password,
      role: safeRole,
      phone: '(202) 555-0173',
    };
    setUsers((prev) => [...prev, newUser]);
    setUser(newUser);
    return { success: true };
  };

  const logout = () => setUser(null);

  const toggleChecklistItem = (inspectionId: string, itemId: string) => {
    setInspections((prev) =>
      prev.map((insp) =>
        insp.id === inspectionId
          ? {
              ...insp,
              items: insp.items.map((it) =>
                it.id === itemId ? { ...it, completed: !it.completed } : it
              ),
            }
          : insp
      )
    );
  };

  const updateItemCondition = (
    inspectionId: string,
    itemId: string,
    condition: ConditionRating
  ) => {
    setInspections((prev) =>
      prev.map((insp) =>
        insp.id === inspectionId
          ? {
              ...insp,
              items: insp.items.map((it) => (it.id === itemId ? { ...it, condition } : it)),
            }
          : insp
      )
    );
  };

  const addInspection = (input: {
    title: string;
    type: 'Move-In' | 'Move-Out';
    propertyName: string;
    scheduledDate: string;
  }) => {
    const res = createMobileInspection(input);
    if (!res.success || !res.inspection) return { success: false, message: res.message };
    setInspections((prev) => [res.inspection!, ...prev]);
    setNotifications((prev) =>
      appendUniqueNotification(prev, {
        title: `${res.inspection!.type} Inspection Created`,
        message: `${res.inspection!.title} scheduled for ${res.inspection!.scheduledDate}.`,
        category: 'inspection',
        targetTab: 'Inspections',
        entityId: res.inspection!.id,
      })
    );
    return { success: true, message: 'Inspection created.' };
  };

  const addCustomChecklistItem = (
    inspectionId: string,
    label: string,
    condition: ConditionRating = 'Good'
  ) => {
    const target = inspections.find((i) => i.id === inspectionId);
    if (!target) return { success: false, message: 'Inspection not found.' };
    const res = addCustomChecklistItemToInspection(target, label, condition);
    if (!res.success || !res.updated) return { success: false, message: res.message };
    setInspections((prev) => prev.map((i) => (i.id === inspectionId ? res.updated! : i)));
    return { success: true, message: 'Checklist item added.' };
  };

  const addEvidence = (item: Omit<MobileEvidence, 'id' | 'uploadedAt'>) => {
    const cleanDesc = sanitizeMobileText(item.description, 300);
    if (!item.uri || !cleanDesc) return;
    const newEv: MobileEvidence = {
      ...item,
      roomName: sanitizeMobileText(item.roomName, 80) || 'General',
      description: cleanDesc,
      id: `ev-${Date.now()}`,
      uploadedAt: new Date().toLocaleDateString(),
    };
    setEvidence((prev) => [newEv, ...prev]);
    setNotifications((prev) =>
      appendUniqueNotification(prev, {
        title: 'New Evidence Uploaded',
        message: `${newEv.roomName}: ${newEv.description}`,
        category: 'evidence',
        targetTab: 'Inspections',
        entityId: newEv.id,
      })
    );
  };

  const createMaintenance = (item: Omit<MobileMaintenance, 'id' | 'status' | 'createdAt'>) => {
    const cleanTitle = sanitizeMobileText(item.title, 120);
    if (!cleanTitle) return;
    const newReq: MobileMaintenance = {
      ...item,
      title: cleanTitle,
      roomName: sanitizeMobileText(item.roomName, 80) || 'General',
      id: `m-${Date.now()}`,
      status: 'Pending',
      createdAt: new Date().toISOString().slice(0, 10),
    };
    setMaintenance((prev) => [newReq, ...prev]);
    setNotifications((prev) =>
      appendUniqueNotification(prev, {
        title: 'Maintenance Request Created',
        message: `${newReq.title} at ${newReq.propertyName}`,
        category: 'maintenance',
        targetTab: 'Maintenance',
        entityId: newReq.id,
        createdAt: newReq.createdAt,
      })
    );
  };

  const cycleMaintenanceStatus = (id: string) => {
    if (!user || user.role === 'tenant') return;
    const order: MobileMaintenance['status'][] = ['Pending', 'In Progress', 'Completed'];
    let updatedItem: MobileMaintenance | null = null;
    setMaintenance((prev) =>
      prev.map((m) => {
        if (m.id !== id) return m;
        const nextStatus = order[(order.indexOf(m.status) + 1) % order.length];
        updatedItem = { ...m, status: nextStatus };
        return updatedItem;
      })
    );
    if (updatedItem) {
      const target = updatedItem as MobileMaintenance;
      setNotifications((prev) =>
        appendUniqueNotification(prev, {
          title: 'Maintenance Status Updated',
          message: `"${target.title}" is now ${target.status}.`,
          category: 'maintenance',
          targetTab: 'Maintenance',
          entityId: target.id,
        })
      );
    }
  };

  const respondToDepositClaim = (
    claimId: string,
    decision: 'Approved' | 'Disputed',
    note: string
  ) => {
    if (!user) return { success: false, message: 'Sign in required.' };
    const target = depositClaims.find((c) => c.id === claimId);
    if (!target) return { success: false, message: 'Deposit claim not found.' };
    const res = applyTenantClaimResponse(target, user, decision, note);
    if (!res.success || !res.updated) return { success: false, message: res.message };
    setDepositClaims((prev) => prev.map((c) => (c.id === claimId ? res.updated! : c)));
    setNotifications((prev) =>
      appendUniqueNotification(prev, {
        title: `Deposit Claim ${decision}`,
        message: `${user.name} marked "${target.title}" as ${decision}.`,
        category: 'deposit',
        targetTab: 'Deposits',
        entityId: target.id,
        createdAt: res.updated!.updatedAt,
      })
    );
    return { success: true, message: `Claim marked as ${decision}.` };
  };

  const updateDepositClaimStatus = (
    claimId: string,
    status: Exclude<DepositClaimStatus, 'Proposed'>,
    note?: string
  ) => {
    if (!user) return { success: false, message: 'Sign in required.' };
    const target = depositClaims.find((c) => c.id === claimId);
    if (!target) return { success: false, message: 'Deposit claim not found.' };
    const res = applyManagerClaimStatus(target, user, status, note);
    if (!res.success || !res.updated) return { success: false, message: res.message };
    setDepositClaims((prev) => prev.map((c) => (c.id === claimId ? res.updated! : c)));
    setNotifications((prev) =>
      appendUniqueNotification(prev, {
        title: `Deposit Claim ${status}`,
        message: `"${target.title}" (${target.propertyName}) is now ${status}.`,
        category: 'deposit',
        targetTab: 'Deposits',
        entityId: target.id,
        createdAt: res.updated!.updatedAt,
      })
    );
    return { success: true, message: `Claim marked as ${status}.` };
  };

  const createAgreement = (input: {
    title: string;
    propertyName: string;
    propertyAddress: string;
    unitNumber: string;
    monthlyRent: number;
    securityDeposit: number;
    startDate: string;
    endDate: string;
    paymentDueDay: number;
    terms: string;
  }) => {
    if (!user) return { success: false, message: 'Sign in required.' };
    const defaultTenant = users.find((u) => u.role === 'tenant') || DEMO_USERS[0];
    const defaultOwner = users.find((u) => u.role === 'owner') || DEMO_USERS[1];
    const res = createMobileAgreementDraft(
      {
        ...input,
        tenantId: defaultTenant.id,
        tenantName: defaultTenant.name,
        ownerId: defaultOwner.id,
        ownerName: defaultOwner.name,
      },
      user
    );
    if (!res.success || !res.agreement) return { success: false, message: res.message };
    setAgreements((prev) => [res.agreement!, ...prev]);
    return { success: true, message: 'Draft agreement created.' };
  };

  const submitAgreement = (id: string) => {
    if (!user) return { success: false, message: 'Sign in required.' };
    const target = agreements.find((a) => a.id === id);
    if (!target) return { success: false, message: 'Agreement not found.' };
    const res = submitMobileAgreement(target, user);
    if (!res.success || !res.updated) return { success: false, message: res.message };
    setAgreements((prev) => prev.map((a) => (a.id === id ? res.updated! : a)));
    return { success: true, message: 'Agreement submitted for signature.' };
  };

  const signAgreement = (id: string, signatureText: string) => {
    if (!user) return { success: false, message: 'Sign in required.' };
    const target = agreements.find((a) => a.id === id);
    if (!target) return { success: false, message: 'Agreement not found.' };
    const res = signMobileAgreement(target, user, signatureText);
    if (!res.success || !res.updated) return { success: false, message: res.message };
    setAgreements((prev) => prev.map((a) => (a.id === id ? res.updated! : a)));
    return {
      success: true,
      message:
        res.updated.status === 'Signed'
          ? 'Agreement fully signed (demo record).'
          : 'Demo signature recorded.',
    };
  };

  const markNotificationRead = (id: string) => {
    setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
  };

  const markAllNotificationsRead = () => {
    setNotifications((prev) => markAllMobileNotificationsRead(prev));
  };

  const deleteNotification = (id: string) => {
    setNotifications((prev) => deleteMobileNotification(prev, id));
  };

  return (
    <MobileAppContext.Provider
      value={{
        user,
        theme,
        setTheme,
        toggleTheme,
        loading,
        storageError,
        properties,
        rentals,
        inspections,
        evidence,
        maintenance,
        depositClaims,
        agreements,
        notifications,
        login,
        loginDemo,
        register,
        logout,
        toggleChecklistItem,
        updateItemCondition,
        addInspection,
        addCustomChecklistItem,
        addEvidence,
        createMaintenance,
        cycleMaintenanceStatus,
        respondToDepositClaim,
        updateDepositClaimStatus,
        createAgreement,
        submitAgreement,
        signAgreement,
        markNotificationRead,
        markAllNotificationsRead,
        deleteNotification,
      }}
    >
      {children}
    </MobileAppContext.Provider>
  );
}

export function useMobileApp() {
  const ctx = useContext(MobileAppContext);
  if (!ctx) throw new Error('useMobileApp must be used inside MobileAppProvider');
  return ctx;
}
