import { StatusBar } from 'expo-status-bar';
import React, { useState } from 'react';
import {
  ActivityIndicator,
  SafeAreaView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { MobileAppProvider, useMobileApp } from './src/context/MobileAppContext';
import { AgreementsScreen } from './src/screens/AgreementsScreen';
import { AuthScreen } from './src/screens/AuthScreen';
import { DashboardScreen } from './src/screens/DashboardScreen';
import { DepositProtectionScreen } from './src/screens/DepositProtectionScreen';
import { DepositSettlementsScreen } from './src/screens/DepositSettlementsScreen';
import { InspectionEvidenceScreen } from './src/screens/InspectionEvidenceScreen';
import { MaintenanceScreen } from './src/screens/MaintenanceScreen';
import { NotificationsProfileScreen } from './src/screens/NotificationsProfileScreen';
import { PropertiesRentalsScreen } from './src/screens/PropertiesRentalsScreen';
import { getThemeColors } from './src/theme';

const TABS = ['Dashboard', 'Properties', 'Inspections', 'Deposits', 'Maintenance', 'Profile'] as const;

function MainShell() {
  const { user, theme, toggleTheme, loading } = useMobileApp();
  const [activeTab, setActiveTab] = useState<string>('Dashboard');
  const colors = getThemeColors(theme);

  if (loading) {
    return (
      <View style={[styles.center, { backgroundColor: colors.bg }]}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  if (!user) {
    return (
      <>
        <StatusBar style={theme === 'dark' ? 'light' : 'dark'} />
        <AuthScreen />
      </>
    );
  }

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.bg }]}>
      <StatusBar style={theme === 'dark' ? 'light' : 'dark'} />
      <View
        style={[
          styles.header,
          { backgroundColor: colors.surface, borderBottomColor: colors.border },
        ]}
      >
        <Text style={[styles.headerTitle, { color: colors.primarySoftText }]}>RENTSAFE</Text>
        <View style={styles.headerRight}>
          <TouchableOpacity
            onPress={toggleTheme}
            accessibilityLabel={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
            style={[
              styles.themeBtn,
              { backgroundColor: colors.surfaceMuted, borderColor: colors.border },
            ]}
          >
            <Text style={styles.themeBtnText}>{theme === 'dark' ? '☀️' : '🌙'}</Text>
          </TouchableOpacity>
          <Text
            style={[
              styles.headerRole,
              { color: colors.primarySoftText, backgroundColor: colors.primarySoftBg },
            ]}
          >
            {user.role.toUpperCase()}
          </Text>
        </View>
      </View>

      <View style={styles.content}>
        {activeTab === 'Dashboard' && <DashboardScreen onNavigate={setActiveTab} />}
        {activeTab === 'Properties' && <PropertiesRentalsScreen />}
        {activeTab === 'Agreements' && <AgreementsScreen />}
        {activeTab === 'Inspections' && <InspectionEvidenceScreen />}
        {activeTab === 'Deposits' && <DepositProtectionScreen />}
        {activeTab === 'Settlements' && <DepositSettlementsScreen />}
        {activeTab === 'Maintenance' && <MaintenanceScreen />}
        {activeTab === 'Profile' && <NotificationsProfileScreen onNavigate={setActiveTab} />}
      </View>

      <View
        style={[
          styles.bottomNav,
          { backgroundColor: colors.surface, borderTopColor: colors.border },
        ]}
      >
        {TABS.map((t) => (
          <TouchableOpacity
            key={t}
            style={styles.navItem}
            onPress={() => setActiveTab(t)}
          >
            <Text
              style={[
                styles.navText,
                { color: activeTab === t ? colors.primarySoftText : colors.textMuted },
                activeTab === t && styles.navTextActive,
              ]}
            >
              {t}
            </Text>
          </TouchableOpacity>
        ))}
      </View>
    </SafeAreaView>
  );
}

export default function App() {
  return (
    <MobileAppProvider>
      <MainShell />
    </MobileAppProvider>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  center: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  header: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 12,
    borderBottomWidth: 1,
  },
  headerTitle: { fontSize: 18, fontWeight: '800' },
  headerRight: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  themeBtn: {
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 8,
    borderWidth: 1,
  },
  themeBtnText: { fontSize: 14 },
  headerRole: {
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 99,
  },
  content: { flex: 1 },
  bottomNav: {
    flexDirection: 'row',
    borderTopWidth: 1,
    paddingVertical: 10,
  },
  navItem: { flex: 1, alignItems: 'center' },
  navText: { fontSize: 10, fontWeight: '600' },
  navTextActive: { fontWeight: '800' },
});
