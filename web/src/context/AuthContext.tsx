import React, { createContext, useCallback, useContext, useState } from 'react';
import { authService } from '../services/authService';
import type { User, UserRole } from '../types';

export interface ToastMessage {
  id: string;
  type: 'success' | 'error' | 'info' | 'warning';
  text: string;
}

interface AuthContextValue {
  user: User | null;
  toasts: ToastMessage[];
  notify: (type: ToastMessage['type'], text: string) => void;
  dismissToast: (id: string) => void;
  login: (email: string, password: string) => { success: boolean; message?: string };
  loginDemo: (role: UserRole) => void;
  register: (payload: {
    name: string;
    email: string;
    password: string;
    role: UserRole;
    phoneCountryCode: string;
    phoneCallingCode: string;
    phone: string;
  }) => { success: boolean; message?: string };
  updateUser: (patch: Partial<User>) => { success: boolean; message?: string };
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(() => authService.getCurrentUser());
  const [toasts, setToasts] = useState<ToastMessage[]>([]);

  const dismissToast = useCallback((id: string) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const notify = useCallback(
    (type: ToastMessage['type'], text: string) => {
      const id = `toast-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`;
      setToasts((prev) => [...prev, { id, type, text }]);
      setTimeout(() => {
        dismissToast(id);
      }, 4200);
    },
    [dismissToast]
  );

  const login = useCallback(
    (email: string, password: string) => {
      const res = authService.login(email, password);
      if (res.success && res.data) {
        setUser(res.data);
        notify('success', res.message || 'Signed in.');
        return { success: true };
      }
      return { success: false, message: res.message };
    },
    [notify]
  );

  const loginDemo = useCallback(
    (role: UserRole) => {
      const res = authService.loginAsDemoRole(role);
      if (res.success && res.data) {
        setUser(res.data);
        notify('info', res.message || `Signed in as ${role}.`);
      }
    },
    [notify]
  );

  const register = useCallback(
    (payload: {
      name: string;
      email: string;
      password: string;
      role: UserRole;
      phoneCountryCode: string;
      phoneCallingCode: string;
      phone: string;
    }) => {
      const res = authService.register(payload);
      if (res.success && res.data) {
        setUser(res.data);
        notify('success', res.message || 'Account created.');
        return { success: true };
      }
      return { success: false, message: res.message };
    },
    [notify]
  );

  const updateUser = useCallback(
    (patch: Partial<User>) => {
      if (!user) return { success: false, message: 'Not authenticated' };
      const res = authService.updateProfile(user.id, patch);
      if (res.success && res.data) {
        setUser(res.data);
        notify('success', res.message || 'Profile updated.');
        return { success: true };
      }
      return { success: false, message: res.message };
    },
    [notify, user]
  );

  const logout = useCallback(() => {
    authService.logout();
    setUser(null);
    notify('info', 'You have been signed out.');
  }, [notify]);

  return (
    <AuthContext.Provider
      value={{ user, toasts, notify, dismissToast, login, loginDemo, register, updateUser, logout }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
