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
import type { MobileDeductionCategory, MobileDepositSettlement } from '../types';
import {
  calculateMobileSettlementSummary,
  calculateMobileSettlementTotals,
  canManageSettlements,
  getVisibleSettlements,
} from '../utils/settlementRules';

const CATEGORIES: MobileDeductionCategory[] = [
  'Property Damage',
  'Cleaning',
  'Maintenance',
  'Unpaid Rent',
  'Utility Bills',
  'Other',
];

export function DepositSettlementsScreen() {
  const {
    user,
    theme,
    storageError,
    rentals,
    settlements,
    createSettlement,
    addSettlementDeduction,
    removeSettlementDeduction,
    submitSettlementForReview,
    tenantRespondDeduction,
    ownerRespondSettlementDispute,
    resolveSettlementDeduction,
    finalizeSettlement,
  } = useMobileApp();
  const colors = getThemeColors(theme);

  const [showCreate, setShowCreate] = useState(false);
  const [selectedRentalIdx, setSelectedRentalIdx] = useState(0);
  const [moveOutDate, setMoveOutDate] = useState(new Date().toISOString().slice(0, 10));
  const [notes, setNotes] = useState('');
  const [formError, setFormError] = useState('');

  const [activeDeductionSettlementId, setActiveDeductionSettlementId] = useState<string | null>(
    null
  );
  const [dedTitle, setDedTitle] = useState('');
  const [dedCategory, setDedCategory] = useState<MobileDeductionCategory>('Cleaning');
  const [dedDesc, setDedDesc] = useState('');
  const [dedAmount, setDedAmount] = useState('');
  const [dedEvidenceUri, setDedEvidenceUri] = useState<string | undefined>(undefined);

  const [responseNotes, setResponseNotes] = useState<Record<string, string>>({});
  const [disputeEvidence, setDisputeEvidence] = useState<Record<string, string>>({});
  const [actionErrors, setActionErrors] = useState<Record<string, string>>({});

  const visible = useMemo(
    () => (user ? getVisibleSettlements(settlements, user) : []),
    [settlements, user]
  );
  const summary = useMemo(() => calculateMobileSettlementSummary(visible), [visible]);

  if (!user) return null;
  const isManager = canManageSettlements(user.role);

  const pickImage = async (onPicked: (uri: string) => void) => {
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) {
      Alert.alert('Permission needed', 'Allow photo library access to attach evidence.');
      return;
    }
    const result = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ['images'],
      quality: 0.7,
    });
    if (!result.canceled && result.assets[0]?.uri) {
      onPicked(result.assets[0].uri);
    }
  };

  const handleCreate = () => {
    const rental = rentals[selectedRentalIdx];
    if (!rental) {
      setFormError('No rental available to settle.');
      return;
    }
    const res = createSettlement({
      propertyName: rental.propertyName,
      unitNumber: rental.unitNumber,
      rentalId: rental.id,
      tenantId: rental.tenantId || 'usr-tenant-1',
      tenantName: rental.tenantName,
      securityDeposit: rental.securityDeposit,
      moveOutDate,
      notes,
    });
    if (!res.success) {
      setFormError(res.message || 'Unable to create settlement.');
      return;
    }
    setFormError('');
    setNotes('');
    setShowCreate(false);
    Alert.alert('Created', res.message || 'Settlement created.');
  };

  const handleAddDeduction = (settlementId: string) => {
    const amount = Number(dedAmount);
    const res = addSettlementDeduction(settlementId, {
      title: dedTitle,
      category: dedCategory,
      description: dedDesc,
      amount,
      evidenceUri: dedEvidenceUri,
    });
    if (!res.success) {
      setActionErrors((prev) => ({ ...prev, [settlementId]: res.message || 'Invalid deduction.' }));
      return;
    }
    setActionErrors((prev) => ({ ...prev, [settlementId]: '' }));
    setDedTitle('');
    setDedDesc('');
    setDedAmount('');
    setDedEvidenceUri(undefined);
    setActiveDeductionSettlementId(null);
    Alert.alert('Added', 'Deduction added to settlement.');
  };

  const handleTenantRespond = (
    settlement: MobileDepositSettlement,
    deductionId: string,
    decision: 'Accepted' | 'Disputed'
  ) => {
    const note = responseNotes[deductionId] || '';
    const res = tenantRespondDeduction(
      settlement.id,
      deductionId,
      decision,
      note,
      disputeEvidence[deductionId]
    );
    if (!res.success) {
      setActionErrors((prev) => ({ ...prev, [deductionId]: res.message || 'Unable to save.' }));
      return;
    }
    setActionErrors((prev) => ({ ...prev, [deductionId]: '' }));
    setResponseNotes((prev) => ({ ...prev, [deductionId]: '' }));
    Alert.alert('Saved', res.message || `Deduction marked as ${decision}.`);
  };

  const handleOwnerRespond = (
    settlement: MobileDepositSettlement,
    deductionId: string,
    acceptDispute: boolean
  ) => {
    const note = responseNotes[deductionId] || '';
    const res = ownerRespondSettlementDispute(settlement.id, deductionId, acceptDispute, note);
    if (!res.success) {
      setActionErrors((prev) => ({ ...prev, [deductionId]: res.message || 'Unable to respond.' }));
      return;
    }
    setActionErrors((prev) => ({ ...prev, [deductionId]: '' }));
    setResponseNotes((prev) => ({ ...prev, [deductionId]: '' }));
    Alert.alert('Updated', res.message || 'Response recorded.');
  };

  const getStatusColors = (status: string) => {
    if (status === 'Disputed' || status === 'In Dispute') {
      return { bg: colors.dangerBg, text: colors.dangerText };
    }
    if (status === 'Accepted' || status === 'Resolved' || status === 'Finalized') {
      return { bg: colors.primarySoftBg, text: colors.primarySoftText };
    }
    return { bg: colors.warningBg, text: colors.warningText };
  };

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <Text style={[styles.heading, { color: colors.text }]}>Deposit Settlements</Text>
      <Text style={[styles.subHeading, { color: colors.textMuted }]}>
        Itemized deductions, independent tenant dispute review, and resolution tracking.
      </Text>

      <View
        style={[
          styles.noticeBox,
          { backgroundColor: colors.primarySoftBg, borderColor: colors.primarySoftBorder },
        ]}
      >
        <Text style={[styles.noticeText, { color: colors.primarySoftText }]}>
          Local demo only — no real escrow, payment transfers, or cross-device sync.
        </Text>
      </View>

      {storageError ? (
        <View
          style={[
            styles.noticeBox,
            { backgroundColor: colors.dangerBg, borderColor: colors.dangerBorder },
          ]}
        >
          <Text style={[styles.noticeText, { color: colors.dangerText }]}>{storageError}</Text>
        </View>
      ) : null}

      <View style={styles.kpiGrid}>
        {[
          { label: 'Total Deposits', value: `$${summary.totalDeposits.toLocaleString()}` },
          { label: 'Deductions', value: `$${summary.totalDeductions.toLocaleString()}` },
          { label: 'Refundable', value: `$${summary.totalRefundable.toLocaleString()}` },
          { label: 'Pending Reviews', value: String(summary.pendingReviews) },
          { label: 'Active Disputes', value: String(summary.activeDisputes) },
          { label: 'Resolved', value: String(summary.resolvedDisputes) },
        ].map((kpi) => (
          <View
            key={kpi.label}
            style={[styles.kpiCard, { backgroundColor: colors.surface, borderColor: colors.border }]}
          >
            <Text style={[styles.kpiLabel, { color: colors.textMuted }]}>{kpi.label}</Text>
            <Text style={[styles.kpiValue, { color: colors.text }]}>{kpi.value}</Text>
          </View>
        ))}
      </View>

      {isManager ? (
        <TouchableOpacity
          style={[styles.primaryBtn, { backgroundColor: colors.primary, marginBottom: 14 }]}
          onPress={() => setShowCreate((v) => !v)}
        >
          <Text style={styles.primaryBtnText}>
            {showCreate ? 'Close Settlement Form' : '+ Create Deposit Settlement'}
          </Text>
        </TouchableOpacity>
      ) : null}

      {showCreate && isManager ? (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <Text style={[styles.cardTitle, { color: colors.text }]}>New Settlement</Text>
          <Text style={[styles.fieldLabel, { color: colors.textSecondary }]}>Select Rental</Text>
          <View style={styles.pillRow}>
            {rentals.map((r, idx) => (
              <TouchableOpacity
                key={r.id}
                onPress={() => setSelectedRentalIdx(idx)}
                style={[
                  styles.pill,
                  {
                    backgroundColor:
                      selectedRentalIdx === idx ? colors.primarySoftBg : colors.surfaceMuted,
                    borderColor: selectedRentalIdx === idx ? colors.primary : colors.border,
                  },
                ]}
              >
                <Text
                  style={{
                    fontSize: 11,
                    fontWeight: '600',
                    color: selectedRentalIdx === idx ? colors.primarySoftText : colors.textSecondary,
                  }}
                >
                  {r.propertyName} ({r.unitNumber})
                </Text>
              </TouchableOpacity>
            ))}
          </View>
          <Text style={[styles.fieldLabel, { color: colors.textSecondary }]}>
            Move-Out Date (YYYY-MM-DD)
          </Text>
          <TextInput
            value={moveOutDate}
            onChangeText={setMoveOutDate}
            style={[
              styles.input,
              {
                backgroundColor: colors.inputBg,
                borderColor: colors.inputBorder,
                color: colors.text,
              },
            ]}
          />
          <Text style={[styles.fieldLabel, { color: colors.textSecondary }]}>Notes</Text>
          <TextInput
            value={notes}
            onChangeText={setNotes}
            placeholder="Optional settlement notes..."
            placeholderTextColor={colors.textMuted}
            style={[
              styles.input,
              {
                backgroundColor: colors.inputBg,
                borderColor: colors.inputBorder,
                color: colors.text,
              },
            ]}
          />
          {formError ? (
            <Text style={[styles.errorText, { color: colors.dangerText }]}>{formError}</Text>
          ) : null}
          <TouchableOpacity
            style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
            onPress={handleCreate}
          >
            <Text style={styles.primaryBtnText}>Save Settlement Draft</Text>
          </TouchableOpacity>
        </View>
      ) : null}

      {visible.length === 0 ? (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <Text style={[styles.cardSub, { color: colors.textMuted, textAlign: 'center' }]}>
            No deposit settlements available for your account.
          </Text>
        </View>
      ) : (
        visible.map((s) => {
          const totals = calculateMobileSettlementTotals(s);
          const badge = getStatusColors(s.status);
          return (
            <View
              key={s.id}
              style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}
            >
              <View style={styles.rowBetween}>
                <View style={{ flex: 1, marginRight: 8 }}>
                  <Text style={[styles.cardTitle, { color: colors.text }]}>
                    {s.propertyName} — {s.unitNumber}
                  </Text>
                  <Text style={[styles.cardSub, { color: colors.textSecondary }]}>
                    Tenant: {s.tenantName} • Move-out: {s.moveOutDate}
                  </Text>
                </View>
                <View style={[styles.badge, { backgroundColor: badge.bg }]}>
                  <Text style={[styles.badgeText, { color: badge.text }]}>{s.status}</Text>
                </View>
              </View>

              <View
                style={[
                  styles.totalsBar,
                  { backgroundColor: colors.surfaceMuted, borderColor: colors.border },
                ]}
              >
                <View>
                  <Text style={[styles.smallLabel, { color: colors.textMuted }]}>Deposit</Text>
                  <Text style={[styles.smallVal, { color: colors.text }]}>
                    ${s.securityDeposit.toLocaleString()}
                  </Text>
                </View>
                <View>
                  <Text style={[styles.smallLabel, { color: colors.textMuted }]}>Deductions</Text>
                  <Text style={[styles.smallVal, { color: colors.dangerText }]}>
                    ${totals.totalDeductions.toLocaleString()}
                  </Text>
                </View>
                <View>
                  <Text style={[styles.smallLabel, { color: colors.textMuted }]}>Refundable</Text>
                  <Text style={[styles.smallVal, { color: colors.primarySoftText }]}>
                    ${totals.refundableAmount.toLocaleString()}
                  </Text>
                </View>
              </View>

              {s.deductions.map((d) => {
                const dBadge = getStatusColors(d.status);
                return (
                  <View
                    key={d.id}
                    style={[
                      styles.deductionBox,
                      { borderColor: colors.border, backgroundColor: colors.bg },
                    ]}
                  >
                    <View style={styles.rowBetween}>
                      <Text style={[styles.dedTitle, { color: colors.text, flex: 1 }]}>
                        {d.title} (${d.amount})
                      </Text>
                      <View style={[styles.badge, { backgroundColor: dBadge.bg }]}>
                        <Text style={[styles.badgeText, { color: dBadge.text }]}>{d.status}</Text>
                      </View>
                    </View>
                    <Text style={[styles.smallLabel, { color: colors.textMuted, marginTop: 2 }]}>
                      {d.category} {d.description ? `• ${d.description}` : ''}
                    </Text>

                    {d.evidenceUri ? (
                      <Image source={{ uri: d.evidenceUri }} style={styles.thumb} />
                    ) : null}

                    {d.disputeReason ? (
                      <Text style={[styles.noteLine, { color: colors.dangerText }]}>
                        Tenant dispute: {d.disputeReason}
                      </Text>
                    ) : null}
                    {d.disputeEvidenceUri ? (
                      <Image source={{ uri: d.disputeEvidenceUri }} style={styles.thumb} />
                    ) : null}
                    {d.ownerResponse ? (
                      <Text style={[styles.noteLine, { color: colors.primarySoftText }]}>
                        Owner response: {d.ownerResponse}
                      </Text>
                    ) : null}

                    {s.status !== 'Finalized' && user.role === 'tenant' && (
                      <View style={{ marginTop: 8 }}>
                        <TextInput
                          value={responseNotes[d.id] || ''}
                          onChangeText={(txt) =>
                            setResponseNotes((prev) => ({ ...prev, [d.id]: txt }))
                          }
                          placeholder="Dispute reason (required to dispute)"
                          placeholderTextColor={colors.textMuted}
                          style={[
                            styles.input,
                            {
                              backgroundColor: colors.inputBg,
                              borderColor: colors.inputBorder,
                              color: colors.text,
                              marginBottom: 6,
                            },
                          ]}
                        />
                        <View style={styles.actionRow}>
                          <TouchableOpacity
                            style={[styles.smallBtn, { backgroundColor: colors.primary }]}
                            onPress={() => handleTenantRespond(s, d.id, 'Accepted')}
                          >
                            <Text style={styles.smallBtnText}>Accept</Text>
                          </TouchableOpacity>
                          <TouchableOpacity
                            style={[styles.smallBtn, { backgroundColor: colors.dangerText }]}
                            onPress={() => handleTenantRespond(s, d.id, 'Disputed')}
                          >
                            <Text style={styles.smallBtnText}>Dispute</Text>
                          </TouchableOpacity>
                          <TouchableOpacity
                            style={[
                              styles.smallBtn,
                              { backgroundColor: colors.surfaceMuted, borderWidth: 1, borderColor: colors.border },
                            ]}
                            onPress={() =>
                              pickImage((uri) =>
                                setDisputeEvidence((prev) => ({ ...prev, [d.id]: uri }))
                              )
                            }
                          >
                            <Text style={{ color: colors.text, fontSize: 11, fontWeight: '700' }}>
                              Evidence
                            </Text>
                          </TouchableOpacity>
                        </View>
                      </View>
                    )}

                    {s.status !== 'Finalized' && isManager && (
                      <View style={{ marginTop: 8 }}>
                        {d.status === 'Disputed' ? (
                          <>
                            <TextInput
                              value={responseNotes[d.id] || ''}
                              onChangeText={(txt) =>
                                setResponseNotes((prev) => ({ ...prev, [d.id]: txt }))
                              }
                              placeholder="Response / explanation"
                              placeholderTextColor={colors.textMuted}
                              style={[
                                styles.input,
                                {
                                  backgroundColor: colors.inputBg,
                                  borderColor: colors.inputBorder,
                                  color: colors.text,
                                  marginBottom: 6,
                                },
                              ]}
                            />
                            <View style={styles.actionRow}>
                              <TouchableOpacity
                                style={[styles.smallBtn, { backgroundColor: colors.primary }]}
                                onPress={() => handleOwnerRespond(s, d.id, true)}
                              >
                                <Text style={styles.smallBtnText}>Accept & Waive</Text>
                              </TouchableOpacity>
                              <TouchableOpacity
                                style={[styles.smallBtn, { backgroundColor: colors.dangerText }]}
                                onPress={() => handleOwnerRespond(s, d.id, false)}
                              >
                                <Text style={styles.smallBtnText}>Reject Dispute</Text>
                              </TouchableOpacity>
                            </View>
                          </>
                        ) : (
                          <View style={styles.actionRow}>
                            {d.status !== 'Resolved' ? (
                              <TouchableOpacity
                                style={[styles.smallBtn, { backgroundColor: colors.primary }]}
                                onPress={() => {
                                  const res = resolveSettlementDeduction(s.id, d.id);
                                  if (!res.success) {
                                    Alert.alert('Error', res.message || 'Could not resolve.');
                                  }
                                }}
                              >
                                <Text style={styles.smallBtnText}>Mark Resolved</Text>
                              </TouchableOpacity>
                            ) : null}
                            <TouchableOpacity
                              style={[
                                styles.smallBtn,
                                { backgroundColor: colors.dangerBg, borderWidth: 1, borderColor: colors.dangerBorder },
                              ]}
                              onPress={() => removeSettlementDeduction(s.id, d.id)}
                            >
                              <Text style={{ color: colors.dangerText, fontSize: 11, fontWeight: '700' }}>
                                Remove
                              </Text>
                            </TouchableOpacity>
                          </View>
                        )}
                      </View>
                    )}

                    {actionErrors[d.id] ? (
                      <Text style={[styles.errorText, { color: colors.dangerText }]}>
                        {actionErrors[d.id]}
                      </Text>
                    ) : null}
                  </View>
                );
              })}

              {actionErrors[s.id] ? (
                <Text style={[styles.errorText, { color: colors.dangerText }]}>
                  {actionErrors[s.id]}
                </Text>
              ) : null}

              {isManager && s.status !== 'Finalized' ? (
                <View style={{ marginTop: 10 }}>
                  {activeDeductionSettlementId === s.id ? (
                    <View
                      style={[
                        styles.deductionBox,
                        { backgroundColor: colors.surfaceMuted, borderColor: colors.border },
                      ]}
                    >
                      <Text style={[styles.dedTitle, { color: colors.text, marginBottom: 6 }]}>
                        Add Deduction
                      </Text>
                      <TextInput
                        value={dedTitle}
                        onChangeText={setDedTitle}
                        placeholder="Title (e.g. Carpet Cleaning)"
                        placeholderTextColor={colors.textMuted}
                        style={[
                          styles.input,
                          {
                            backgroundColor: colors.inputBg,
                            borderColor: colors.inputBorder,
                            color: colors.text,
                          },
                        ]}
                      />
                      <View style={styles.pillRow}>
                        {CATEGORIES.map((cat) => (
                          <TouchableOpacity
                            key={cat}
                            onPress={() => setDedCategory(cat)}
                            style={[
                              styles.pill,
                              {
                                backgroundColor:
                                  dedCategory === cat ? colors.primarySoftBg : colors.surface,
                                borderColor: dedCategory === cat ? colors.primary : colors.border,
                              },
                            ]}
                          >
                            <Text
                              style={{
                                fontSize: 10,
                                fontWeight: '600',
                                color:
                                  dedCategory === cat ? colors.primarySoftText : colors.textMuted,
                              }}
                            >
                              {cat}
                            </Text>
                          </TouchableOpacity>
                        ))}
                      </View>
                      <TextInput
                        value={dedDesc}
                        onChangeText={setDedDesc}
                        placeholder="Description"
                        placeholderTextColor={colors.textMuted}
                        style={[
                          styles.input,
                          {
                            backgroundColor: colors.inputBg,
                            borderColor: colors.inputBorder,
                            color: colors.text,
                          },
                        ]}
                      />
                      <TextInput
                        value={dedAmount}
                        onChangeText={setDedAmount}
                        keyboardType="numeric"
                        placeholder="Amount ($)"
                        placeholderTextColor={colors.textMuted}
                        style={[
                          styles.input,
                          {
                            backgroundColor: colors.inputBg,
                            borderColor: colors.inputBorder,
                            color: colors.text,
                          },
                        ]}
                      />
                      <View style={styles.actionRow}>
                        <TouchableOpacity
                          style={[styles.smallBtn, { backgroundColor: colors.primary }]}
                          onPress={() => handleAddDeduction(s.id)}
                        >
                          <Text style={styles.smallBtnText}>Save Deduction</Text>
                        </TouchableOpacity>
                        <TouchableOpacity
                          style={[
                            styles.smallBtn,
                            { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
                          ]}
                          onPress={() => pickImage((uri) => setDedEvidenceUri(uri))}
                        >
                          <Text style={{ color: colors.text, fontSize: 11, fontWeight: '700' }}>
                            {dedEvidenceUri ? 'Photo Attached' : 'Attach Photo'}
                          </Text>
                        </TouchableOpacity>
                        <TouchableOpacity
                          style={[
                            styles.smallBtn,
                            { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
                          ]}
                          onPress={() => setActiveDeductionSettlementId(null)}
                        >
                          <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '700' }}>
                            Cancel
                          </Text>
                        </TouchableOpacity>
                      </View>
                    </View>
                  ) : (
                    <View style={styles.actionRow}>
                      <TouchableOpacity
                        style={[styles.smallBtn, { backgroundColor: colors.primary }]}
                        onPress={() => setActiveDeductionSettlementId(s.id)}
                      >
                        <Text style={styles.smallBtnText}>+ Deduction</Text>
                      </TouchableOpacity>
                      {s.status === 'Draft' ? (
                        <TouchableOpacity
                          style={[
                            styles.smallBtn,
                            { backgroundColor: colors.primarySoftBg, borderWidth: 1, borderColor: colors.primarySoftBorder },
                          ]}
                          onPress={() => submitSettlementForReview(s.id)}
                        >
                          <Text style={{ color: colors.primarySoftText, fontSize: 11, fontWeight: '700' }}>
                            Submit Review
                          </Text>
                        </TouchableOpacity>
                      ) : null}
                      <TouchableOpacity
                        style={[
                          styles.smallBtn,
                          { backgroundColor: colors.surfaceMuted, borderWidth: 1, borderColor: colors.border },
                        ]}
                        onPress={() => {
                          const res = finalizeSettlement(s.id);
                          if (!res.success) {
                            Alert.alert('Cannot Finalize', res.message || 'Check disputes.');
                          } else {
                            Alert.alert('Finalized', res.message || 'Settlement finalized.');
                          }
                        }}
                      >
                        <Text style={{ color: colors.text, fontSize: 11, fontWeight: '700' }}>
                          Finalize
                        </Text>
                      </TouchableOpacity>
                    </View>
                  )}
                </View>
              ) : null}
            </View>
          );
        })
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16, paddingBottom: 32 },
  heading: { fontSize: 22, fontWeight: '800' },
  subHeading: { fontSize: 12, marginTop: 2, marginBottom: 12 },
  noticeBox: { borderRadius: 10, padding: 10, borderWidth: 1, marginBottom: 12 },
  noticeText: { fontSize: 11, fontWeight: '600' },
  kpiGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginBottom: 14 },
  kpiCard: { width: '31%', borderRadius: 10, padding: 10, borderWidth: 1 },
  kpiLabel: { fontSize: 10, fontWeight: '600' },
  kpiValue: { fontSize: 15, fontWeight: '800', marginTop: 2 },
  primaryBtn: { borderRadius: 10, paddingVertical: 11, alignItems: 'center' },
  primaryBtnText: { color: '#fff', fontWeight: '700', fontSize: 13 },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 12 },
  cardTitle: { fontSize: 14, fontWeight: '700' },
  cardSub: { fontSize: 11, marginTop: 2 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  badge: { borderRadius: 99, paddingHorizontal: 8, paddingVertical: 3 },
  badgeText: { fontSize: 10, fontWeight: '700' },
  totalsBar: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    borderRadius: 8,
    padding: 10,
    borderWidth: 1,
    marginVertical: 10,
  },
  smallLabel: { fontSize: 10 },
  smallVal: { fontSize: 13, fontWeight: '800', marginTop: 1 },
  deductionBox: { borderRadius: 8, padding: 10, borderWidth: 1, marginTop: 8 },
  dedTitle: { fontSize: 12, fontWeight: '700' },
  noteLine: { fontSize: 11, fontWeight: '600', marginTop: 4 },
  thumb: { width: 90, height: 64, borderRadius: 6, marginTop: 6 },
  fieldLabel: { fontSize: 11, fontWeight: '600', marginBottom: 4, marginTop: 6 },
  input: {
    borderWidth: 1,
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
    fontSize: 12,
    marginBottom: 8,
  },
  pillRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 6, marginBottom: 8 },
  pill: { borderWidth: 1, borderRadius: 99, paddingHorizontal: 8, paddingVertical: 4 },
  actionRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  smallBtn: { borderRadius: 8, paddingHorizontal: 10, paddingVertical: 7 },
  smallBtnText: { color: '#fff', fontSize: 11, fontWeight: '700' },
  errorText: { fontSize: 11, fontWeight: '600', marginTop: 4 },
});
