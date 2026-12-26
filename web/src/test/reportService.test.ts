import { describe, expect, it } from 'vitest';
import { buildCSVContent, escapeCSVCell } from '../services/reportService';

describe('Report CSV Escaping & Formula Safety', () => {
  it('neutralizes spreadsheet formula injection prefixes', () => {
    expect(escapeCSVCell('=SUM(A1:A2)')).toBe("'=SUM(A1:A2)");
    expect(escapeCSVCell('+1234')).toBe("'+1234");
    expect(escapeCSVCell('-10')).toBe("'-10");
    expect(escapeCSVCell('@cmd')).toBe("'@cmd");
  });

  it('escapes commas and quotes correctly', () => {
    expect(escapeCSVCell('Oakwood, Unit "4B"')).toBe('"Oakwood, Unit ""4B"""');
    const csv = buildCSVContent(['Name', 'Note'], [['Test', 'a,b']]);
    expect(csv).toBe('Name,Note\nTest,"a,b"');
  });
});
