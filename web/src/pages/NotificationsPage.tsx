import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Activity, Bell, Check, CheckCheck, ExternalLink, Trash2 } from 'lucide-react';
import { Badge, Button, Card, CardHeader, EmptyState } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { getRecentActivities } from '../services/apiClient';
import {
  filterNotifications,
  notificationService,
  type NotificationFilter,
} from '../services/notificationService';
import type { AppNotification, NotificationType } from '../types';
import { formatDateTime } from '../utils/formatters';

const FILTER_TABS: { key: NotificationFilter; label: string }[] = [
  { key: 'all', label: 'All' },
  { key: 'unread', label: 'Unread' },
  { key: 'deposit', label: 'Deposits' },
  { key: 'inspection', label: 'Inspections' },
  { key: 'evidence', label: 'Evidence' },
  { key: 'maintenance', label: 'Maintenance' },
];

function categoryTone(type: NotificationType) {
  switch (type) {
    case 'deposit':
      return 'indigo' as const;
    case 'evidence':
      return 'green' as const;
    case 'maintenance':
      return 'amber' as const;
    case 'inspection':
    case 'acknowledgement':
      return 'blue' as const;
    default:
      return 'slate' as const;
  }
}

export function NotificationsPage() {
  const { user, notify } = useAuth();
  const navigate = useNavigate();
  const [filter, setFilter] = useState<NotificationFilter>('all');
  const [items, setItems] = useState<AppNotification[]>(() =>
    user ? notificationService.listForRole(user.role, user.id).data : []
  );
  const [activities, setActivities] = useState(() => getRecentActivities());

  const refresh = () => {
    if (user) {
      setItems(notificationService.listForRole(user.role, user.id).data);
    }
    setActivities(getRecentActivities());
  };

  useEffect(() => {
    const handler = () => refresh();
    window.addEventListener('rentsafe:notifications-updated', handler);
    return () => window.removeEventListener('rentsafe:notifications-updated', handler);
  }, [user]);

  const visible = useMemo(() => filterNotifications(items, filter), [filter, items]);

  const handleMarkRead = (id: string) => {
    notificationService.markAsRead(id);
    refresh();
  };

  const handleMarkAllRead = () => {
    if (!user) return;
    notificationService.markAllAsRead(user.role);
    notify('success', 'All notifications marked as read.');
    refresh();
  };

  const handleDelete = (id: string) => {
    notificationService.remove(id);
    notify('info', 'Notification removed.');
    refresh();
  };

  const handleOpenNotification = (n: AppNotification) => {
    if (!n.read) {
      notificationService.markAsRead(n.id);
    }
    if (n.link) {
      navigate(n.link);
    }
  };

  const unreadCount = items.filter((n) => !n.read).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Notification &amp; Activity Center
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Unified local alerts for deposits, inspections, evidence uploads, and maintenance.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Badge tone={unreadCount > 0 ? 'blue' : 'slate'}>{unreadCount} Unread</Badge>
          {unreadCount > 0 && (
            <Button
              size="sm"
              variant="outline"
              icon={<CheckCheck className="h-4 w-4" />}
              onClick={handleMarkAllRead}
            >
              Mark All Read
            </Button>
          )}
        </div>
      </div>

      {/* Category & Status Filters */}
      <div
        className="flex flex-wrap gap-2"
        role="tablist"
        aria-label="Notification filters"
      >
        {FILTER_TABS.map((tab) => {
          const count = filterNotifications(items, tab.key).length;
          const active = filter === tab.key;
          return (
            <button
              key={tab.key}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setFilter(tab.key)}
              className={`rounded-lg border px-3 py-1.5 text-xs font-semibold transition-all cursor-pointer focus:outline-none focus:ring-2 focus:ring-blue-500/40 ${
                active
                  ? 'border-blue-700 bg-blue-700 text-white shadow-xs'
                  : 'border-slate-200 bg-white text-slate-600 hover:bg-slate-50 hover:text-slate-900'
              }`}
            >
              {tab.label} ({count})
            </button>
          );
        })}
      </div>

      {/* Notifications List */}
      {visible.length === 0 ? (
        <EmptyState
          icon={<Bell className="h-6 w-6" />}
          title="No notifications"
          description={
            filter === 'unread'
              ? 'You have read all your notifications.'
              : `No notifications found under "${FILTER_TABS.find((t) => t.key === filter)?.label}".`
          }
        />
      ) : (
        <div className="space-y-3">
          {visible.map((n, idx) => (
            <div
              key={n.id}
              style={{ animationDelay: `${Math.min(idx, 6) * 45}ms` }}
              className="rs-notif-item"
            >
              <Card
                className={`rs-card-lift focus-within:ring-2 focus-within:ring-blue-500/40 ${
                  n.read ? 'bg-white' : 'border-blue-200 bg-blue-50/40'
                }`}
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div
                    className={`min-w-0 flex-1 space-y-1 ${n.link ? 'cursor-pointer' : ''}`}
                    onClick={() => {
                      if (n.link) handleOpenNotification(n);
                    }}
                    role={n.link ? 'button' : undefined}
                    tabIndex={n.link ? 0 : undefined}
                    onKeyDown={(e) => {
                      if (n.link && (e.key === 'Enter' || e.key === ' ')) {
                        e.preventDefault();
                        handleOpenNotification(n);
                      }
                    }}
                  >
                    <div className="flex flex-wrap items-center gap-2">
                      {!n.read && (
                        <span
                          className="rs-unread-dot inline-block h-2 w-2 rounded-full bg-blue-700"
                          aria-label="Unread notification"
                        />
                      )}
                      <Badge tone={categoryTone(n.type)}>{n.type}</Badge>
                      {!n.read && <Badge tone="red">Unread</Badge>}
                      <span className="text-xs text-slate-400">{formatDateTime(n.createdAt)}</span>
                    </div>
                    <h3 className="text-sm font-semibold text-slate-900">{n.title}</h3>
                    <p className="text-xs text-slate-600">{n.message}</p>
                  </div>

                  <div className="flex items-center gap-1.5">
                    {n.link && (
                      <Button
                        size="sm"
                        variant="ghost"
                        icon={<ExternalLink className="h-3.5 w-3.5" />}
                        onClick={() => handleOpenNotification(n)}
                      >
                        Open
                      </Button>
                    )}
                    {!n.read && (
                      <Button
                        size="sm"
                        variant="outline"
                        icon={<Check className="h-3.5 w-3.5" />}
                        onClick={() => handleMarkRead(n.id)}
                      >
                        Mark Read
                      </Button>
                    )}
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-rose-600 hover:bg-rose-50"
                      aria-label={`Delete notification ${n.title}`}
                      icon={<Trash2 className="h-3.5 w-3.5" />}
                      onClick={() => handleDelete(n.id)}
                    >
                      Delete
                    </Button>
                  </div>
                </div>
              </Card>
            </div>
          ))}
        </div>
      )}

      {/* Local Activity History */}
      <Card>
        <CardHeader
          title="Recent Activity History"
          subtitle="Local audit trail of actions performed in this browser"
        />
        {activities.length === 0 ? (
          <p className="text-xs text-slate-500">
            No activity events recorded yet. Actions like uploads, inspections, and claims appear
            here automatically.
          </p>
        ) : (
          <ul className="space-y-2.5">
            {activities.slice(0, 12).map((act) => (
              <li
                key={act.id}
                className="flex items-start gap-2.5 rounded-lg border border-slate-100 bg-slate-50 px-3 py-2 text-xs"
              >
                <Activity className="mt-0.5 h-3.5 w-3.5 shrink-0 text-blue-700" />
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-800">{act.action}</p>
                  <p className="text-slate-500">
                    {act.actorName} ({act.actorRole}) • {act.entityType} •{' '}
                    {formatDateTime(act.timestamp)}
                  </p>
                </div>
              </li>
            ))}
          </ul>
        )}
      </Card>
    </div>
  );
}
