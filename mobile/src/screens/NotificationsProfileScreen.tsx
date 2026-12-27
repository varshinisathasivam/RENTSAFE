import React, { useMemo, useState } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';
import {
  filterMobileNotifications,
  type MobileNotificationFilter,
} from '../utils/notificationRules';

const FILTERS: { key: MobileNotificationFilter; label: string }[] = [
  { key: 'all', label: 'All' },
  { key: 'unread', label: 'Unread' },
  { key: 'deposit', label: 'Deposits' },
  { key: 'inspection', label: 'Inspections' },
  { key: 'evidence', label: 'Evidence' },
  { key: 'maintenance', label: 'Maintenance' },
];

export function NotificationsProfileScreen({
  onNavigate,
}: {
  onNavigate?: (tab: string) => void;
}) {
  const {
    user,
    theme,
    setTheme,
    notifications,
    markNotificationRead,
    markAllNotificationsRead,
    deleteNotification,
    logout,
  } = useMobileApp();
  const colors = getThemeColors(theme);
  const [filter, setFilter] = useState<MobileNotificationFilter>('all');

  const visible = useMemo(
    () => filterMobileNotifications(notifications, filter),
    [notifications, filter]
  );
  const unreadCount = useMemo(
    () => notifications.filter((n) => !n.read).length,
    [notifications]
  );

  if (!user) return null;

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <Text style={[styles.sectionTitle, { color: colors.text }]}>User Profile</Text>
      <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
        <Text style={[styles.title, { color: colors.text }]}>{user.name}</Text>
        <Text style={[styles.sub, { color: colors.textSecondary }]}>{user.email}</Text>
        <Text style={[styles.meta, { color: colors.textMuted }]}>
          Role: {user.role.toUpperCase()} • Phone: {user.phone}
        </Text>

        <Text style={[styles.prefLabel, { color: colors.text }]}>Appearance</Text>
        <View style={styles.themeRow}>
          <TouchableOpacity
            style={[
              styles.themeChip,
              {
                borderColor: theme === 'light' ? colors.primary : colors.border,
                backgroundColor: theme === 'light' ? colors.primarySoftBg : colors.surfaceMuted,
              },
            ]}
            onPress={() => setTheme('light')}
          >
            <Text
              style={[
                styles.themeChipText,
                { color: theme === 'light' ? colors.primarySoftText : colors.textSecondary },
              ]}
            >
              ☀️ Light Mode
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[
              styles.themeChip,
              {
                borderColor: theme === 'dark' ? colors.primary : colors.border,
                backgroundColor: theme === 'dark' ? colors.primarySoftBg : colors.surfaceMuted,
              },
            ]}
            onPress={() => setTheme('dark')}
          >
            <Text
              style={[
                styles.themeChipText,
                { color: theme === 'dark' ? colors.primarySoftText : colors.textSecondary },
              ]}
            >
              🌙 Dark Mode
            </Text>
          </TouchableOpacity>
        </View>

        <TouchableOpacity
          style={[
            styles.logoutBtn,
            { backgroundColor: colors.dangerBg, borderColor: colors.dangerBorder },
          ]}
          onPress={logout}
        >
          <Text style={[styles.logoutText, { color: colors.dangerText }]}>Sign Out</Text>
        </TouchableOpacity>
      </View>

      <View style={styles.rowBetween}>
        <Text style={[styles.sectionTitle, { color: colors.text }]}>
          Notifications ({unreadCount} unread)
        </Text>
        {unreadCount > 0 && (
          <TouchableOpacity onPress={markAllNotificationsRead}>
            <Text style={[styles.actionLink, { color: colors.primarySoftText }]}>
              Mark All Read
            </Text>
          </TouchableOpacity>
        )}
      </View>

      <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.filterRow}>
        {FILTERS.map((f) => {
          const active = filter === f.key;
          return (
            <TouchableOpacity
              key={f.key}
              style={[
                styles.filterChip,
                {
                  backgroundColor: active ? colors.primary : colors.surfaceMuted,
                  borderColor: active ? colors.primary : colors.border,
                },
              ]}
              onPress={() => setFilter(f.key)}
            >
              <Text
                style={[
                  styles.filterText,
                  { color: active ? '#fff' : colors.textSecondary },
                ]}
              >
                {f.label}
              </Text>
            </TouchableOpacity>
          );
        })}
      </ScrollView>

      {visible.length === 0 ? (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <Text style={[styles.title, { color: colors.text }]}>No notifications</Text>
          <Text style={[styles.sub, { color: colors.textMuted }]}>
            No notifications match this filter right now.
          </Text>
        </View>
      ) : (
        visible.map((n) => (
          <View
            key={n.id}
            style={[
              styles.card,
              {
                backgroundColor: n.read ? colors.surface : colors.primarySoftBg,
                borderColor: n.read ? colors.border : colors.primarySoftBorder,
              },
            ]}
          >
            <TouchableOpacity
              onPress={() => {
                markNotificationRead(n.id);
                if (n.targetTab && onNavigate) onNavigate(n.targetTab);
              }}
            >
              <View style={styles.rowBetween}>
                <Text style={[styles.title, { color: colors.text }]}>{n.title}</Text>
                {!n.read && <Text style={styles.unreadBadge}>NEW</Text>}
              </View>
              <Text style={[styles.sub, { color: colors.textSecondary }]}>{n.message}</Text>
              <Text style={[styles.meta, { color: colors.textMuted }]}>
                {(n.category || 'system').toUpperCase()} • {n.createdAt}
                {n.targetTab ? ` • Tap to open ${n.targetTab}` : ''}
              </Text>
            </TouchableOpacity>

            <View style={styles.itemActions}>
              {!n.read && (
                <TouchableOpacity onPress={() => markNotificationRead(n.id)}>
                  <Text style={[styles.actionLink, { color: colors.primarySoftText }]}>
                    Mark Read
                  </Text>
                </TouchableOpacity>
              )}
              <TouchableOpacity onPress={() => deleteNotification(n.id)}>
                <Text style={[styles.actionLink, { color: colors.dangerText }]}>Delete</Text>
              </TouchableOpacity>
            </View>
          </View>
        ))
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  sectionTitle: { fontSize: 16, fontWeight: '800', marginBottom: 10 },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 12 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: 8 },
  title: { fontSize: 14, fontWeight: '700', flex: 1 },
  sub: { fontSize: 12, marginTop: 4 },
  meta: { fontSize: 11, marginTop: 6 },
  filterRow: { flexDirection: 'row', marginBottom: 12 },
  filterChip: {
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 8,
    borderWidth: 1,
    marginRight: 8,
  },
  filterText: { fontSize: 12, fontWeight: '600' },
  itemActions: { flexDirection: 'row', justifyContent: 'flex-end', gap: 14, marginTop: 8 },
  actionLink: { fontSize: 12, fontWeight: '700' },
  prefLabel: { fontSize: 12, fontWeight: '700', marginTop: 14, marginBottom: 8 },
  themeRow: { flexDirection: 'row', gap: 8 },
  themeChip: {
    flex: 1,
    paddingVertical: 9,
    borderRadius: 8,
    borderWidth: 1,
    alignItems: 'center',
  },
  themeChipText: { fontSize: 12, fontWeight: '700' },
  unreadBadge: {
    fontSize: 10,
    fontWeight: '800',
    color: '#fff',
    backgroundColor: '#e11d48',
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 99,
  },
  logoutBtn: {
    marginTop: 14,
    borderWidth: 1,
    borderRadius: 10,
    paddingVertical: 10,
    alignItems: 'center',
  },
  logoutText: { fontWeight: '700', fontSize: 13 },
});
