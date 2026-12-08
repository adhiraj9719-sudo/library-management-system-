package com.library.util;

import java.util.List;
import java.util.stream.Collectors;

/** Minimal CSV writer that is safe to open in a spreadsheet. */
public final class Csv {

    private Csv() {
    }

    /**
     * Quotes a cell. A cell starting with = + - @ (or a tab/return) would be run as a formula by Excel
     * or Sheets, so it gets a leading apostrophe and shows as plain text instead.
     */
    public static String cell(String value) {
        String s = value == null ? "" : value;
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    public static String row(List<?> cells) {
        return cells.stream().map(c -> cell(String.valueOf(c))).collect(Collectors.joining(",")) + "\r\n";
    }
}
