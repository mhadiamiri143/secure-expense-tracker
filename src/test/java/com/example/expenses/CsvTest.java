package com.example.expenses;

import com.example.expenses.service.Csv;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvTest {

    @Test
    void escapeLeavesPlainTextAlone() {
        assertThat(Csv.escape("Coffee")).isEqualTo("Coffee");
    }

    @Test
    void escapeTurnsNullAndEmptyIntoEmpty() {
        assertThat(Csv.escape(null)).isEmpty();
        assertThat(Csv.escape("")).isEmpty();
    }

    @Test
    void escapeQuotesValuesWithCommasAndDoublesInnerQuotes() {
        assertThat(Csv.escape("a,b")).isEqualTo("\"a,b\"");
        assertThat(Csv.escape("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
    }

    @Test
    void escapeQuotesValuesWithLineBreaks() {
        assertThat(Csv.escape("line1\nline2")).isEqualTo("\"line1\nline2\"");
    }

    @Test
    void escapeDefusesSpreadsheetFormulas() {
        assertThat(Csv.escape("=SUM(A1:A9)")).isEqualTo("'=SUM(A1:A9)");
        assertThat(Csv.escape("+1")).isEqualTo("'+1");
        assertThat(Csv.escape("-5")).isEqualTo("'-5");
        assertThat(Csv.escape("@cmd")).isEqualTo("'@cmd");
    }

    @Test
    void unescapeFormulaUndoesOnlyTheProtectivePrefix() {
        assertThat(Csv.unescapeFormula("'=1+1")).isEqualTo("=1+1");
        assertThat(Csv.unescapeFormula("'hello")).isEqualTo("'hello");
        assertThat(Csv.unescapeFormula("'")).isEqualTo("'");
        assertThat(Csv.unescapeFormula("plain")).isEqualTo("plain");
    }

    @Test
    void anEscapedFormulaSurvivesAParseAndUnescapeRoundTrip() {
        String original = "=HYPERLINK(\"http://example.com\",\"x\")";

        List<List<String>> rows = Csv.parse(Csv.escape(original));

        assertThat(Csv.unescapeFormula(rows.get(0).get(0))).isEqualTo(original);
    }

    @Test
    void parseSplitsRowsOnCrLfAndLf() {
        assertThat(Csv.parse("a,b\r\nc,d\ne,f"))
                .containsExactly(List.of("a", "b"), List.of("c", "d"), List.of("e", "f"));
    }

    @Test
    void parseReadsQuotedFieldsWithCommasQuotesAndLineBreaks() {
        assertThat(Csv.parse("\"a,b\",\"say \"\"hi\"\"\",\"x\ny\""))
                .containsExactly(List.of("a,b", "say \"hi\"", "x\ny"));
    }

    @Test
    void parseSkipsTheByteOrderMarkAndBlankLines() {
        assertThat(Csv.parse("﻿name,amount\n\n\n   \nCoffee,50"))
                .containsExactly(List.of("name", "amount"), List.of("Coffee", "50"));
    }

    @Test
    void parseKeepsEmptyFieldsInsideARow() {
        assertThat(Csv.parse("a,,c")).containsExactly(List.of("a", "", "c"));
    }

    @Test
    void parseOfEmptyTextHasNoRows() {
        assertThat(Csv.parse("")).isEmpty();
    }
}
