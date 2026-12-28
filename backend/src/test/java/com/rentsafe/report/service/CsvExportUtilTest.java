package com.rentsafe.report.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvExportUtilTest {

    @ParameterizedTest
    @ValueSource(strings = {"=1+1", "+cmd", "-2+3", "@SUM(A1)", "\t=1", "\r=1"})
    void shouldNeutralizeSpreadsheetFormulaInjectionPrefixes(String dangerous) {
        String escaped = CsvExportUtil.escapeCell(dangerous);
        String unwrapped = escaped.startsWith("\"") && escaped.endsWith("\"")
                ? escaped.substring(1, escaped.length() - 1)
                : escaped;
        assertThat(unwrapped).startsWith("'");
    }

    @Test
    void shouldEscapeCommasQuotesNewlinesAndNull() {
        assertThat(CsvExportUtil.escapeCell(null)).isEmpty();
        assertThat(CsvExportUtil.escapeCell("plain")).isEqualTo("plain");
        assertThat(CsvExportUtil.escapeCell("a,b")).isEqualTo("\"a,b\"");
        assertThat(CsvExportUtil.escapeCell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(CsvExportUtil.escapeCell("line1\nline2")).isEqualTo("\"line1\nline2\"");
    }

    @Test
    void shouldBuildCompleteCsvDocument() {
        String csv = CsvExportUtil.buildCsv(
                List.of("Name", "Note", "Amount"),
                List.of(
                        List.of("Oak, Unit 1", "=HYPERLINK(\"http://evil\")", 1500),
                        List.of("Pine", "All good", 2000)
                )
        );
        assertThat(csv).isEqualTo(
                "Name,Note,Amount\n"
                        + "\"Oak, Unit 1\",\"'=HYPERLINK(\"\"http://evil\"\")\",1500\n"
                        + "Pine,All good,2000"
        );
    }
}
