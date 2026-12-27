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
import {
  canManageMobileAgreements,
  resolveMobileAgreementStatus,
} from '../utils/agreementRules';

export function AgreementsScreen() {
  const { user, theme, agreements, properties, createAgreement, submitAgreement, signAgreement } =
    useMobileApp();
  const colors = getThemeColors(theme);

  const [title, setTitle] = useState('');
  const [unitNumber, setUnitNumber] = useState('Unit 2B');
  const [monthlyRent, setMonthlyRent] = useState(String(properties[0]?.monthlyRent || 2250));
  const [securityDeposit, setSecurityDeposit] = useState(String(properties[0]?.monthlyRent || 2250));
  const [startDate, setStartDate] = useState('2027-01-01');
  const [endDate, setEndDate] = useState('2027-12-31');
  const [terms, setTerms] = useState('Standard 12-month lease with RENTSAFE inspection records.');
  const [sigInputs, setSigInputs] = useState<Record<string, string>>({});
  const [showForm, setShowForm] = useState(false);

  if (!user) return null;
  const canManage = canManageMobileAgreements(user);

  const handleCreate = () => {
    const prop = properties[0];
    const res = createAgreement({
      title: title.trim() || `${prop?.name || 'Property'} — Lease Agreement`,
      propertyName: prop?.name || 'Oakwood Residences',
      propertyAddress: prop ? `${prop.address}, ${prop.city}` : 'Austin, TX',
      unitNumber,
      monthlyRent: Number(monthlyRent),
      securityDeposit: Number(securityDeposit),
      startDate,
      endDate,
      paymentDueDay: 1,
      terms,
    });
    if (!res.success) {
      Alert.alert('Validation Error', res.message || 'Unable to create draft.');
      return;
    }
    setTitle('');
    setShowForm(false);
    Alert.alert('Created', res.message || 'Draft agreement created.');
  };

  return (
    <ScrollView
      style={{ flex: 1, backgroundColor: colors.bg }}
      contentContainerStyle={styles.container}
    >
      <View style={styles.rowBetween}>
        <Text style={[styles.heading, { color: colors.text }]}>Rental Agreements</Text>
        {canManage && (
          <TouchableOpacity
            style={[styles.smallBtn, { backgroundColor: colors.primary }]}
            onPress={() => setShowForm((s) => !s)}
          >
            <Text style={styles.smallBtnText}>{showForm ? 'Close' : '+ New'}</Text>
          </TouchableOpacity>
        )}
      </View>

      <View
        style={[
          styles.notice,
          { backgroundColor: colors.primarySoftBg, borderColor: colors.primarySoftBorder },
        ]}
      >
        <Text style={[styles.noticeText, { color: colors.primarySoftText }]}>
          Demo E-Signature Notice: Signatures are stored locally in AsyncStorage. This is not a
          legally certified electronic signature service.
        </Text>
      </View>

      {showForm && canManage && (
        <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
          <Text style={[styles.title, { color: colors.text }]}>Create Draft Agreement</Text>
          <TextInput
            style={[styles.input, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
            placeholder="Agreement Title"
            placeholderTextColor={colors.textMuted}
            value={title}
            onChangeText={setTitle}
          />
          <TextInput
            style={[styles.input, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
            placeholder="Unit Number"
            placeholderTextColor={colors.textMuted}
            value={unitNumber}
            onChangeText={setUnitNumber}
          />
          <View style={styles.row}>
            <TextInput
              style={[styles.input, styles.flex1, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
              placeholder="Monthly Rent"
              keyboardType="numeric"
              placeholderTextColor={colors.textMuted}
              value={monthlyRent}
              onChangeText={setMonthlyRent}
            />
            <TextInput
              style={[styles.input, styles.flex1, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
              placeholder="Deposit"
              keyboardType="numeric"
              placeholderTextColor={colors.textMuted}
              value={securityDeposit}
              onChangeText={setSecurityDeposit}
            />
          </View>
          <View style={styles.row}>
            <TextInput
              style={[styles.input, styles.flex1, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
              placeholder="Start YYYY-MM-DD"
              placeholderTextColor={colors.textMuted}
              value={startDate}
              onChangeText={setStartDate}
            />
            <TextInput
              style={[styles.input, styles.flex1, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
              placeholder="End YYYY-MM-DD"
              placeholderTextColor={colors.textMuted}
              value={endDate}
              onChangeText={setEndDate}
            />
          </View>
          <TextInput
            style={[styles.input, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
            placeholder="Agreement terms..."
            placeholderTextColor={colors.textMuted}
            value={terms}
            onChangeText={setTerms}
          />
          <TouchableOpacity
            style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
            onPress={handleCreate}
          >
            <Text style={styles.primaryBtnText}>Save Draft Agreement</Text>
          </TouchableOpacity>
        </View>
      )}

      {agreements.map((agr) => {
        const status = resolveMobileAgreementStatus(agr);
        const canSign =
          status === 'Pending Signature' &&
          ((user.role === 'tenant' && agr.tenantId === user.id && !agr.tenantSignature) ||
            (user.role === 'owner' && agr.ownerId === user.id && !agr.ownerSignature));

        return (
          <View
            key={agr.id}
            style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}
          >
            <View style={styles.rowBetween}>
              <Text style={[styles.title, { color: colors.text }]}>{agr.title}</Text>
              <Text
                style={[
                  styles.badge,
                  { color: colors.primarySoftText, backgroundColor: colors.primarySoftBg },
                ]}
              >
                {status}
              </Text>
            </View>
            <Text style={[styles.sub, { color: colors.textSecondary }]}>
              {agr.propertyName} ({agr.unitNumber}) • {agr.tenantName} / {agr.ownerName}
            </Text>
            <Text style={[styles.meta, { color: colors.textMuted }]}>
              Term: {agr.startDate} → {agr.endDate} • Rent: ${agr.monthlyRent}/mo • Deposit: $
              {agr.securityDeposit}
            </Text>
            <Text style={[styles.sub, { color: colors.textSecondary }]}>{agr.terms}</Text>
            <Text style={[styles.meta, { color: colors.textMuted }]}>
              Tenant: {agr.tenantSignature ? `Signed (${agr.tenantSignature.signedAt})` : 'Pending'} •{' '}
              Owner: {agr.ownerSignature ? `Signed (${agr.ownerSignature.signedAt})` : 'Pending'}
            </Text>

            {canManage && status === 'Draft' && (
              <TouchableOpacity
                style={[styles.primaryBtn, { backgroundColor: colors.primary, marginTop: 10 }]}
                onPress={() => {
                  const res = submitAgreement(agr.id);
                  Alert.alert(res.success ? 'Submitted' : 'Error', res.message || '');
                }}
              >
                <Text style={styles.primaryBtnText}>Submit for Signature</Text>
              </TouchableOpacity>
            )}

            {canSign && (
              <View style={{ marginTop: 10 }}>
                <TextInput
                  style={[styles.input, { backgroundColor: colors.inputBg, borderColor: colors.inputBorder, color: colors.text }]}
                  placeholder="Type full name as demo signature"
                  placeholderTextColor={colors.textMuted}
                  value={sigInputs[agr.id] || ''}
                  onChangeText={(t) => setSigInputs((prev) => ({ ...prev, [agr.id]: t }))}
                />
                <TouchableOpacity
                  style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
                  onPress={() => {
                    const res = signAgreement(agr.id, sigInputs[agr.id] || '');
                    if (!res.success) {
                      Alert.alert('Signature Error', res.message || '');
                      return;
                    }
                    setSigInputs((prev) => ({ ...prev, [agr.id]: '' }));
                    Alert.alert('Recorded', res.message || '');
                  }}
                >
                  <Text style={styles.primaryBtnText}>Confirm Demo Signature</Text>
                </TouchableOpacity>
              </View>
            )}
          </View>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  heading: { fontSize: 20, fontWeight: '800' },
  notice: { borderWidth: 1, borderRadius: 10, padding: 10, marginVertical: 12 },
  noticeText: { fontSize: 11, fontWeight: '600', lineHeight: 16 },
  card: { borderRadius: 12, padding: 14, borderWidth: 1, marginBottom: 12 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: 8 },
  row: { flexDirection: 'row', gap: 8 },
  flex1: { flex: 1 },
  title: { fontSize: 14, fontWeight: '700', flex: 1, marginBottom: 4 },
  badge: { fontSize: 10, fontWeight: '700', paddingHorizontal: 8, paddingVertical: 3, borderRadius: 99 },
  sub: { fontSize: 12, marginTop: 4 },
  meta: { fontSize: 11, marginTop: 4 },
  input: {
    borderWidth: 1,
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
    fontSize: 12,
    marginBottom: 8,
  },
  primaryBtn: { borderRadius: 8, paddingVertical: 10, alignItems: 'center' },
  primaryBtnText: { color: '#fff', fontSize: 13, fontWeight: '700' },
  smallBtn: { borderRadius: 8, paddingHorizontal: 12, paddingVertical: 6 },
  smallBtnText: { color: '#fff', fontSize: 12, fontWeight: '700' },
});
