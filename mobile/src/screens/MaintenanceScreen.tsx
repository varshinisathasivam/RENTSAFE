import React, { useState } from 'react';
import {
  Alert,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';

export function MaintenanceScreen() {
  const { user, theme, maintenance, properties, createMaintenance, cycleMaintenanceStatus } =
    useMobileApp();
  const colors = getThemeColors(theme);
  const [selectedProp, setSelectedProp] = useState(properties[0]?.name || 'Oakwood Residences');
  const [title, setTitle] = useState('');
  const [roomName, setRoomName] = useState('Kitchen');
  const [priority, setPriority] = useState<'Low' | 'Medium' | 'High'>('Medium');

  const canUpdateStatus =
    user?.role === 'manager' || user?.role === 'owner' || user?.role === 'admin';

  const handleCreate = () => {
    if (!title.trim()) {
      Alert.alert('Required', 'Please enter an issue title.');
      return;
    }
    createMaintenance({
      propertyName: selectedProp,
      roomName: roomName.trim() || 'General',
      title: title.trim(),
      priority,
    });
    setTitle('');
    Alert.alert('Submitted', 'Maintenance request added locally.');
  };

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <Text style={[styles.sectionTitle, { color: colors.text }]}>New Maintenance Request</Text>
      <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
        <Text style={[styles.fieldLabel, { color: colors.textSecondary }]}>Property</Text>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.propRow}>
          {properties.map((p) => (
            <TouchableOpacity
              key={p.id}
              style={[
                styles.propChip,
                {
                  backgroundColor:
                    selectedProp === p.name ? colors.primarySoftBg : colors.surfaceMuted,
                },
              ]}
              onPress={() => setSelectedProp(p.name)}
            >
              <Text
                style={[
                  styles.propChipText,
                  {
                    color: selectedProp === p.name ? colors.primarySoftText : colors.textSecondary,
                  },
                ]}
              >
                {p.name}
              </Text>
            </TouchableOpacity>
          ))}
        </ScrollView>

        <TextInput
          style={[
            styles.input,
            {
              backgroundColor: colors.inputBg,
              borderColor: colors.inputBorder,
              color: colors.text,
            },
          ]}
          placeholder="Issue Title (e.g., Bathroom sink leak)"
          placeholderTextColor={colors.textMuted}
          value={title}
          onChangeText={setTitle}
        />
        <TextInput
          style={[
            styles.input,
            {
              backgroundColor: colors.inputBg,
              borderColor: colors.inputBorder,
              color: colors.text,
            },
          ]}
          placeholder="Room (e.g., Kitchen)"
          placeholderTextColor={colors.textMuted}
          value={roomName}
          onChangeText={setRoomName}
        />
        <View style={styles.priorityRow}>
          {(['Low', 'Medium', 'High'] as const).map((p) => (
            <TouchableOpacity
              key={p}
              style={[
                styles.pChip,
                {
                  backgroundColor: priority === p ? colors.primarySoftBg : colors.surfaceMuted,
                },
              ]}
              onPress={() => setPriority(p)}
            >
              <Text
                style={[
                  styles.pText,
                  { color: priority === p ? colors.primarySoftText : colors.textSecondary },
                ]}
              >
                {p}
              </Text>
            </TouchableOpacity>
          ))}
        </View>
        <TouchableOpacity
          style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
          onPress={handleCreate}
        >
          <Text style={styles.primaryBtnText}>Submit Request</Text>
        </TouchableOpacity>
      </View>

      <Text style={[styles.sectionTitle, { color: colors.text }]}>
        Requests ({maintenance.length})
      </Text>
      {maintenance.map((m) => (
        <View
          key={m.id}
          style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}
        >
          <View style={styles.rowBetween}>
            <Text style={[styles.title, { color: colors.text }]}>{m.title}</Text>
            <Text
              style={[
                styles.badge,
                { color: colors.primarySoftText, backgroundColor: colors.primarySoftBg },
              ]}
            >
              {m.status}
            </Text>
          </View>
          <Text style={[styles.sub, { color: colors.textSecondary }]}>
            {m.propertyName} • {m.roomName} • {m.priority} Priority
          </Text>
          <View style={styles.footerRow}>
            <Text style={[styles.meta, { color: colors.textMuted }]}>Created: {m.createdAt}</Text>
            {canUpdateStatus && (
              <TouchableOpacity onPress={() => cycleMaintenanceStatus(m.id)}>
                <Text style={[styles.cycleLink, { color: colors.primarySoftText }]}>
                  Advance Status →
                </Text>
              </TouchableOpacity>
            )}
          </View>
        </View>
      ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  sectionTitle: { fontSize: 16, fontWeight: '800', marginBottom: 10 },
  fieldLabel: { fontSize: 12, fontWeight: '700', marginBottom: 6 },
  propRow: { flexDirection: 'row', marginBottom: 10 },
  propChip: {
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 8,
    marginRight: 8,
  },
  propChipText: { fontSize: 12, fontWeight: '600' },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 14 },
  input: {
    borderWidth: 1,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 9,
    fontSize: 13,
    marginBottom: 10,
  },
  priorityRow: { flexDirection: 'row', gap: 8, marginBottom: 12 },
  pChip: { flex: 1, paddingVertical: 8, borderRadius: 8, alignItems: 'center' },
  pText: { fontSize: 12, fontWeight: '700' },
  primaryBtn: { borderRadius: 10, paddingVertical: 11, alignItems: 'center' },
  primaryBtnText: { color: '#fff', fontWeight: '700', fontSize: 14 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  title: { fontSize: 14, fontWeight: '700', flex: 1 },
  badge: {
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 99,
  },
  sub: { fontSize: 12, marginTop: 4 },
  footerRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginTop: 6,
  },
  meta: { fontSize: 11 },
  cycleLink: { fontSize: 12, fontWeight: '700' },
});
