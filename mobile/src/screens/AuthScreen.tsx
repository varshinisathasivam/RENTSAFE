import React, { useState } from 'react';
import {
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useMobileApp } from '../context/MobileAppContext';
import { getThemeColors } from '../theme';
import type { UserRole } from '../types';

export function AuthScreen() {
  const { theme, toggleTheme, login, loginDemo, register } = useMobileApp();
  const colors = getThemeColors(theme);
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<UserRole>('tenant');
  const [error, setError] = useState('');

  const handleSubmit = () => {
    setError('');
    if (mode === 'login') {
      if (!email.trim() || !password) {
        setError('Email and password are required.');
        return;
      }
      const res = login(email, password);
      if (!res.success) setError(res.message || 'Sign in failed.');
    } else {
      if (!name.trim() || !email.trim() || password.length < 6) {
        setError('Name, valid email, and 6+ char password are required.');
        return;
      }
      const res = register(name, email, password, role);
      if (!res.success) setError(res.message || 'Registration failed.');
    }
  };

  return (
    <ScrollView contentContainerStyle={[styles.container, { backgroundColor: colors.bg }]}>
      <TouchableOpacity
        onPress={toggleTheme}
        accessibilityLabel={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
        style={[
          styles.themeToggle,
          { backgroundColor: colors.surface, borderColor: colors.border },
        ]}
      >
        <Text style={[styles.themeToggleText, { color: colors.text }]}>
          {theme === 'dark' ? '☀️ Light' : '🌙 Dark'}
        </Text>
      </TouchableOpacity>

      <View style={styles.brandBox}>
        <View style={[styles.logoBadge, { backgroundColor: colors.primary }]}>
          <Text style={styles.logoText}>RS</Text>
        </View>
        <Text style={[styles.brandTitle, { color: colors.text }]}>RENTSAFE</Text>
        <Text style={[styles.brandSubtitle, { color: colors.primarySoftText }]}>
          Rental Evidence &amp; Deposit Protection
        </Text>
      </View>

      <View style={[styles.card, { backgroundColor: colors.surface, borderColor: colors.border }]}>
        <Text
          style={[
            styles.notice,
            { backgroundColor: colors.primarySoftBg, color: colors.primarySoftText },
          ]}
        >
          Frontend Demo Authentication (AsyncStorage only — not production-secure).
        </Text>

        <View style={styles.tabRow}>
          <TouchableOpacity
            style={[
              styles.tabBtn,
              { backgroundColor: mode === 'login' ? colors.primary : colors.surfaceMuted },
            ]}
            onPress={() => setMode('login')}
          >
            <Text
              style={[
                styles.tabText,
                { color: mode === 'login' ? '#fff' : colors.textSecondary },
              ]}
            >
              Sign In
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[
              styles.tabBtn,
              { backgroundColor: mode === 'register' ? colors.primary : colors.surfaceMuted },
            ]}
            onPress={() => setMode('register')}
          >
            <Text
              style={[
                styles.tabText,
                { color: mode === 'register' ? '#fff' : colors.textSecondary },
              ]}
            >
              Register
            </Text>
          </TouchableOpacity>
        </View>

        {error ? <Text style={[styles.errorText, { color: colors.dangerText }]}>{error}</Text> : null}

        {mode === 'register' && (
          <TextInput
            style={[
              styles.input,
              {
                backgroundColor: colors.inputBg,
                borderColor: colors.inputBorder,
                color: colors.text,
              },
            ]}
            placeholder="Full Name"
            placeholderTextColor={colors.textMuted}
            value={name}
            onChangeText={setName}
          />
        )}

        <TextInput
          style={[
            styles.input,
            {
              backgroundColor: colors.inputBg,
              borderColor: colors.inputBorder,
              color: colors.text,
            },
          ]}
          placeholder="Email (e.g. tenant@rentsafe.demo)"
          placeholderTextColor={colors.textMuted}
          autoCapitalize="none"
          keyboardType="email-address"
          value={email}
          onChangeText={setEmail}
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
          placeholder="Password (Password123!)"
          placeholderTextColor={colors.textMuted}
          secureTextEntry
          value={password}
          onChangeText={setPassword}
        />

        {mode === 'register' && (
          <View style={styles.roleRow}>
            {(['tenant', 'owner', 'manager'] as UserRole[]).map((r) => (
              <TouchableOpacity
                key={r}
                style={[
                  styles.roleChip,
                  {
                    borderColor: role === r ? colors.primary : colors.inputBorder,
                    backgroundColor: role === r ? colors.primarySoftBg : colors.surface,
                  },
                ]}
                onPress={() => setRole(r)}
              >
                <Text
                  style={[
                    styles.roleChipText,
                    { color: role === r ? colors.primarySoftText : colors.textSecondary },
                  ]}
                >
                  {r.toUpperCase()}
                </Text>
              </TouchableOpacity>
            ))}
          </View>
        )}

        <TouchableOpacity
          style={[styles.primaryBtn, { backgroundColor: colors.primary }]}
          onPress={handleSubmit}
        >
          <Text style={styles.primaryBtnText}>
            {mode === 'login' ? 'Sign In' : 'Create Demo Account'}
          </Text>
        </TouchableOpacity>

        <Text style={[styles.demoHeader, { color: colors.textMuted }]}>Quick Demo Role Login</Text>
        <View style={styles.demoGrid}>
          {(
            [
              { role: 'tenant', label: 'Tenant' },
              { role: 'owner', label: 'Owner' },
              { role: 'manager', label: 'Manager' },
              { role: 'admin', label: 'Admin' },
            ] as { role: UserRole; label: string }[]
          ).map((d) => (
            <TouchableOpacity
              key={d.role}
              style={[
                styles.demoBtn,
                { backgroundColor: colors.surfaceMuted, borderColor: colors.border },
              ]}
              onPress={() => loginDemo(d.role)}
            >
              <Text style={[styles.demoBtnText, { color: colors.text }]}>{d.label}</Text>
            </TouchableOpacity>
          ))}
        </View>
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flexGrow: 1, justifyContent: 'center', padding: 20 },
  themeToggle: {
    alignSelf: 'flex-end',
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 8,
    borderWidth: 1,
    marginBottom: 8,
  },
  themeToggleText: { fontSize: 12, fontWeight: '600' },
  brandBox: { alignItems: 'center', marginBottom: 20 },
  logoBadge: {
    width: 52,
    height: 52,
    borderRadius: 14,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 8,
  },
  logoText: { color: '#fff', fontWeight: '800', fontSize: 20 },
  brandTitle: { fontSize: 22, fontWeight: '800' },
  brandSubtitle: { fontSize: 12, fontWeight: '600', marginTop: 2 },
  card: { borderRadius: 16, padding: 18, borderWidth: 1 },
  notice: { fontSize: 12, padding: 10, borderRadius: 8, marginBottom: 14 },
  tabRow: { flexDirection: 'row', gap: 8, marginBottom: 14 },
  tabBtn: { flex: 1, paddingVertical: 9, borderRadius: 8, alignItems: 'center' },
  tabText: { fontSize: 13, fontWeight: '600' },
  errorText: { fontSize: 12, marginBottom: 10 },
  input: {
    borderWidth: 1,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 14,
    marginBottom: 12,
  },
  roleRow: { flexDirection: 'row', gap: 8, marginBottom: 12 },
  roleChip: {
    flex: 1,
    paddingVertical: 8,
    borderRadius: 8,
    borderWidth: 1,
    alignItems: 'center',
  },
  roleChipText: { fontSize: 11, fontWeight: '700' },
  primaryBtn: { borderRadius: 10, paddingVertical: 12, alignItems: 'center', marginTop: 4 },
  primaryBtnText: { color: '#fff', fontWeight: '700', fontSize: 15 },
  demoHeader: {
    marginTop: 18,
    marginBottom: 8,
    fontSize: 12,
    fontWeight: '700',
    textTransform: 'uppercase',
  },
  demoGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  demoBtn: {
    width: '48%',
    paddingVertical: 10,
    borderRadius: 8,
    borderWidth: 1,
    alignItems: 'center',
  },
  demoBtnText: { fontSize: 13, fontWeight: '600' },
});
