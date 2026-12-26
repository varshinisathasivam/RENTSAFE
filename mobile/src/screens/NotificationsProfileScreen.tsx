import React from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';

export function NotificationsProfileScreen() {
  const { user, theme, setTheme, notifications, markNotificationRead, logout } = useMobileApp();
  const colors = getThemeColors(theme);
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

      <Text style={[styles.sectionTitle, { color: colors.text }]}>
        Notifications ({notifications.length})
      </Text>
      {notifications.map((n) => (
        <TouchableOpacity
          key={n.id}
          style={[
            styles.card,
            {
              backgroundColor: n.read ? colors.surface : colors.primarySoftBg,
              borderColor: n.read ? colors.border : colors.primarySoftBorder,
            },
          ]}
          onPress={() => markNotificationRead(n.id)}
        >
          <View style={styles.rowBetween}>
            <Text style={[styles.title, { color: colors.text }]}>{n.title}</Text>
            {!n.read && <Text style={styles.unreadBadge}>NEW</Text>}
          </View>
          <Text style={[styles.sub, { color: colors.textSecondary }]}>{n.message}</Text>
          <Text style={[styles.meta, { color: colors.textMuted }]}>
            {n.createdAt} • {n.read ? 'Read' : 'Tap to mark read'}
          </Text>
        </TouchableOpacity>
      ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  sectionTitle: { fontSize: 16, fontWeight: '800', marginBottom: 10 },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 12 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  title: { fontSize: 14, fontWeight: '700', flex: 1 },
  sub: { fontSize: 12, marginTop: 4 },
  meta: { fontSize: 11, marginTop: 6 },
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
