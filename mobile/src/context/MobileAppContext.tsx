import AsyncStorage from '@react-native-async-storage/async-storage';
import React, { createContext, useContext, useEffect, useState } from 'react';
import {
  DEMO_USERS,
  INITIAL_INSPECTIONS,
  INITIAL_MAINTENANCE,
  INITIAL_NOTIFICATIONS,
  INITIAL_PROPERTIES,
  INITIAL_RENTALS,
} from '../data/mockData';
import type {
  ConditionRating,
  MobileEvidence,
  MobileInspection,
  MobileMaintenance,
  MobileNotification,
  MobileProperty,
  MobileRental,
  MobileUser,
  UserRole,
} from '../types';
import type { ThemeMode } from '../theme';

const STORAGE_KEY = 'rentsafe_mobile_state_v1';

interface MobileStateContextValue {
  user: MobileUser | null;
  theme: ThemeMode;
  setTheme: (mode: ThemeMode) => void;
  toggleTheme: () => void;
  loading: boolean;
  properties: MobileProperty[];
  rentals: MobileRental[];
  inspections: MobileInspection[];
  evidence: MobileEvidence[];
  maintenance: MobileMaintenance[];
  notifications: MobileNotification[];
  login: (email: string, password: string) => { success: boolean; message?: string };
  loginDemo: (role: UserRole) => void;
  register: (name: string, email: string, password: string, role: UserRole) => { success: boolean; message?: string };
  logout: () => void;
  toggleChecklistItem: (inspectionId: string, itemId: string) => void;
  updateItemCondition: (inspectionId: string, itemId: string, condition: ConditionRating) => void;
  addEvidence: (item: Omit<MobileEvidence, 'id' | 'uploadedAt'>) => void;
  createMaintenance: (item: Omit<MobileMaintenance, 'id' | 'status' | 'createdAt'>) => void;
  cycleMaintenanceStatus: (id: string) => void;
  markNotificationRead: (id: string) => void;
}

const MobileAppContext = createContext<MobileStateContextValue | null>(null);

export function MobileAppProvider({ children }: { children: React.ReactNode }) {
  const [loading, setLoading] = useState(true);
  const [theme, setThemeState] = useState<ThemeMode>('light');
  const [users, setUsers] = useState<MobileUser[]>(DEMO_USERS);
  const [user, setUser] = useState<MobileUser | null>(null);
  const [properties] = useState<MobileProperty[]>(INITIAL_PROPERTIES);
  const [rentals] = useState<MobileRental[]>(INITIAL_RENTALS);
  const [inspections, setInspections] = useState<MobileInspection[]>(INITIAL_INSPECTIONS);
  const [evidence, setEvidence] = useState<MobileEvidence[]>([]);
  const [maintenance, setMaintenance] = useState<MobileMaintenance[]>(INITIAL_MAINTENANCE);
  const [notifications, setNotifications] = useState<MobileNotification[]>(INITIAL_NOTIFICATIONS);

  useEffect(() => {
    (async () => {
      try {
        const raw = await AsyncStorage.getItem(STORAGE_KEY);
        if (raw) {
          const parsed = JSON.parse(raw);
          if (parsed.user) setUser(parsed.user);
          if (parsed.theme === 'dark' || parsed.theme === 'light') setThemeState(parsed.theme);
          if (parsed.users) setUsers(parsed.users);
          if (parsed.inspections) setInspections(parsed.inspections);
          if (parsed.evidence) setEvidence(parsed.evidence);
          if (parsed.maintenance) setMaintenance(parsed.maintenance);
          if (parsed.notifications) setNotifications(parsed.notifications);
        }
      } catch {
        // ignore storage read errors in demo
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  useEffect(() => {
    if (loading) return;
    AsyncStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({ user, theme, users, inspections, evidence, maintenance, notifications })
    ).catch(() => {});
  }, [loading, user, theme, users, inspections, evidence, maintenance, notifications]);

  const setTheme = (mode: ThemeMode) => setThemeState(mode);
  const toggleTheme = () => setThemeState((prev) => (prev === 'dark' ? 'light' : 'dark'));

  const login = (email: string, password: string) => {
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
    const normalized = email.trim().toLowerCase();
    if (users.some((u) => u.email.toLowerCase() === normalized)) {
      return { success: false, message: 'Email already registered locally.' };
    }
    const newUser: MobileUser = {
      id: `usr-${Date.now()}`,
      name: name.trim(),
      email: normalized,
      password,
      role,
      phone: '(555) 000-0000',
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

  const addEvidence = (item: Omit<MobileEvidence, 'id' | 'uploadedAt'>) => {
    const newEv: MobileEvidence = {
      ...item,
      id: `ev-${Date.now()}`,
      uploadedAt: new Date().toLocaleDateString(),
    };
    setEvidence((prev) => [newEv, ...prev]);
  };

  const createMaintenance = (item: Omit<MobileMaintenance, 'id' | 'status' | 'createdAt'>) => {
    const newReq: MobileMaintenance = {
      ...item,
      id: `m-${Date.now()}`,
      status: 'Pending',
      createdAt: new Date().toISOString().slice(0, 10),
    };
    setMaintenance((prev) => [newReq, ...prev]);
    setNotifications((prev) => [
      {
        id: `n-${Date.now()}`,
        title: 'Maintenance Request Created',
        message: `${newReq.title} at ${newReq.propertyName}`,
        read: false,
        createdAt: newReq.createdAt,
      },
      ...prev,
    ]);
  };

  const cycleMaintenanceStatus = (id: string) => {
    const order: MobileMaintenance['status'][] = ['Pending', 'In Progress', 'Completed'];
    setMaintenance((prev) =>
      prev.map((m) => {
        if (m.id !== id) return m;
        const nextStatus = order[(order.indexOf(m.status) + 1) % order.length];
        return { ...m, status: nextStatus };
      })
    );
  };

  const markNotificationRead = (id: string) => {
    setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
  };

  return (
    <MobileAppContext.Provider
      value={{
        user,
        theme,
        setTheme,
        toggleTheme,
        loading,
        properties,
        rentals,
        inspections,
        evidence,
        maintenance,
        notifications,
        login,
        loginDemo,
        register,
        logout,
        toggleChecklistItem,
        updateItemCondition,
        addEvidence,
        createMaintenance,
        cycleMaintenanceStatus,
        markNotificationRead,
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
