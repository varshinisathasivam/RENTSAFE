export type ThemeMode = 'light' | 'dark';

export interface ThemeColors {
  bg: string;
  surface: string;
  surfaceMuted: string;
  border: string;
  text: string;
  textSecondary: string;
  textMuted: string;
  primary: string;
  primarySoftBg: string;
  primarySoftBorder: string;
  primarySoftText: string;
  inputBg: string;
  inputBorder: string;
  warningBg: string;
  warningBorder: string;
  warningText: string;
  dangerBg: string;
  dangerBorder: string;
  dangerText: string;
}

export const LIGHT_COLORS: ThemeColors = {
  bg: '#f8fafc',
  surface: '#ffffff',
  surfaceMuted: '#f1f5f9',
  border: '#e2e8f0',
  text: '#0f172a',
  textSecondary: '#475569',
  textMuted: '#64748b',
  primary: '#1d4ed8',
  primarySoftBg: '#eff6ff',
  primarySoftBorder: '#bfdbfe',
  primarySoftText: '#1d4ed8',
  inputBg: '#ffffff',
  inputBorder: '#cbd5e1',
  warningBg: '#fef3c7',
  warningBorder: '#fde68a',
  warningText: '#92400e',
  dangerBg: '#fff1f2',
  dangerBorder: '#fecdd3',
  dangerText: '#e11d48',
};

export const DARK_COLORS: ThemeColors = {
  bg: '#0b1220',
  surface: '#151f32',
  surfaceMuted: '#1e293b',
  border: '#2a3a52',
  text: '#f1f5f9',
  textSecondary: '#cbd5e1',
  textMuted: '#94a3b8',
  primary: '#2563eb',
  primarySoftBg: '#172554',
  primarySoftBorder: '#1d4ed8',
  primarySoftText: '#93c5fd',
  inputBg: '#0f172a',
  inputBorder: '#334155',
  warningBg: '#422006',
  warningBorder: '#854d0e',
  warningText: '#fcd34d',
  dangerBg: '#4c0519',
  dangerBorder: '#9f1239',
  dangerText: '#fda4af',
};

export function getThemeColors(theme: ThemeMode): ThemeColors {
  return theme === 'dark' ? DARK_COLORS : LIGHT_COLORS;
}
