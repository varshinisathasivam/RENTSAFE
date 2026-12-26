import { formatCurrency, formatDate } from '../utils/formatters';

export type ReportKind =
  | 'property'
  | 'rental'
  | 'inspection'
  | 'maintenance'
  | 'comparison';

/**
 * Escapes CSV cells and neutralizes spreadsheet formula injection
 * (cells starting with =, +, -, @, tab, or carriage return).
 */
export function escapeCSVCell(val: string | number): string {
  let str = String(val ?? '');
  if (/^[=+\-@\t\r]/.test(str)) {
    str = `'${str}`;
  }
  if (str.includes(',') || str.includes('"') || str.includes('\n')) {
    return `"${str.replace(/"/g, '""')}"`;
  }
  return str;
}

export function buildCSVContent(headers: string[], rows: (string | number)[][]): string {
  return [
    headers.map(escapeCSVCell).join(','),
    ...rows.map((r) => r.map(escapeCSVCell).join(',')),
  ].join('\n');
}

export function downloadCSV(
  filename: string,
  headers: string[],
  rows: (string | number)[][]
): void {
  const csv = buildCSVContent(headers, rows);
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

/**
 * Dynamically imports jsPDF and jspdf-autotable on demand so PDF libraries
 * are code-split out of the initial web bundle.
 */
export async function downloadPDFReport(
  title: string,
  subtitle: string,
  headers: string[],
  rows: (string | number)[][],
  filename: string
): Promise<void> {
  const [{ jsPDF }, { default: autoTable }] = await Promise.all([
    import('jspdf'),
    import('jspdf-autotable'),
  ]);

  const doc = new jsPDF({ orientation: 'landscape' });
  doc.setFontSize(16);
  doc.setTextColor(29, 78, 216);
  doc.text('RENTSAFE — Rental Evidence & Deposit Protection', 14, 16);

  doc.setFontSize(12);
  doc.setTextColor(15, 23, 42);
  doc.text(title, 14, 24);

  doc.setFontSize(9);
  doc.setTextColor(100, 116, 139);
  doc.text(`${subtitle} • Generated ${new Date().toLocaleString()} (Local Demo Data)`, 14, 30);

  autoTable(doc, {
    startY: 36,
    head: [headers],
    body: rows.map((r) => r.map(String)),
    styles: { fontSize: 8.5, cellPadding: 3 },
    headStyles: { fillColor: [29, 78, 216], textColor: 255 },
    alternateRowStyles: { fillColor: [248, 250, 252] },
  });

  doc.save(filename);
}

export const reportFormatters = {
  currency: formatCurrency,
  date: formatDate,
};
