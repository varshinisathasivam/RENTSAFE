import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  Bell,
  Building2,
  Camera,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  FileText,
  Plus,
  Wrench,
} from 'lucide-react';
import { Badge, Button, Card, CardHeader, statusTone } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { getRecentActivities } from '../services/apiClient';
import { inspectionService } from '../services/inspectionService';
import { maintenanceService } from '../services/maintenanceService';
import { notificationService } from '../services/notificationService';
import { propertyService } from '../services/propertyService';
import { rentalService } from '../services/rentalService';
import { formatCurrency, formatDate, formatDateTime, getRoleLabel } from '../utils/formatters';

export function DashboardPage() {
  const { user } = useAuth();

  const data = useMemo(() => {
    if (!user) return null;
    const properties = propertyService.list().data;
    const rentals = rentalService.listForUser(user).data;
    const inspections = inspectionService.list().data;
    const maintenance = maintenanceService.list().data;
    const notifications = notificationService.listForRole(user.role, user.id).data;
    const activities = getRecentActivities();

    const activeRentals = rentals.filter((r) => r.status === 'Active' || r.status === 'Ending Soon');
    const pendingInspections = inspections.filter(
      (i) => i.status === 'Draft' || i.status === 'In Progress' || i.status === 'Submitted'
    );
    const completedInspections = inspections.filter((i) => i.status === 'Acknowledged');
    const openMaintenance = maintenance.filter(
      (m) => m.status === 'Pending' || m.status === 'In Progress'
    );

    const upcomingTasks: { id: string; title: string; due: string; link: string; tag: string }[] = [];
    inspections.forEach((insp) => {
      if (insp.status === 'In Progress' || insp.status === 'Draft') {
        upcomingTasks.push({
          id: `t-${insp.id}`,
          title: `Complete inspection: ${insp.title}`,
          due: formatDate(insp.scheduledDate),
          link: '/inspections',
          tag: 'Inspection',
        });
      }
      if (
        insp.status === 'Submitted' &&
        ((user.role === 'tenant' && insp.tenantAck.status === 'Pending') ||
          (user.role === 'owner' && insp.ownerAck.status === 'Pending'))
      ) {
        upcomingTasks.push({
          id: `ack-${insp.id}`,
          title: `Review & acknowledge: ${insp.title}`,
          due: 'Awaiting review',
          link: '/acknowledgements',
          tag: 'Acknowledgement',
        });
      }
    });
    openMaintenance.slice(0, 3).forEach((m) => {
      upcomingTasks.push({
        id: `m-${m.id}`,
        title: `${m.title} (${m.propertyName})`,
        due: m.priority,
        link: '/maintenance',
        tag: 'Maintenance',
      });
    });

    return {
      properties,
      rentals,
      activeRentals,
      inspections,
      pendingInspections,
      completedInspections,
      maintenance,
      openMaintenance,
      notifications,
      activities,
      upcomingTasks,
    };
  }, [user]);

  if (!user || !data) return null;

  const stats = [
    {
      label: user.role === 'tenant' ? 'My Properties' : 'Total Properties',
      value: data.properties.length,
      icon: <Building2 className="h-5 w-5 text-blue-700" />,
      bg: 'bg-blue-50',
      to: '/properties',
    },
    {
      label: 'Active Rentals',
      value: data.activeRentals.length,
      icon: <FileText className="h-5 w-5 text-emerald-700" />,
      bg: 'bg-emerald-50',
      to: '/rentals',
    },
    {
      label: 'Pending Inspections',
      value: data.pendingInspections.length,
      icon: <Clock className="h-5 w-5 text-amber-700" />,
      bg: 'bg-amber-50',
      to: '/inspections',
    },
    {
      label: 'Completed Inspections',
      value: data.completedInspections.length,
      icon: <CheckCircle2 className="h-5 w-5 text-indigo-700" />,
      bg: 'bg-indigo-50',
      to: '/inspections',
    },
    {
      label: 'Open Maintenance',
      value: data.openMaintenance.length,
      icon: <Wrench className="h-5 w-5 text-rose-700" />,
      bg: 'bg-rose-50',
      to: '/maintenance',
    },
  ];

  return (
    <div className="space-y-6">
      {/* Header & Quick Actions */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            {getRoleLabel(user.role)} Dashboard
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Welcome back, {user.name}. Live metrics reflect your LocalStorage workspace.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          {(user.role === 'owner' || user.role === 'manager' || user.role === 'admin') && (
            <>
              <Link to="/properties">
                <Button size="sm" variant="outline" icon={<Plus className="h-4 w-4" />}>
                  Add Property
                </Button>
              </Link>
              <Link to="/inspections">
                <Button size="sm" icon={<ClipboardCheck className="h-4 w-4" />}>
                  New Inspection
                </Button>
              </Link>
            </>
          )}
          {user.role === 'tenant' && (
            <>
              <Link to="/acknowledgements">
                <Button size="sm" variant="outline" icon={<CheckCircle2 className="h-4 w-4" />}>
                  Review Acknowledgements
                </Button>
              </Link>
              <Link to="/maintenance">
                <Button size="sm" icon={<Wrench className="h-4 w-4" />}>
                  Request Maintenance
                </Button>
              </Link>
            </>
          )}
          <Link to="/evidence">
            <Button size="sm" variant="secondary" icon={<Camera className="h-4 w-4" />}>
              Upload Evidence
            </Button>
          </Link>
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5">
        {stats.map((s) => (
          <Link key={s.label} to={s.to} className="block">
            <Card className="transition-all hover:border-blue-300 hover:shadow-sm">
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-xs font-medium text-slate-500">{s.label}</p>
                  <p className="mt-1.5 text-2xl font-bold text-slate-900">{s.value}</p>
                </div>
                <div className={`flex h-10 w-10 items-center justify-center rounded-xl ${s.bg}`}>
                  {s.icon}
                </div>
              </div>
            </Card>
          </Link>
        ))}
      </div>

      {/* Main Grid: Upcoming Tasks, Notifications, Recent Activity */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <Card>
          <CardHeader
            title="Upcoming Tasks"
            subtitle="Action items requiring attention"
            action={
              <Link to="/inspections" className="text-xs font-medium text-blue-700 hover:underline">
                View all
              </Link>
            }
          />
          {data.upcomingTasks.length === 0 ? (
            <p className="text-sm text-slate-500">All caught up! No pending tasks.</p>
          ) : (
            <ul className="space-y-3">
              {data.upcomingTasks.slice(0, 5).map((task) => (
                <li
                  key={task.id}
                  className="flex items-start justify-between gap-3 rounded-lg border border-slate-100 bg-slate-50 p-3"
                >
                  <div className="min-w-0">
                    <Link
                      to={task.link}
                      className="block truncate text-sm font-medium text-slate-900 hover:text-blue-700"
                    >
                      {task.title}
                    </Link>
                    <p className="mt-0.5 text-xs text-slate-500">{task.due}</p>
                  </div>
                  <Badge tone="blue">{task.tag}</Badge>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <Card>
          <CardHeader
            title="Recent Notifications"
            subtitle="In-app alerts for your role"
            action={
              <Link to="/notifications" className="text-xs font-medium text-blue-700 hover:underline">
                Open center
              </Link>
            }
          />
          {data.notifications.length === 0 ? (
            <p className="text-sm text-slate-500">No notifications yet.</p>
          ) : (
            <ul className="space-y-3">
              {data.notifications.slice(0, 4).map((n) => (
                <li
                  key={n.id}
                  className={`rounded-lg border p-3 ${
                    n.read ? 'border-slate-100 bg-white' : 'border-blue-100 bg-blue-50/50'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="flex items-center gap-1.5 text-xs font-semibold text-slate-800">
                      <Bell className="h-3.5 w-3.5 text-blue-700" />
                      {n.title}
                    </span>
                    {!n.read && <Badge tone="blue">New</Badge>}
                  </div>
                  <p className="mt-1 text-xs text-slate-600">{n.message}</p>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <Card>
          <CardHeader title="Recent Activities" subtitle="Local audit trail" />
          {data.activities.length === 0 ? (
            <p className="text-sm text-slate-500">
              Actions you take (adding properties, inspections, evidence) appear here.
            </p>
          ) : (
            <ul className="space-y-2.5">
              {data.activities.slice(0, 5).map((act) => (
                <li key={act.id} className="flex items-start gap-2.5 text-xs">
                  <Activity className="mt-0.5 h-3.5 w-3.5 shrink-0 text-blue-600" />
                  <div className="min-w-0 flex-1">
                    <p className="font-medium text-slate-800">{act.action}</p>
                    <p className="text-slate-500">
                      {act.actorName} • {formatDateTime(act.timestamp)}
                    </p>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>

      {/* Recent Properties & Rentals */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader
            title="Recent Properties"
            action={
              <Link to="/properties" className="text-xs font-medium text-blue-700 hover:underline">
                Manage properties
              </Link>
            }
          />
          <div className="space-y-3">
            {data.properties.slice(0, 4).map((p) => (
              <div
                key={p.id}
                className="flex items-center justify-between gap-3 rounded-lg border border-slate-100 p-3"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <img
                    src={p.imageUrl}
                    alt={p.name}
                    className="h-11 w-14 rounded-md object-cover border border-slate-200 shrink-0"
                  />
                  <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-slate-900">{p.name}</p>
                    <p className="truncate text-xs text-slate-500">
                      {p.address}, {p.city}
                    </p>
                  </div>
                </div>
                <Badge tone={statusTone(p.status)}>{p.status}</Badge>
              </div>
            ))}
          </div>
        </Card>

        <Card>
          <CardHeader
            title="Recent Rentals"
            action={
              <Link to="/rentals" className="text-xs font-medium text-blue-700 hover:underline">
                View rentals
              </Link>
            }
          />
          <div className="space-y-3">
            {data.rentals.slice(0, 4).map((r) => (
              <div
                key={r.id}
                className="flex items-center justify-between gap-3 rounded-lg border border-slate-100 p-3"
              >
                <div className="min-w-0">
                  <p className="truncate text-sm font-semibold text-slate-900">
                    {r.propertyName} — {r.unitNumber}
                  </p>
                  <p className="text-xs text-slate-500">
                    Tenant: {r.tenantName} • {formatCurrency(r.monthlyRent)}/mo • Deposit:{' '}
                    {formatCurrency(r.securityDeposit)}
                  </p>
                </div>
                <Badge tone={statusTone(r.status)}>{r.status}</Badge>
              </div>
            ))}
          </div>
        </Card>
      </div>
    </div>
  );
}
