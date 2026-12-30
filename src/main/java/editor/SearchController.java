package editor;

import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class SearchController {
    private static final int VISIBLE_HIGHLIGHT_LIMIT = 700;
    private final Highlighter.HighlightPainter highlight = new DefaultHighlighter.DefaultHighlightPainter(
            new java.awt.Color(0xFCE9A8));
    record View(String status, TextSearch.Result result, int selected) {
    }

    private final JTextArea text;
    private final JScrollPane scroll;
    private final JTextField query;
    private final Consumer<View> updateView;
    private final Supplier<PieceBuffer.Snapshot> snapshot;
    private final List<Object> tags = new ArrayList<>();
    private final Timer debounce;
    private SwingWorker<TextSearch.Result, Void> worker;
    private TextSearch.Result result;
    private boolean nextWhenReady;
    private int selected = -1;
    private long revision;

    SearchController(JTextArea text, JScrollPane scroll, JTextField query, Consumer<View> updateView,
                     Supplier<PieceBuffer.Snapshot> snapshot) {
        this.text = text;
        this.scroll = scroll;
        this.query = query;
        this.updateView = updateView;
        this.snapshot = snapshot;
        debounce = new Timer(120, event -> search());
        debounce.setRepeats(false);
        query.addActionListener(event -> next());
        query.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                changed();
            }
        });
        scroll.getViewport().addChangeListener(event -> refreshHighlights());
    }

    void changed() {
        revision++;
        debounce.stop();
        if (worker != null) {
            worker.cancel(true);
        }
        nextWhenReady = false;
        result = null;
        selected = -1;
        clearHighlights();
        if (query.getText().isEmpty()) {
            updateView.accept(new View("Case-sensitive", null, -1));
        } else {
            updateView.accept(new View("Searching…", null, -1));
            debounce.restart();
        }
    }

    void next() {
        if (query.getText().isEmpty()) {
            query.requestFocusInWindow();
            return;
        }
        if (result == null) {
            nextWhenReady = true;
            if (debounce.isRunning()) {
                debounce.stop();
                search();
            }
            return;
        }
        if (result.size() == 0) {
            return;
        }
        boolean sameSelection = selected >= 0 && text.getSelectionStart() == result.offsets()[selected]
                && text.getSelectionEnd() == result.offsets()[selected] + result.queryLength();
        int candidate = sameSelection ? selected + 1 : result.firstAtOrAfter(text.getSelectionStart());
        selected = candidate % result.size();
        int position = result.offsets()[selected];
        text.select(position, position + result.queryLength());
        text.requestFocusInWindow();
        showResults();
    }

    private void search() {
        PieceBuffer.Snapshot captured = snapshot.get();
        String needle = query.getText();
        long token = revision;
        worker = new SwingWorker<>() {
            @Override
            protected TextSearch.Result doInBackground() {
                return TextSearch.find(captured, needle);
            }

            @Override
            protected void done() {
                if (token != revision || isCancelled()) {
                    return;
                }
                try {
                    result = get();
                    refreshHighlights();
                    showResults();
                    if (nextWhenReady) {
                        nextWhenReady = false;
                        next();
                    }
                } catch (CancellationException ignored) {
                    updateView.accept(new View("Search cancelled", null, -1));
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    updateView.accept(new View("Search interrupted", null, -1));
                } catch (ExecutionException error) {
                    updateView.accept(new View("Search failed: " + error.getCause().getMessage(), null, -1));
                }
            }
        };
        worker.execute();
    }

    private void showResults() {
        updateView.accept(new View("", result, selected));
    }

    private void refreshHighlights() {
        clearHighlights();
        if (result == null || result.size() == 0) {
            return;
        }
        Rectangle view = scroll.getViewport().getViewRect();
        int from = text.viewToModel2D(new Point(view.x, view.y));
        int to = text.viewToModel2D(new Point(view.x + view.width, view.y + view.height));
        int first = result.firstAtOrAfter(Math.max(0, from - result.queryLength() + 1));
        Highlighter painter = text.getHighlighter();
        for (int i = first; i < result.size() && i - first < VISIBLE_HIGHLIGHT_LIMIT; i++) {
            int start = result.offsets()[i];
            if (start > to) {
                break;
            }
            try {
                tags.add(painter.addHighlight(start, start + result.queryLength(), highlight));
            } catch (BadLocationException error) {
                throw new IllegalStateException("Search snapshot is out of sync.", error);
            }
        }
    }

    private void clearHighlights() {
        Highlighter painter = text.getHighlighter();
        tags.forEach(painter::removeHighlight);
        tags.clear();
    }
}
