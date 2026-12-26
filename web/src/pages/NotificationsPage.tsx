import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, Check, CheckCheck } from 'lucide-react';
import { Badge, Button, Card, EmptyState } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { notificationService } from '../services/notificationService';
import type { AppNotification } from '../types';
import { formatDateTime } from '../utils/formatters';

export function NotificationsPage() {
  const { user, notify } = useAuth();
  const [filter, setFilter] = useState<'all' | 'unread'>('all');
  const [items, setItems] = useState<AppNotification[]>(() =>
    user ? notificationService.listForRole(user.role, user.id).data : []
  );

  const refresh = () => {
    if (user) {
      setItems(notificationService.listForRole(user.role, user.id).data);
    }
  };

  const visible = useMemo(
    () => (filter === 'unread' ? items.filter((n) => !n.read) : items),
    [filter, items]
  );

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

  const unreadCount = items.filter((n) => !n.read).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Notifications</h1>
          <p className="mt-1 text-sm text-slate-500">
            In-app rental, inspection, acknowledgement, and maintenance alerts stored locally.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1">
            <button
              type="button"
              onClick={() => setFilter('all')}
              className={`rounded-md px-3 py-1.5 text-xs font-medium cursor-pointer ${
                filter === 'all' ? 'bg-blue-700 text-white' : 'text-slate-600'
              }`}
            >
              All ({items.length})
            </button>
            <button
              type="button"
              onClick={() => setFilter('unread')}
              className={`rounded-md px-3 py-1.5 text-xs font-medium cursor-pointer ${
                filter === 'unread' ? 'bg-blue-700 text-white' : 'text-slate-600'
              }`}
            >
              Unread ({unreadCount})
            </button>
          </div>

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

      {visible.length === 0 ? (
        <EmptyState
          icon={<Bell className="h-6 w-6" />}
          title="No notifications"
          description={
            filter === 'unread'
              ? 'You have read all your notifications.'
              : 'Notifications will appear here as actions occur.'
          }
        />
      ) : (
        <div className="space-y-3">
          {visible.map((n) => (
            <Card
              key={n.id}
              className={n.read ? 'bg-white' : 'border-blue-200 bg-blue-50/40'}
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <Badge tone={n.read ? 'slate' : 'blue'}>{n.type}</Badge>
                    {!n.read && <Badge tone="red">Unread</Badge>}
                    <span className="text-xs text-slate-400">{formatDateTime(n.createdAt)}</span>
                  </div>
                  <h3 className="text-sm font-semibold text-slate-900">{n.title}</h3>
                  <p className="text-xs text-slate-600">{n.message}</p>
                </div>

                <div className="flex items-center gap-2">
                  {n.link && (
                    <Link to={n.link}>
                      <Button size="sm" variant="ghost">
                        Open
                      </Button>
                    </Link>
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
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
