import type { ConditionRating, UserRole } from '../types';

export function formatCurrency(amount: number): string {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    maximumFractionDigits: 0,
  }).format(amount);
}

export function formatDate(dateStr?: string): string {
  if (!dateStr) return '—';
  const d = new Date(dateStr);
  if (Number.isNaN(d.getTime())) return dateStr;
  return d.toLocaleDateString('en-US', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

export function formatDateTime(dateStr?: string): string {
  if (!dateStr) return '—';
  const d = new Date(dateStr);
  if (Number.isNaN(d.getTime())) return dateStr;
  return d.toLocaleString('en-US', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function getRoleLabel(role: UserRole): string {
  switch (role) {
    case 'tenant':
      return 'Tenant';
    case 'owner':
      return 'Property Owner';
    case 'manager':
      return 'Property Manager';
    case 'admin':
      return 'System Admin';
  }
}

export const CONDITION_SCORE: Record<ConditionRating, number> = {
  Excellent: 4,
  Good: 3,
  Fair: 2,
  Damaged: 1,
};

/**
 * Generates a lightweight local SVG data URI for mock property/evidence thumbnails
 * so everything works 100% offline with zero external image requests.
 */
export function createLocalPlaceholderImage(
  title: string,
  subtitle: string,
  accentColor = '#1d4ed8'
): string {
  const safeTitle = title.replace(/[<>&"']/g, '');
  const safeSub = subtitle.replace(/[<>&"']/g, '');
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="800" height="480" viewBox="0 0 800 480">
    <rect width="800" height="480" fill="#f1f5f9"/>
    <rect x="0" y="0" width="800" height="10" fill="${accentColor}"/>
    <rect x="48" y="48" width="704" height="384" rx="16" fill="#ffffff" stroke="#cbd5e1" stroke-width="2"/>
    <circle cx="120" cy="140" r="32" fill="${accentColor}" fill-opacity="0.12"/>
    <path d="M104 146 L120 128 L136 146 M108 144 V156 H132 V144" stroke="${accentColor}" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"/>
    <text x="176" y="136" font-family="Inter, Arial, sans-serif" font-size="28" font-weight="700" fill="#0f172a">${safeTitle}</text>
    <text x="176" y="170" font-family="Inter, Arial, sans-serif" font-size="18" fill="#475569">${safeSub}</text>
    <rect x="88" y="220" width="624" height="168" rx="10" fill="#f8fafc" stroke="#e2e8f0"/>
    <text x="400" y="310" text-anchor="middle" font-family="Inter, Arial, sans-serif" font-size="16" fill="#64748b">RENTSAFE Local Demo Asset (Offline-Ready)</text>
  </svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}
