package com.rentsafe.report.service;

import java.util.List;

/**
 * RFC 4180 CSV builder with spreadsheet formula-injection neutralization
 * matching {@code web/src/services/reportService.ts}.
 */
public final class CsvExportUtil {

    private CsvExportUtil() {
    }

    public static String escapeCell(Object value) {
        String str = value == null ? "" : String.valueOf(value);
        if (!str.isEmpty()) {
            char first = str.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                str = "'" + str;
            }
        }
        if (str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r")) {
            return "\"" + str.replace("\"", "\"\"") + "\"";
        }
        return str;
    }

    public static String buildCsv(List<String> headers, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(joinRow(headers));
        for (List<Object> row : rows) {
            sb.append('\n').append(joinRow(row));
        }
        return sb.toString();
    }

    private static String joinRow(List<?> cells) {
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                row.append(',');
            }
            row.append(escapeCell(cells.get(i)));
        }
        return row.toString();
    }
}
