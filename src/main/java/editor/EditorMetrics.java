package editor;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.Locale;

final class EditorMetrics extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final String EMPTY = "—";
    private final JLabel units = value();
    private final JLabel pieces = value();
    private final JLabel history = value();
    private final JLabel stacks = value();
    private final JLabel operation = value();
    private final JLabel editTime = value();
    private final JLabel visits = value();
    private final JLabel rebuilt = value();
    private final JLabel extracted = value();
    private final JLabel matches = value();
    private final JLabel searchTime = value();
    private final JLabel scanned = value();
    private final JLabel comparisons = value();

    EditorMetrics() {
        setLayout(new BorderLayout());
        setBackground(EditorStyle.SURFACE);
        setBorder(BorderFactory.createLineBorder(EditorStyle.LINE));
        setPreferredSize(new Dimension(268, 440));

        JPanel content = EditorStyle.panel(null, EditorStyle.SURFACE);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(16, 14, 12, 14));
        JLabel title = EditorStyle.label("Live metrics", 17, Font.BOLD, EditorStyle.INK);
        title.setAlignmentX(LEFT_ALIGNMENT);
        content.add(title);
        content.add(Box.createVerticalStrut(12));
        content.add(section("Document",
                metric("UTF-16 units", units), metric("Pieces", pieces),
                metric("History payload", history), metric("Undo / Redo", stacks)));
        content.add(Box.createVerticalStrut(9));
        content.add(section("Last edit",
                metric("Operation", operation), metric("Latency", editTime),
                metric("Piece visits", visits), metric("Nodes built", rebuilt),
                metric("Extracted units", extracted)));
        content.add(Box.createVerticalStrut(9));
        content.add(section("Search",
                metric("Matches", matches), metric("Latency", searchTime),
                metric("Scanned units", scanned), metric("Comparisons", comparisons)));
        add(content, BorderLayout.NORTH);
    }

    void edit(EditorModel model) {
        PieceBuffer.Snapshot snapshot = model.snapshot();
        units.setText(integer(snapshot.length()));
        pieces.setText(integer(snapshot.pieces()));
        history.setText(integer(model.historyBytes()) + " B");
        stacks.setText(integer(model.undoSize()) + " / " + integer(model.redoSize()));
        EditorModel.Metrics work = model.metrics();
        operation.setText(work.operation());
        editTime.setText(time(work.nanos()));
        visits.setText(integer(work.pieceVisits()));
        rebuilt.setText(integer(work.rebuiltNodes()));
        extracted.setText(integer(work.extractedUnits()));
    }

    void search(TextSearch.Result result) {
        matches.setText(result == null ? EMPTY : integer(result.size()));
        searchTime.setText(result == null ? EMPTY : time(result.nanos()));
        scanned.setText(result == null ? EMPTY : integer(result.scanned()));
        comparisons.setText(result == null ? EMPTY : integer(result.comparisons()));
    }

    static String integer(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String time(long nanos) {
        return String.format(Locale.ROOT, "%.3f ms", nanos / 1_000_000.0);
    }

    private static JPanel section(String title, JPanel... metrics) {
        JPanel box = EditorStyle.panel(new BorderLayout(0, 6), EditorStyle.TINT);
        box.setAlignmentX(LEFT_ALIGNMENT);
        box.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EditorStyle.LINE),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        box.add(EditorStyle.label(title, 12, Font.BOLD, EditorStyle.ACCENT), BorderLayout.NORTH);
        JPanel grid = EditorStyle.panel(new GridLayout(0, 2, 8, 5), EditorStyle.TINT);
        for (JPanel metric : metrics) {
            grid.add(metric);
        }
        box.add(grid, BorderLayout.CENTER);
        return box;
    }

    private static JPanel metric(String title, JLabel value) {
        JPanel item = EditorStyle.panel(new BorderLayout(0, 1), EditorStyle.TINT);
        JLabel label = EditorStyle.label(title, 11, Font.PLAIN, EditorStyle.MUTED);
        label.setLabelFor(value);
        item.add(label, BorderLayout.NORTH);
        item.add(value, BorderLayout.CENTER);
        return item;
    }

    private static JLabel value() {
        return EditorStyle.label(EMPTY, 14, Font.BOLD, EditorStyle.INK);
    }
}
