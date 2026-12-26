import React, { useState } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';

export function PropertiesRentalsScreen() {
  const { theme, properties, rentals } = useMobileApp();
  const colors = getThemeColors(theme);
  const [tab, setTab] = useState<'properties' | 'rentals'>('properties');

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <View style={styles.tabRow}>
        <TouchableOpacity
          style={[
            styles.tabBtn,
            { backgroundColor: tab === 'properties' ? colors.primary : colors.surfaceMuted },
          ]}
          onPress={() => setTab('properties')}
        >
          <Text
            style={[
              styles.tabText,
              { color: tab === 'properties' ? '#fff' : colors.textSecondary },
            ]}
          >
            Properties ({properties.length})
          </Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[
            styles.tabBtn,
            { backgroundColor: tab === 'rentals' ? colors.primary : colors.surfaceMuted },
          ]}
          onPress={() => setTab('rentals')}
        >
          <Text
            style={[
              styles.tabText,
              { color: tab === 'rentals' ? '#fff' : colors.textSecondary },
            ]}
          >
            Rentals ({rentals.length})
          </Text>
        </TouchableOpacity>
      </View>

      {tab === 'properties'
        ? properties.map((p) => (
            <View
              key={p.id}
              style={[
                styles.card,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <View style={styles.rowBetween}>
                <Text style={[styles.title, { color: colors.text }]}>{p.name}</Text>
                <Text
                  style={[
                    styles.badge,
                    { color: colors.primarySoftText, backgroundColor: colors.primarySoftBg },
                  ]}
                >
                  {p.status}
                </Text>
              </View>
              <Text style={[styles.sub, { color: colors.textSecondary }]}>
                {p.address}, {p.city}
              </Text>
              <Text style={[styles.meta, { color: colors.textMuted }]}>
                Rooms: {p.rooms} • Available: {p.availableUnits}/{p.totalUnits} • $
                {p.monthlyRent}/mo
              </Text>
            </View>
          ))
        : rentals.map((r) => (
            <View
              key={r.id}
              style={[
                styles.card,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <View style={styles.rowBetween}>
                <Text style={[styles.title, { color: colors.text }]}>
                  {r.propertyName} ({r.unitNumber})
                </Text>
                <Text
                  style={[
                    styles.badge,
                    { color: colors.primarySoftText, backgroundColor: colors.primarySoftBg },
                  ]}
                >
                  {r.status}
                </Text>
              </View>
              <Text style={[styles.sub, { color: colors.textSecondary }]}>
                Tenant: {r.tenantName}
              </Text>
              <Text style={[styles.meta, { color: colors.textMuted }]}>
                Term: {r.startDate} → {r.endDate}
              </Text>
              <Text style={[styles.deposit, { color: colors.primarySoftText }]}>
                Rent: ${r.monthlyRent}/mo • Deposit: ${r.securityDeposit}
              </Text>
            </View>
          ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  tabRow: { flexDirection: 'row', gap: 8, marginBottom: 14 },
  tabBtn: { flex: 1, paddingVertical: 10, borderRadius: 10, alignItems: 'center' },
  tabText: { fontSize: 13, fontWeight: '700' },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 12 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  title: { fontSize: 15, fontWeight: '700', flex: 1 },
  badge: {
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 99,
  },
  sub: { fontSize: 13, marginTop: 4 },
  meta: { fontSize: 12, marginTop: 6 },
  deposit: { fontSize: 12, fontWeight: '700', marginTop: 4 },
});
