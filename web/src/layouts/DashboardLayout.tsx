import React, { useEffect, useMemo, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  ArrowLeftRight,
  Bell,
  Building2,
  Camera,
  CheckSquare,
  ClipboardCheck,
  FileBarChart2,
  FileSignature,
  FileText,
  LayoutDashboard,
  LogOut,
  Menu,
  Moon,
  Scale,
  ShieldCheck,
  Sun,
  UserCircle,
  Wrench,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { notificationService } from '../services/notificationService';
import type { UserRole } from '../types';
import { getRoleLabel } from '../utils/formatters';

interface NavItem {
  label: string;
  to: string;
  icon: React.ReactNode;
  roles: UserRole[];
}

const NAV_ITEMS: NavItem[] = [
  {
    label: 'Dashboard',
    to: '/dashboard',
    icon: <LayoutDashboard className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Properties',
    to: '/properties',
    icon: <Building2 className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Rentals',
    to: '/rentals',
    icon: <FileText className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Agreements',
    to: '/agreements',
    icon: <FileSignature className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Inspections',
    to: '/inspections',
    icon: <ClipboardCheck className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Evidence Gallery',
    to: '/evidence',
    icon: <Camera className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Acknowledgements',
    to: '/acknowledgements',
    icon: <CheckSquare className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Maintenance',
    to: '/maintenance',
    icon: <Wrench className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Move-In / Out Compare',
    to: '/comparison',
    icon: <ArrowLeftRight className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Deposit Protection',
    to: '/deposit-protection',
    icon: <ShieldCheck className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Settlements & Disputes',
    to: '/settlements',
    icon: <Scale className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Reports & Export',
    to: '/reports',
    icon: <FileBarChart2 className="h-4 w-4" />,
    roles: ['owner', 'manager', 'admin', 'tenant'],
  },
  {
    label: 'Notifications',
    to: '/notifications',
    icon: <Bell className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
  {
    label: 'Profile & Settings',
    to: '/profile',
    icon: <UserCircle className="h-4 w-4" />,
    roles: ['tenant', 'owner', 'manager', 'admin'],
  },
];

export function DashboardLayout({ children }: { children: React.ReactNode }) {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [notifTick, setNotifTick] = useState(0);

  useEffect(() => {
    const handler = () => setNotifTick((t) => t + 1);
    window.addEventListener('rentsafe:notifications-updated', handler);
    return () => window.removeEventListener('rentsafe:notifications-updated', handler);
  }, []);

  const visibleNav = useMemo(
    () => (user ? NAV_ITEMS.filter((item) => item.roles.includes(user.role)) : []),
    [user]
  );

  const unreadCount = useMemo(
    () => (user ? notificationService.unreadCount(user.role, user.id) : 0),
    [user, notifTick]
  );

  if (!user) return null;

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const sidebarContent = (
    <div className="flex h-full flex-col bg-white border-r border-slate-200">
      <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
        <Link to="/dashboard" className="flex items-center gap-2.5" onClick={() => setSidebarOpen(false)}>
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-700 text-white shadow-xs">
            <ShieldCheck className="h-5 w-5" />
          </div>
          <div>
            <span className="block text-base font-bold tracking-tight text-slate-900">RENTSAFE</span>
            <span className="block text-[11px] font-medium text-slate-500">Deposit Protection</span>
          </div>
        </Link>
        <button
          type="button"
          onClick={() => setSidebarOpen(false)}
          className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 lg:hidden cursor-pointer"
        >
          <X className="h-5 w-5" />
        </button>
      </div>

      <div className="px-4 py-3">
        <div className="rounded-lg border border-blue-100 bg-blue-50/70 px-3 py-2">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-blue-700">
            {getRoleLabel(user.role)}
          </p>
          <p className="truncate text-sm font-semibold text-slate-900">{user.name}</p>
        </div>
      </div>

      <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-2">
        {visibleNav.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            onClick={() => setSidebarOpen(false)}
            className={({ isActive }) =>
              `rs-nav-item flex items-center justify-between rounded-lg px-3 py-2 text-sm font-medium ${
                isActive
                  ? 'bg-blue-700 text-white shadow-xs'
                  : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
              }`
            }
          >
            {({ isActive }) => (
              <>
                {isActive && <span className="rs-nav-active-bar" aria-hidden="true" />}
                <span className="flex items-center gap-2.5">
                  {item.icon}
                  <span>{item.label}</span>
                </span>
                {item.to === '/notifications' && unreadCount > 0 && (
                  <span className="rounded-full bg-rose-600 px-1.5 py-0.5 text-[10px] font-bold text-white">
                    {unreadCount}
                  </span>
                )}
              </>
            )}
          </NavLink>
        ))}
      </nav>

      <div className="border-t border-slate-200 p-3">
        <button
          type="button"
          onClick={handleLogout}
          className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium text-rose-600 hover:bg-rose-50 transition-colors cursor-pointer"
        >
          <LogOut className="h-4 w-4" />
          <span>Sign Out</span>
        </button>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-slate-50">
      {/* Desktop Sidebar */}
      <aside className="no-print hidden w-64 shrink-0 lg:block">{sidebarContent}</aside>

      {/* Mobile Drawer */}
      {sidebarOpen && (
        <div className="no-print fixed inset-0 z-40 flex lg:hidden">
          <div
            className="fixed inset-0 bg-slate-900/40"
            onClick={() => setSidebarOpen(false)}
          />
          <div className="relative z-50 w-64 max-w-[80vw]">{sidebarContent}</div>
        </div>
      )}

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="no-print sticky top-0 z-30 flex h-14 items-center justify-between border-b border-slate-200 bg-white px-4 sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation"
              className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 lg:hidden cursor-pointer"
            >
              <Menu className="h-5 w-5" />
            </button>
          </div>

          <div className="flex items-center gap-2 sm:gap-3">
            <button
              type="button"
              onClick={toggleTheme}
              aria-label={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
              title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
              className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 transition-colors cursor-pointer"
            >
              {theme === 'dark' ? (
                <Sun className="h-5 w-5 text-amber-400" />
              ) : (
                <Moon className="h-5 w-5" />
              )}
            </button>

            <Link
              to="/notifications"
              className="relative rounded-lg p-2 text-slate-600 hover:bg-slate-100 transition-colors"
              aria-label="Notifications"
            >
              <Bell className="h-5 w-5" />
              {unreadCount > 0 && (
                <span className="rs-unread-dot absolute right-1.5 top-1.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-rose-600 px-1 text-[10px] font-bold text-white">
                  {unreadCount}
                </span>
              )}
            </Link>

            <Link
              to="/profile"
              className="flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-sm hover:bg-slate-100 transition-colors"
            >
              <div className="flex h-6 w-6 items-center justify-center rounded-full bg-blue-700 text-xs font-bold text-white">
                {user.name.charAt(0).toUpperCase()}
              </div>
              <span className="hidden font-medium text-slate-800 md:inline">{user.name}</span>
            </Link>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6 lg:p-8">{children}</main>
      </div>
    </div>
  );
}
