import React from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';

export function DashboardScreen({ onNavigate }: { onNavigate: (tab: string) => void }) {
  const { user, theme, properties, rentals, inspections, maintenance, notifications } =
    useMobileApp();
  const colors = getThemeColors(theme);
  if (!user) return null;

  const activeRentals = rentals.filter((r) => r.status !== 'Ended').length;
  const pendingInspections = inspections.filter((i) => i.status !== 'Acknowledged').length;
  const openMaintenance = maintenance.filter((m) => m.status !== 'Completed').length;
  const unreadNotifs = notifications.filter((n) => !n.read).length;

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <Text style={[styles.heading, { color: colors.text }]}>Welcome, {user.name}</Text>
      <Text style={[styles.sub, { color: colors.primarySoftText }]}>
        Role: {user.role.toUpperCase()}
      </Text>

      <View style={styles.grid}>
        {[
          { label: 'Properties', val: properties.length },
          { label: 'Active Rentals', val: activeRentals },
          { label: 'Pending Inspections', val: pendingInspections },
          { label: 'Open Maintenance', val: openMaintenance },
        ].map((stat) => (
          <View
            key={stat.label}
            style={[
              styles.statCard,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Text style={[styles.statLabel, { color: colors.textMuted }]}>{stat.label}</Text>
            <Text style={[styles.statVal, { color: colors.text }]}>{stat.val}</Text>
          </View>
        ))}
      </View>

      <Text style={[styles.sectionTitle, { color: colors.text }]}>Quick Actions</Text>
      <View style={styles.actionsRow}>
        <TouchableOpacity
          style={[styles.actionBtn, { backgroundColor: colors.primary }]}
          onPress={() => onNavigate('Agreements')}
        >
          <Text style={styles.actionBtnText}>Agreements</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.actionBtn, { backgroundColor: colors.primary }]}
          onPress={() => onNavigate('Deposits')}
        >
          <Text style={styles.actionBtnText}>Deposits</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.actionBtn, { backgroundColor: colors.primary }]}
          onPress={() => onNavigate('Settlements')}
        >
          <Text style={styles.actionBtnText}>Settlements</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.actionBtn, { backgroundColor: colors.primary }]}
          onPress={() => onNavigate('Maintenance')}
        >
          <Text style={styles.actionBtnText}>Repairs ({openMaintenance})</Text>
        </TouchableOpacity>
      </View>

      <Text style={[styles.sectionTitle, { color: colors.text }]}>
        Recent Alerts ({unreadNotifs} unread)
      </Text>
      {notifications.slice(0, 3).map((n) => (
        <View
          key={n.id}
          style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}
        >
          <Text style={[styles.cardTitle, { color: colors.text }]}>{n.title}</Text>
          <Text style={[styles.cardSub, { color: colors.textSecondary }]}>{n.message}</Text>
        </View>
      ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  heading: { fontSize: 22, fontWeight: '800' },
  sub: { fontSize: 12, fontWeight: '600', marginTop: 2, marginBottom: 16 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 10, marginBottom: 20 },
  statCard: { width: '48%', borderRadius: 12, padding: 14, borderWidth: 1 },
  statLabel: { fontSize: 12, fontWeight: '600' },
  statVal: { fontSize: 24, fontWeight: '800', marginTop: 4 },
  sectionTitle: { fontSize: 15, fontWeight: '700', marginBottom: 10 },
  actionsRow: { flexDirection: 'row', gap: 10, marginBottom: 20 },
  actionBtn: { flex: 1, borderRadius: 10, paddingVertical: 12, alignItems: 'center' },
  actionBtnText: { color: '#fff', fontWeight: '700', fontSize: 13 },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 10 },
  cardTitle: { fontSize: 14, fontWeight: '700' },
  cardSub: { fontSize: 12, marginTop: 4 },
});
