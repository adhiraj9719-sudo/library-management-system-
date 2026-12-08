package com.library.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JPanel;

/** A bar chart drawn with Java2D. It scales with the panel, so it stays readable at any window size. */
public class BarChartPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private transient Map<String, Long> data = new LinkedHashMap<>();
    private String title = "";

    public BarChartPanel() {
        setPreferredSize(new Dimension(420, 240));
        setMinimumSize(new Dimension(220, 140));
        setBackground(Color.WHITE);
    }

    public void setData(String chartTitle, Map<String, Long> values) {
        this.title = chartTitle;
        this.data = new LinkedHashMap<>(values);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            FontMetrics fm = g2.getFontMetrics();
            int w = getWidth();
            int h = getHeight();
            g2.setColor(new Color(0x1F3A5F));
            g2.drawString(title, 12, fm.getAscent() + 6);
            if (data.isEmpty()) {
                g2.setColor(Color.GRAY);
                g2.drawString("No data yet", 12, h / 2);
                return;
            }
            long max = data.values().stream().mapToLong(Long::longValue).max().orElse(1L);
            int left = 12;
            int top = fm.getHeight() + 22;
            int bottom = h - fm.getHeight() - 10;
            int slot = Math.max(1, (w - 2 * left) / data.size());
            int barWidth = Math.max(4, slot * 2 / 3);
            int i = 0;
            for (Map.Entry<String, Long> e : data.entrySet()) {
                int barHeight = (int) ((bottom - top) * (e.getValue() / (double) Math.max(1, max)));
                int x = left + i * slot + (slot - barWidth) / 2;
                g2.setColor(new Color(0x2F74C0));
                g2.fillRoundRect(x, bottom - barHeight, barWidth, barHeight, 6, 6);
                g2.setColor(Color.DARK_GRAY);
                String value = String.valueOf(e.getValue());
                g2.drawString(value, x + (barWidth - fm.stringWidth(value)) / 2, bottom - barHeight - 4);
                String label = fit(e.getKey(), fm, slot - 4);
                g2.drawString(label, left + i * slot + (slot - fm.stringWidth(label)) / 2, bottom + fm.getHeight());
                i++;
            }
        } finally {
            g2.dispose();
        }
    }

    private static String fit(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        String s = text;
        while (s.length() > 1 && fm.stringWidth(s + "…") > width) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
