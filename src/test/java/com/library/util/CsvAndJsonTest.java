package com.library.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CsvAndJsonTest {

    @Test
    void csvQuotesCellsAndDefusesFormulas() {
        assertEquals("\"plain\"", Csv.cell("plain"));
        assertEquals("\"a \"\"b\"\"\"", Csv.cell("a \"b\""));
        assertEquals("\"'=1+1\"", Csv.cell("=1+1"));
        assertEquals("\"'+cmd\"", Csv.cell("+cmd"));
        assertEquals("\"'-5\"", Csv.cell("-5"));
        assertEquals("\"'@SUM(A1)\"", Csv.cell("@SUM(A1)"));
        assertEquals("\"\"", Csv.cell(null));
        assertEquals("\"1\",\"x\"\r\n", Csv.row(List.of(1, "x")));
    }

    @Test
    void jsonEscapesQuotesBackslashesAndControlCharacters() {
        assertEquals("\"a\\\"b\"", Json.quote("a\"b"));
        assertEquals("\"c:\\\\dir\"", Json.quote("c:\\dir"));
        assertEquals("\"line1\\nline2\"", Json.quote("line1\nline2"));
        assertEquals("\"\\u0001\"", Json.quote("\u0001"));
        assertEquals("null", Json.quote(null));
    }
}
