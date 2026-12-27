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
import type { DepositClaimStatus, MobileDepositClaim } from '../types';
import {
  calculateDepositSummary,
  canManageDepositClaims,
  getVisibleDepositClaims,
} from '../utils/depositRules';

export function DepositProtectionScreen() {
  const {
    user,
    theme,
    storageError,
    rentals,
    evidence,
    depositClaims,
    respondToDepositClaim,
    updateDepositClaimStatus,
  } = useMobileApp();
  const colors = getThemeColors(theme);

  const [expandedClaimId, setExpandedClaimId] = useState<string | null>(null);
  const [noteByClaim, setNoteByClaim] = useState<Record<string, string>>({});
  const [errorByClaim, setErrorByClaim] = useState<Record<string, string>>({});

  const visibleClaims = useMemo(
    () => (user ? getVisibleDepositClaims(depositClaims, user) : []),
    [depositClaims, user]
  );

  const summary = useMemo(
    () =>
      user
        ? calculateDepositSummary(rentals, depositClaims, user)
        : {
            totalSecurityDeposits: 0,
            activeClaimed: 0,
            disputedAmount: 0,
            refundableBalance: 0,
            deductionPct: 0,
          },
    [rentals, depositClaims, user]
  );

  if (!user) return null;

  const isManager = canManageDepositClaims(user.role);

  const handleTenantAction = (claim: MobileDepositClaim, decision: 'Approved' | 'Disputed') => {
    const note = noteByClaim[claim.id] || '';
    const res = respondToDepositClaim(claim.id, decision, note);
    if (!res.success) {
      setErrorByClaim((prev) => ({
        ...prev,
        [claim.id]: res.message || 'Unable to submit response.',
      }));
      return;
    }
    setErrorByClaim((prev) => ({ ...prev, [claim.id]: '' }));
    setNoteByClaim((prev) => ({ ...prev, [claim.id]: '' }));
    Alert.alert('Recorded', res.message || `Claim marked as ${decision}.`);
  };

  const handleManagerAction = (
    claim: MobileDepositClaim,
    status: Exclude<DepositClaimStatus, 'Proposed'>
  ) => {
    const note = noteByClaim[claim.id] || '';
    const res = updateDepositClaimStatus(claim.id, status, note);
    if (!res.success) {
      setErrorByClaim((prev) => ({
        ...prev,
        [claim.id]: res.message || 'Unable to update status.',
      }));
      return;
    }
    setErrorByClaim((prev) => ({ ...prev, [claim.id]: '' }));
    setNoteByClaim((prev) => ({ ...prev, [claim.id]: '' }));
    Alert.alert('Updated', res.message || `Claim marked as ${status}.`);
  };

  const getStatusStyle = (status: DepositClaimStatus) => {
    if (status === 'Disputed' || status === 'Rejected') {
      return { bg: colors.dangerBg, text: colors.dangerText };
    }
    if (status === 'Approved' || status === 'Settled') {
      return { bg: colors.primarySoftBg, text: colors.primarySoftText };
    }
    return { bg: colors.warningBg, text: colors.warningText };
  };

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <Text style={[styles.heading, { color: colors.text }]}>Deposit Protection</Text>
      <Text style={[styles.subHeading, { color: colors.textMuted }]}>
        Security deposit overview, evidence-linked claims, and demo resolution workflow.
      </Text>

      <View
        style={[
          styles.noticeBox,
          { backgroundColor: colors.primarySoftBg, borderColor: colors.primarySoftBorder },
        ]}
      >
        <Text style={[styles.noticeText, { color: colors.primarySoftText }]}>
          Demo Ledger Notice: Claims and balances are stored locally in AsyncStorage. No real
          escrow, payment processing, or legal guarantee is provided.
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

      {/* Deposit Overview KPIs */}
      <View style={styles.grid}>
        <View
          style={[styles.statCard, { backgroundColor: colors.surface, borderColor: colors.border }]}
        >
          <Text style={[styles.statLabel, { color: colors.textMuted }]}>Security Deposits</Text>
          <Text style={[styles.statVal, { color: colors.text }]}>
            ${summary.totalSecurityDeposits.toLocaleString()}
          </Text>
        </View>
        <View
          style={[styles.statCard, { backgroundColor: colors.surface, borderColor: colors.border }]}
        >
          <Text style={[styles.statLabel, { color: colors.textMuted }]}>Active Claims</Text>
          <Text style={[styles.statVal, { color: colors.primarySoftText }]}>
            ${summary.activeClaimed.toLocaleString()}
          </Text>
        </View>
        <View
          style={[styles.statCard, { backgroundColor: colors.surface, borderColor: colors.border }]}
        >
          <Text style={[styles.statLabel, { color: colors.textMuted }]}>Disputed</Text>
          <Text style={[styles.statVal, { color: colors.dangerText }]}>
            ${summary.disputedAmount.toLocaleString()}
          </Text>
        </View>
        <View
          style={[styles.statCard, { backgroundColor: colors.surface, borderColor: colors.border }]}
        >
          <Text style={[styles.statLabel, { color: colors.textMuted }]}>Refundable Balance</Text>
          <Text style={[styles.statVal, { color: colors.text }]}>
            ${summary.refundableBalance.toLocaleString()}
          </Text>
        </View>
      </View>

      {/* Protection Progress Bar */}
      <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
        <View style={styles.rowBetween}>
          <Text style={[styles.metaStrong, { color: colors.text }]}>Claims vs Total Deposit</Text>
          <Text style={[styles.metaStrong, { color: colors.primarySoftText }]}>
            {summary.deductionPct}% claimed
          </Text>
        </View>
        <View style={[styles.progressTrack, { backgroundColor: colors.surfaceMuted }]}>
          <View
            style={[
              styles.progressFill,
              {
                backgroundColor: colors.primary,
                width: `${summary.deductionPct}%`,
              },
            ]}
          />
        </View>
      </View>

      {/* Claims List */}
      <Text style={[styles.sectionTitle, { color: colors.text }]}>
        Deposit Claims ({visibleClaims.length})
      </Text>

      {visibleClaims.length === 0 ? (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <Text style={[styles.title, { color: colors.text }]}>No deposit claims</Text>
          <Text style={[styles.sub, { color: colors.textMuted }]}>
            Your security deposit currently has no active claims recorded locally.
          </Text>
        </View>
      ) : (
        visibleClaims.map((claim) => {
          const badgeColors = getStatusStyle(claim.status);
          const isExpanded = expandedClaimId === claim.id;
          const matchingEvidence = evidence.filter(
            (ev) =>
              ev.inspectionTitle === claim.inspectionTitle ||
              ev.roomName.toLowerCase() === claim.roomName.toLowerCase()
          );

          return (
            <View
              key={claim.id}
              style={[
                styles.card,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <View style={styles.rowBetween}>
                <Text style={[styles.title, { color: colors.text }]}>{claim.title}</Text>
                <Text
                  style={[
                    styles.badge,
                    { backgroundColor: badgeColors.bg, color: badgeColors.text },
                  ]}
                >
                  {claim.status}
                </Text>
              </View>

              <Text style={[styles.sub, { color: colors.textSecondary }]}>
                {claim.propertyName} ({claim.unitNumber}) • Tenant: {claim.tenantName}
              </Text>
              <Text style={[styles.amountText, { color: colors.text }]}>
                ${claim.amount.toLocaleString()} • {claim.roomName}
              </Text>
              <Text style={[styles.desc, { color: colors.textSecondary }]}>
                {claim.description}
              </Text>

              {claim.inspectionTitle ? (
                <Text style={[styles.meta, { color: colors.textMuted }]}>
                  Inspection: {claim.inspectionTitle}
                </Text>
              ) : null}

              {claim.evidenceRefs.length > 0 ? (
                <Text style={[styles.meta, { color: colors.textMuted }]}>
                  Evidence ref: {claim.evidenceRefs.join(', ')}
                </Text>
              ) : null}

              {matchingEvidence.length > 0 && (
                <ScrollView
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  style={styles.thumbRow}
                >
                  {matchingEvidence.map((ev) => (
                    <Image key={ev.id} source={{ uri: ev.uri }} style={styles.thumb} />
                  ))}
                </ScrollView>
              )}

              <Text style={[styles.meta, { color: colors.textMuted }]}>
                Updated: {claim.updatedAt} • {claim.history.length} audit event(s)
              </Text>

              <TouchableOpacity
                onPress={() => setExpandedClaimId(isExpanded ? null : claim.id)}
                accessibilityLabel={isExpanded ? 'Hide claim details' : 'Review claim details'}
                style={[
                  styles.toggleBtn,
                  { backgroundColor: colors.surfaceMuted, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.toggleBtnText, { color: colors.primarySoftText }]}>
                  {isExpanded ? 'Hide History & Actions ▲' : 'History & Actions ▼'}
                </Text>
              </TouchableOpacity>

              {isExpanded && (
                <View style={[styles.expandedBox, { borderTopColor: colors.border }]}>
                  {errorByClaim[claim.id] ? (
                    <Text style={[styles.errorText, { color: colors.dangerText }]}>
                      {errorByClaim[claim.id]}
                    </Text>
                  ) : null}

                  {/* Tenant Response */}
                  {user.role === 'tenant' &&
                    claim.status !== 'Settled' &&
                    claim.status !== 'Rejected' && (
                      <View style={styles.actionSection}>
                        <TextInput
                          style={[
                            styles.input,
                            {
                              backgroundColor: colors.inputBg,
                              borderColor: colors.inputBorder,
                              color: colors.text,
                            },
                          ]}
                          placeholder="Note or required dispute reason..."
                          placeholderTextColor={colors.textMuted}
                          value={noteByClaim[claim.id] || ''}
                          onChangeText={(text) =>
                            setNoteByClaim((prev) => ({ ...prev, [claim.id]: text }))
                          }
                        />
                        <View style={styles.btnRow}>
                          <TouchableOpacity
                            style={[
                              styles.outlineBtn,
                              {
                                backgroundColor: colors.dangerBg,
                                borderColor: colors.dangerBorder,
                              },
                            ]}
                            onPress={() => handleTenantAction(claim, 'Disputed')}
                          >
                            <Text style={[styles.outlineBtnText, { color: colors.dangerText }]}>
                              Dispute
                            </Text>
                          </TouchableOpacity>
                          <TouchableOpacity
                            style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
                            onPress={() => handleTenantAction(claim, 'Approved')}
                          >
                            <Text style={styles.primaryBtnText}>Accept Claim</Text>
                          </TouchableOpacity>
                        </View>
                      </View>
                    )}

                  {/* Owner / Manager / Admin Resolution */}
                  {isManager && claim.status !== 'Settled' && (
                    <View style={styles.actionSection}>
                      <TextInput
                        style={[
                          styles.input,
                          {
                            backgroundColor: colors.inputBg,
                            borderColor: colors.inputBorder,
                            color: colors.text,
                          },
                        ]}
                        placeholder="Resolution note (optional)..."
                        placeholderTextColor={colors.textMuted}
                        value={noteByClaim[claim.id] || ''}
                        onChangeText={(text) =>
                          setNoteByClaim((prev) => ({ ...prev, [claim.id]: text }))
                        }
                      />
                      <View style={styles.btnRow}>
                        <TouchableOpacity
                          style={[
                            styles.outlineBtn,
                            {
                              backgroundColor: colors.dangerBg,
                              borderColor: colors.dangerBorder,
                            },
                          ]}
                          onPress={() => handleManagerAction(claim, 'Rejected')}
                        >
                          <Text style={[styles.outlineBtnText, { color: colors.dangerText }]}>
                            Reject
                          </Text>
                        </TouchableOpacity>
                        <TouchableOpacity
                          style={[
                            styles.outlineBtn,
                            {
                              backgroundColor: colors.primarySoftBg,
                              borderColor: colors.primarySoftBorder,
                            },
                          ]}
                          onPress={() => handleManagerAction(claim, 'Approved')}
                        >
                          <Text style={[styles.outlineBtnText, { color: colors.primarySoftText }]}>
                            Approve
                          </Text>
                        </TouchableOpacity>
                        <TouchableOpacity
                          style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
                          onPress={() => handleManagerAction(claim, 'Settled')}
                        >
                          <Text style={styles.primaryBtnText}>Settle</Text>
                        </TouchableOpacity>
                      </View>
                    </View>
                  )}

                  {claim.status === 'Settled' && (
                    <Text style={[styles.meta, { color: colors.textMuted, marginBottom: 8 }]}>
                      This claim is settled and locked from further changes.
                    </Text>
                  )}

                  {/* Audit Trail */}
                  <Text style={[styles.auditHeader, { color: colors.textMuted }]}>
                    Audit History
                  </Text>
                  {claim.history.map((ev) => (
                    <View
                      key={ev.id}
                      style={[
                        styles.auditRow,
                        { backgroundColor: colors.surfaceMuted, borderColor: colors.border },
                      ]}
                    >
                      <Text style={[styles.auditAction, { color: colors.text }]}>{ev.action}</Text>
                      <Text style={[styles.meta, { color: colors.textMuted }]}>
                        {ev.actorName} ({ev.actorRole}) • {ev.timestamp}
                      </Text>
                      {ev.note ? (
                        <Text style={[styles.auditNote, { color: colors.textSecondary }]}>
                          {ev.note}
                        </Text>
                      ) : null}
                    </View>
                  ))}
                </View>
              )}
            </View>
          );
        })
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  heading: { fontSize: 22, fontWeight: '800' },
  subHeading: { fontSize: 12, marginTop: 2, marginBottom: 12 },
  noticeBox: { borderWidth: 1, borderRadius: 10, padding: 10, marginBottom: 12 },
  noticeText: { fontSize: 11, fontWeight: '600', lineHeight: 16 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 10, marginBottom: 12 },
  statCard: { width: '48%', borderRadius: 12, padding: 12, borderWidth: 1 },
  statLabel: { fontSize: 11, fontWeight: '600' },
  statVal: { fontSize: 20, fontWeight: '800', marginTop: 4 },
  sectionTitle: { fontSize: 16, fontWeight: '800', marginBottom: 10, marginTop: 4 },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 12 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: 8 },
  title: { fontSize: 14, fontWeight: '700', flex: 1 },
  badge: { fontSize: 11, fontWeight: '700', paddingHorizontal: 8, paddingVertical: 3, borderRadius: 99 },
  sub: { fontSize: 12, marginTop: 4 },
  amountText: { fontSize: 15, fontWeight: '800', marginTop: 6 },
  desc: { fontSize: 12, marginTop: 4, lineHeight: 17 },
  meta: { fontSize: 11, marginTop: 4 },
  metaStrong: { fontSize: 12, fontWeight: '700' },
  progressTrack: { height: 8, borderRadius: 99, overflow: 'hidden', marginTop: 8 },
  progressFill: { height: '100%', borderRadius: 99 },
  thumbRow: { flexDirection: 'row', marginTop: 8 },
  thumb: { width: 72, height: 54, borderRadius: 8, marginRight: 8 },
  toggleBtn: {
    marginTop: 10,
    borderWidth: 1,
    borderRadius: 8,
    paddingVertical: 8,
    alignItems: 'center',
  },
  toggleBtnText: { fontSize: 12, fontWeight: '700' },
  expandedBox: { marginTop: 10, paddingTop: 10, borderTopWidth: 1 },
  actionSection: { marginBottom: 10 },
  input: {
    borderWidth: 1,
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
    fontSize: 12,
    marginBottom: 8,
  },
  btnRow: { flexDirection: 'row', gap: 8 },
  outlineBtn: {
    flex: 1,
    borderWidth: 1,
    borderRadius: 8,
    paddingVertical: 9,
    alignItems: 'center',
  },
  outlineBtnText: { fontSize: 12, fontWeight: '700' },
  primaryBtn: { flex: 1, borderRadius: 8, paddingVertical: 9, alignItems: 'center' },
  primaryBtnText: { color: '#fff', fontSize: 12, fontWeight: '700' },
  errorText: { fontSize: 12, fontWeight: '600', marginBottom: 8 },
  auditHeader: { fontSize: 11, fontWeight: '700', textTransform: 'uppercase', marginBottom: 6 },
  auditRow: { borderWidth: 1, borderRadius: 8, padding: 8, marginBottom: 6 },
  auditAction: { fontSize: 12, fontWeight: '700' },
  auditNote: { fontSize: 11, marginTop: 2, fontStyle: 'italic' },
});
