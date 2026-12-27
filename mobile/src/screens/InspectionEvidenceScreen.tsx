import * as ImagePicker from 'expo-image-picker';
import React, { useMemo, useState } from 'react';
import {
  Alert,
  Image,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';
import type { ConditionRating } from '../types';
import { calculateMobileInspectionSummary } from '../utils/inspectionRules';

const CONDITIONS: ConditionRating[] = ['Excellent', 'Good', 'Fair', 'Damaged'];

export function InspectionEvidenceScreen() {
  const {
    theme,
    properties,
    inspections,
    evidence,
    toggleChecklistItem,
    updateItemCondition,
    addInspection,
    addCustomChecklistItem,
    addEvidence,
  } = useMobileApp();
  const colors = getThemeColors(theme);
  const summary = useMemo(() => calculateMobileInspectionSummary(inspections), [inspections]);
  const [selectedInspId, setSelectedInspId] = useState(inspections[0]?.id || '');
  const [customItemLabel, setCustomItemLabel] = useState('');
  const [showNewForm, setShowNewForm] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newType, setNewType] = useState<'Move-In' | 'Move-Out'>('Move-Out');
  const [roomName, setRoomName] = useState('Living Room');
  const [description, setDescription] = useState('');
  const [previewUri, setPreviewUri] = useState<string | null>(null);

  const activeInspection = inspections.find((i) => i.id === selectedInspId) || inspections[0];

  const pickImage = async (useCamera: boolean) => {
    const perm = useCamera
      ? await ImagePicker.requestCameraPermissionsAsync()
      : await ImagePicker.requestMediaLibraryPermissionsAsync();

    if (!perm.granted) {
      Alert.alert('Permission needed', 'Please allow camera/library access to attach evidence.');
      return;
    }

    const result = useCamera
      ? await ImagePicker.launchCameraAsync({ quality: 0.7 })
      : await ImagePicker.launchImageLibraryAsync({ mediaTypes: ['images'], quality: 0.7 });

    if (!result.canceled && result.assets[0]) {
      setPreviewUri(result.assets[0].uri);
    }
  };

  const handleSaveEvidence = () => {
    if (!previewUri || !description.trim() || !activeInspection) {
      Alert.alert('Missing details', 'Select an image and enter a description.');
      return;
    }
    addEvidence({
      inspectionTitle: activeInspection.title,
      roomName,
      description: description.trim(),
      uri: previewUri,
    });
    setPreviewUri(null);
    setDescription('');
    Alert.alert('Saved Locally', 'Evidence preview saved to local device state.');
  };

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
        <Text style={[styles.sectionTitle, { color: colors.text, marginBottom: 0 }]}>
          Inspections ({summary.total})
        </Text>
        <TouchableOpacity
          style={[styles.condChip, { backgroundColor: colors.primary }]}
          onPress={() => setShowNewForm((s) => !s)}
        >
          <Text style={{ color: '#fff', fontSize: 12, fontWeight: '700' }}>
            {showNewForm ? 'Close' : '+ New'}
          </Text>
        </TouchableOpacity>
      </View>

      <Text style={[styles.meta, { color: colors.textMuted, marginBottom: 10 }]}>
        Move-In: {summary.moveIn} • Move-Out: {summary.moveOut} • Checklist: {summary.completedItems}/
        {summary.totalItems} done
      </Text>

      {showNewForm && (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <TextInput
            style={[styles.input, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
            placeholder="Inspection Title"
            placeholderTextColor={colors.textMuted}
            value={newTitle}
            onChangeText={setNewTitle}
          />
          <View style={styles.btnRow}>
            {(['Move-In', 'Move-Out'] as const).map((t) => (
              <TouchableOpacity
                key={t}
                style={[styles.condChip, { flex: 1, alignItems: 'center', backgroundColor: newType === t ? colors.primarySoftBg : colors.surfaceMuted }]}
                onPress={() => setNewType(t)}
              >
                <Text style={[styles.condText, { color: newType === t ? colors.primarySoftText : colors.textSecondary }]}>{t}</Text>
              </TouchableOpacity>
            ))}
          </View>
          <TouchableOpacity
            style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
            onPress={() => {
              const res = addInspection({
                title: newTitle.trim() || `${properties[0]?.name || 'Property'} — ${newType}`,
                type: newType,
                propertyName: properties[0]?.name || 'Oakwood Residences',
                scheduledDate: new Date().toISOString().slice(0, 10),
              });
              if (!res.success) {
                Alert.alert('Validation Error', res.message || '');
                return;
              }
              setNewTitle('');
              setShowNewForm(false);
            }}
          >
            <Text style={styles.primaryBtnText}>Create Inspection</Text>
          </TouchableOpacity>
        </View>
      )}

      <View style={styles.selectorRow}>
        {inspections.map((insp) => (
          <TouchableOpacity
            key={insp.id}
            style={[
              styles.selectorBtn,
              {
                backgroundColor:
                  activeInspection?.id === insp.id ? colors.primary : colors.surfaceMuted,
              },
            ]}
            onPress={() => setSelectedInspId(insp.id)}
          >
            <Text
              style={[
                styles.selectorText,
                {
                  color: activeInspection?.id === insp.id ? '#fff' : colors.textSecondary,
                },
              ]}
            >
              {insp.type}: {insp.propertyName}
            </Text>
          </TouchableOpacity>
        ))}
      </View>

      {activeInspection && (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <Text style={[styles.title, { color: colors.text }]}>{activeInspection.title}</Text>
          <Text style={[styles.sub, { color: colors.textMuted }]}>
            Status: {activeInspection.status}
          </Text>

          {activeInspection.items.map((item) => (
            <View
              key={item.id}
              style={[styles.checkRow, { borderTopColor: colors.surfaceMuted }]}
            >
              <TouchableOpacity
                style={styles.checkLabelRow}
                onPress={() => toggleChecklistItem(activeInspection.id, item.id)}
              >
                <View
                  style={[
                    styles.checkbox,
                    { borderColor: item.completed ? colors.primary : colors.textMuted },
                    item.completed && { backgroundColor: colors.primary },
                  ]}
                >
                  {item.completed && <Text style={styles.checkMark}>✓</Text>}
                </View>
                <Text style={[styles.checkLabel, { color: colors.text }]}>{item.label}</Text>
              </TouchableOpacity>

              <View style={styles.condRow}>
                {CONDITIONS.map((c) => (
                  <TouchableOpacity
                    key={c}
                    style={[
                      styles.condChip,
                      {
                        backgroundColor:
                          item.condition === c ? colors.primarySoftBg : colors.surfaceMuted,
                      },
                    ]}
                    onPress={() => updateItemCondition(activeInspection.id, item.id, c)}
                  >
                    <Text
                      style={[
                        styles.condText,
                        {
                          color:
                            item.condition === c
                              ? colors.primarySoftText
                              : colors.textSecondary,
                        },
                      ]}
                    >
                      {c}
                    </Text>
                  </TouchableOpacity>
                ))}
              </View>
            </View>
          ))}

          <View style={{ flexDirection: 'row', gap: 8, marginTop: 12 }}>
            <TextInput
              style={[
                styles.input,
                {
                  flex: 1,
                  marginBottom: 0,
                  backgroundColor: colors.inputBg,
                  borderColor: colors.inputBorder,
                  color: colors.text,
                },
              ]}
              placeholder="Add custom checklist item..."
              placeholderTextColor={colors.textMuted}
              value={customItemLabel}
              onChangeText={setCustomItemLabel}
            />
            <TouchableOpacity
              style={[styles.condChip, { justifyContent: 'center', paddingHorizontal: 12, backgroundColor: colors.primary }]}
              onPress={() => {
                const res = addCustomChecklistItem(activeInspection.id, customItemLabel);
                if (!res.success) {
                  Alert.alert('Required', res.message || 'Enter an item label.');
                  return;
                }
                setCustomItemLabel('');
              }}
            >
              <Text style={{ color: '#fff', fontSize: 12, fontWeight: '700' }}>+ Add</Text>
            </TouchableOpacity>
          </View>
        </View>
      )}

      <Text style={[styles.sectionTitle, { color: colors.text }]}>Local Evidence Capture</Text>
      <View
        style={[
          styles.privacyBanner,
          { backgroundColor: colors.warningBg, borderColor: colors.warningBorder },
        ]}
      >
        <Text style={[styles.privacyText, { color: colors.warningText }]}>
          Privacy Notice: Please avoid capturing people, identity documents or unrelated personal
          belongings.
        </Text>
      </View>

      <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
        <View style={styles.btnRow}>
          <TouchableOpacity
            style={[
              styles.secondaryBtn,
              {
                backgroundColor: colors.primarySoftBg,
                borderColor: colors.primarySoftBorder,
              },
            ]}
            onPress={() => pickImage(true)}
          >
            <Text style={[styles.secondaryBtnText, { color: colors.primarySoftText }]}>
              Take Photo
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[
              styles.secondaryBtn,
              {
                backgroundColor: colors.primarySoftBg,
                borderColor: colors.primarySoftBorder,
              },
            ]}
            onPress={() => pickImage(false)}
          >
            <Text style={[styles.secondaryBtnText, { color: colors.primarySoftText }]}>
              Choose from Device
            </Text>
          </TouchableOpacity>
        </View>

        {previewUri && <Image source={{ uri: previewUri }} style={styles.previewImg} />}

        <TextInput
          style={[
            styles.input,
            {
              backgroundColor: colors.inputBg,
              borderColor: colors.inputBorder,
              color: colors.text,
            },
          ]}
          placeholder="Room Name (e.g., Kitchen)"
          placeholderTextColor={colors.textMuted}
          value={roomName}
          onChangeText={setRoomName}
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
          placeholder="Evidence description..."
          placeholderTextColor={colors.textMuted}
          value={description}
          onChangeText={setDescription}
        />
        <TouchableOpacity
          style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
          onPress={handleSaveEvidence}
        >
          <Text style={styles.primaryBtnText}>Save Evidence Locally</Text>
        </TouchableOpacity>
      </View>

      {evidence.length > 0 && (
        <>
          <Text style={[styles.sectionTitle, { color: colors.text }]}>
            Saved Evidence ({evidence.length})
          </Text>
          {evidence.map((ev) => (
            <View
              key={ev.id}
              style={[
                styles.card,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <Image source={{ uri: ev.uri }} style={styles.previewImg} />
              <Text style={[styles.title, { color: colors.text }]}>{ev.roomName}</Text>
              <Text style={[styles.sub, { color: colors.textSecondary }]}>{ev.description}</Text>
              <Text style={[styles.meta, { color: colors.textMuted }]}>
                Uploaded: {ev.uploadedAt}
              </Text>
            </View>
          ))}
        </>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  sectionTitle: { fontSize: 16, fontWeight: '800', marginBottom: 10 },
  selectorRow: { flexDirection: 'row', gap: 8, marginBottom: 12 },
  selectorBtn: { flex: 1, padding: 10, borderRadius: 10, alignItems: 'center' },
  selectorText: { fontSize: 12, fontWeight: '700' },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 16 },
  title: { fontSize: 15, fontWeight: '700' },
  sub: { fontSize: 12, marginTop: 2, marginBottom: 10 },
  meta: { fontSize: 11, marginTop: 4 },
  checkRow: { borderTopWidth: 1, paddingTop: 10, marginTop: 10 },
  checkLabelRow: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  checkbox: {
    width: 20,
    height: 20,
    borderRadius: 6,
    borderWidth: 1.5,
    alignItems: 'center',
    justifyContent: 'center',
  },
  checkMark: { color: '#fff', fontSize: 12, fontWeight: '800' },
  checkLabel: { fontSize: 13, fontWeight: '600', flex: 1 },
  condRow: { flexDirection: 'row', gap: 6, marginTop: 8 },
  condChip: { paddingHorizontal: 8, paddingVertical: 4, borderRadius: 6 },
  condText: { fontSize: 11, fontWeight: '600' },
  privacyBanner: { borderRadius: 10, padding: 12, marginBottom: 12, borderWidth: 1 },
  privacyText: { fontSize: 12, fontWeight: '600' },
  btnRow: { flexDirection: 'row', gap: 10, marginBottom: 12 },
  secondaryBtn: {
    flex: 1,
    borderWidth: 1,
    borderRadius: 10,
    paddingVertical: 10,
    alignItems: 'center',
  },
  secondaryBtnText: { fontWeight: '700', fontSize: 13 },
  previewImg: { width: '100%', height: 170, borderRadius: 10, marginBottom: 12 },
  input: {
    borderWidth: 1,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 9,
    fontSize: 13,
    marginBottom: 10,
  },
  primaryBtn: { borderRadius: 10, paddingVertical: 12, alignItems: 'center' },
  primaryBtnText: { color: '#fff', fontWeight: '700', fontSize: 14 },
});
