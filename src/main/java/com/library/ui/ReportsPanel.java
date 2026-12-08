package com.library.ui;

import com.library.AppContext;
import com.library.service.LibraryService.Report;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Librarian tab: inventory totals and a bar chart of the most borrowed titles. */
public class ReportsPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;
    private final JLabel summary = new JLabel("Loading...");
    private final BarChartPanel chart = new BarChartPanel();
    private final JButton refresh = new JButton("Refresh");

    public ReportsPanel(AppContext ctx) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        refresh.addActionListener(e -> refresh());
        JPanel top = new JPanel(new BorderLayout());
        top.add(summary, BorderLayout.CENTER);
        top.add(refresh, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);
        add(chart, BorderLayout.CENTER); // the chart takes all spare space when the window grows
        refresh();
    }

    public final void refresh() {
        Async.run(this, ctx.library::report, this::show, refresh);
    }

    private void show(Report r) {
        summary.setText("<html>Titles: " + r.titles() + " | Copies: " + r.copies() + " | Available: " + r.available()
                + " | Active loans: " + r.activeLoans() + " | Overdue: " + r.overdue()
                + "<br>Titles per genre: " + r.titlesPerGenre() + "<br>Out of stock: " + r.outOfStock().size() + "</html>");
        chart.setData("Most borrowed books", r.topBorrowed());
    }
}
