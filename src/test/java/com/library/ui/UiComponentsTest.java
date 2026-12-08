package com.library.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** GUI building blocks that work without a screen, so they run on any CI machine. */
class UiComponentsTest {

    record Row(int id, String name) {
    }

    @Test
    @SuppressWarnings("unchecked")
    void tableModelReadsColumnsFromRows() {
        ListTableModel<Row> model = new ListTableModel<>(
                ListTableModel.column("ID", Integer.class, Row::id), ListTableModel.column("Name", String.class, Row::name));
        model.setRows(List.of(new Row(1, "Ann"), new Row(2, "Bob")));
        assertEquals(2, model.getRowCount());
        assertEquals(2, model.getColumnCount());
        assertEquals("Name", model.getColumnName(1));
        assertEquals(Integer.class, model.getColumnClass(0));
        assertEquals("Bob", model.getValueAt(1, 1));
        assertEquals(1, model.rowAt(0).id());
        model.setRows(List.of());
        assertEquals(0, model.getRowCount());
    }

    @Test
    void chartPaintsAtVerySmallAndLargeSizesWithoutErrors() {
        BarChartPanel chart = new BarChartPanel();
        Map<String, Long> data = new LinkedHashMap<>();
        data.put("A very long book title that needs shortening", 5L);
        data.put("Short", 2L);
        data.put("Zero", 0L);
        chart.setData("Most borrowed", data);
        for (int[] size : new int[][] {{120, 80}, {420, 240}, {1600, 900}}) {
            BufferedImage img = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
            chart.setSize(size[0], size[1]);
            Graphics2D g = img.createGraphics();
            chart.paint(g);
            g.dispose();
            assertTrue(containsColor(img, new Color(0x2F74C0)) || size[0] < 200, "bars should be drawn at " + size[0]);
        }
        chart.setData("Empty", Map.of());
        BufferedImage img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        chart.setSize(300, 200);
        Graphics2D g = img.createGraphics();
        chart.paint(g);
        g.dispose();
    }

    private static boolean containsColor(BufferedImage img, Color c) {
        for (int x = 0; x < img.getWidth(); x++) {
            for (int y = 0; y < img.getHeight(); y++) {
                if (img.getRGB(x, y) == c.getRGB()) {
                    return true;
                }
            }
        }
        return false;
    }
}
