package editor;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import static editor.EditorStyle.ACCENT;
import static editor.EditorStyle.CANVAS;
import static editor.EditorStyle.INK;
import static editor.EditorStyle.LINE;
import static editor.EditorStyle.MUTED;
import static editor.EditorStyle.SURFACE;
import static editor.EditorStyle.TINT;

final class EditorFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private final JTextArea text = new JTextArea();
    private final JScrollPane scroll = new JScrollPane(text);
    private final JTextField query = new JTextField(21);
    private final JLabel documentName = EditorStyle.label(" ", 17, Font.BOLD, INK);
    private final JLabel documentState = EditorStyle.label(" ", 12, Font.PLAIN, MUTED);
    private final JLabel caretStatus = EditorStyle.label(" ", 12, Font.PLAIN, MUTED);
    private final JLabel searchStatus = EditorStyle.label("Case-sensitive", 12, Font.PLAIN, MUTED);
    private final EditorMetrics metrics = new EditorMetrics();
    private final JButton undo = EditorStyle.button("Undo", false);
    private final JButton redo = EditorStyle.button("Redo", false);
    private EditorModel model = new EditorModel("");
    private final SearchController search;
    private Path file;
    private String name;
    private boolean dirty;
    private boolean mirroring;

    EditorFrame() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                if (canReplace()) {
                    dispose();
                }
            }
        });
        setLayout(new BorderLayout());
        text.setFont(EditorStyle.TEXT);
        text.setBackground(SURFACE);
        text.setForeground(INK);
        text.setCaretColor(ACCENT);
        text.setSelectionColor(EditorStyle.SELECTION);
        text.setSelectedTextColor(INK);
        text.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 18));
        text.setTabSize(4);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(SURFACE);
        EditorStyle.styleScrollBar(scroll.getVerticalScrollBar());
        EditorStyle.styleScrollBar(scroll.getHorizontalScrollBar());
        scroll.setRowHeaderView(new LineNumbers(text));
        scroll.setPreferredSize(new Dimension(805, 466));
        search = new SearchController(text, scroll, query, this::showSearch, () -> model.snapshot());
        ((AbstractDocument) text.getDocument()).setDocumentFilter(new InputFilter());
        text.addCaretListener(event -> refreshCaretStatus());
        add(appBar(), BorderLayout.NORTH);
        add(workspace(), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);
        installKeys();
        load(DemoText.SHORT, null, "Short demo");
        setMinimumSize(new Dimension(970, 625));
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel appBar() {
        JPanel header = EditorStyle.panel(new BorderLayout(16, 0), SURFACE);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        header.add(EditorStyle.label("Responsive Text Editor", 22, Font.BOLD, INK), BorderLayout.CENTER);
        JPanel files = EditorStyle.panel(new FlowLayout(FlowLayout.RIGHT, 6, 0), SURFACE);
        files.add(button("New", () -> loadIfAllowed("", "Untitled")));
        files.add(button("Open...", this::open));
        files.add(button("Save", true, () -> save(false)));
        files.add(button("Save as...", () -> save(true)));
        header.add(files, BorderLayout.EAST);
        return header;
    }

    private JPanel workspace() {
        JPanel workspace = EditorStyle.panel(new BorderLayout(14, 0), CANVAS);
        workspace.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        JPanel editor = EditorStyle.panel(new BorderLayout(), SURFACE);
        editor.setBorder(BorderFactory.createLineBorder(LINE));
        editor.add(editorControls(), BorderLayout.NORTH);
        editor.add(scroll, BorderLayout.CENTER);
        workspace.add(editor, BorderLayout.CENTER);
        workspace.add(metrics, BorderLayout.EAST);
        return workspace;
    }

    private JPanel editorControls() {
        JPanel controls = EditorStyle.panel(null, SURFACE);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        JPanel document = EditorStyle.panel(new BorderLayout(12, 0), SURFACE);
        document.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
        document.add(documentName, BorderLayout.CENTER);
        document.add(documentState, BorderLayout.EAST);
        controls.add(document);

        JPanel actions = EditorStyle.panel(new FlowLayout(FlowLayout.LEFT, 5, 0), SURFACE);
        actions.setBorder(BorderFactory.createEmptyBorder(0, 8, 9, 8));
        undo.addActionListener(event -> applyHistory(model.undo()));
        redo.addActionListener(event -> applyHistory(model.redo()));
        actions.add(undo);
        actions.add(redo);
        actions.add(Box.createHorizontalStrut(5));
        actions.add(button("Short demo", () -> loadIfAllowed(DemoText.SHORT, "Short demo")));
        actions.add(button("100k demo", () -> loadIfAllowed(DemoText.large(), "100k demo")));
        actions.add(Box.createHorizontalStrut(5));
        actions.add(button("Start", () -> jump(0)));
        actions.add(button("Middle", () -> jump(model.snapshot().length() / 2)));
        actions.add(button("End", () -> jump(model.snapshot().length())));
        controls.add(actions);
        controls.add(searchBar());
        return controls;
    }

    private JPanel searchBar() {
        JPanel bar = EditorStyle.panel(new BorderLayout(12, 0), TINT);
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, LINE),
                BorderFactory.createEmptyBorder(7, 13, 7, 13)));
        JPanel input = EditorStyle.panel(new FlowLayout(FlowLayout.LEFT, 7, 0), TINT);
        JLabel find = EditorStyle.label("Find", 12, Font.BOLD, INK);
        find.setLabelFor(query);
        input.add(find);
        query.setFont(EditorStyle.UI);
        query.setForeground(INK);
        query.setBackground(SURFACE);
        query.setCaretColor(ACCENT);
        query.setSelectionColor(EditorStyle.SELECTION);
        query.setToolTipText("Find in document");
        searchBorder(LINE);
        query.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                searchBorder(ACCENT);
            }

            @Override
            public void focusLost(FocusEvent event) {
                searchBorder(LINE);
            }
        });
        input.add(query);
        input.add(button("Find next", true, search::next));
        bar.add(input, BorderLayout.WEST);
        searchStatus.setHorizontalAlignment(JLabel.TRAILING);
        bar.add(searchStatus, BorderLayout.CENTER);
        return bar;
    }

    private void searchBorder(Color color) {
        query.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));
    }

    private JPanel footer() {
        JPanel panel = EditorStyle.panel(new BorderLayout(12, 0), SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE),
                BorderFactory.createEmptyBorder(8, 20, 8, 20)));
        panel.add(caretStatus, BorderLayout.CENTER);
        panel.add(EditorStyle.label("UTF-8  ·  Plain text", 12, Font.PLAIN, MUTED), BorderLayout.EAST);
        return panel;
    }

    private void installKeys() {
        int menu = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        bind("editor.undo", KeyEvent.VK_Z, menu, () -> applyHistory(model.undo()));
        bind("editor.redo", KeyEvent.VK_Y, menu, () -> applyHistory(model.redo()));
        bind("editor.redoAlternate", KeyEvent.VK_Z, menu | InputEvent.SHIFT_DOWN_MASK, () -> applyHistory(model.redo()));
        bind("editor.find", KeyEvent.VK_F, menu, () -> {
            query.requestFocusInWindow();
            query.selectAll();
        });
        bind("editor.findNext", KeyEvent.VK_F3, 0, search::next);
        bind("editor.open", KeyEvent.VK_O, menu, this::open);
        bind("editor.save", KeyEvent.VK_S, menu, () -> save(false));
    }

    private void bind(String key, int code, int modifiers, Runnable command) {
        KeyStroke stroke = KeyStroke.getKeyStroke(code, modifiers);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, key);
        getRootPane().getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                command.run();
            }
        });
    }

    private static JButton button(String label, Runnable command) {
        return button(label, false, command);
    }

    private static JButton button(String label, boolean primary, Runnable command) {
        JButton button = EditorStyle.button(label, primary);
        button.addActionListener(event -> command.run());
        return button;
    }

    private void jump(int offset) {
        text.requestFocusInWindow();
        text.setCaretPosition(offset);
    }

    private void loadIfAllowed(String content, String label) {
        if (canReplace()) {
            load(content, null, label);
        }
    }

    private void load(String content, Path path, String label) {
        search.changed();
        model = new EditorModel(content);
        mirroring = true;
        try {
            text.setText(content);
            text.setCaretPosition(0);
        } finally {
            mirroring = false;
        }
        file = path;
        name = label;
        dirty = false;
        refresh();
    }

    private boolean canReplace() {
        if (!dirty) {
            return true;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Save changes to " + name + "?", "Unsaved changes",
                JOptionPane.YES_NO_CANCEL_OPTION);
        return answer == JOptionPane.NO_OPTION || (answer == JOptionPane.YES_OPTION && save(false));
    }

    private void open() {
        if (!canReplace()) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path selected = chooser.getSelectedFile().toPath();
            try {
                load(Files.readString(selected), selected, selected.getFileName().toString());
            } catch (IOException error) {
                showError("Open failed", error);
            }
        }
    }

    private boolean save(boolean choosePath) {
        Path target = file;
        if (choosePath || target == null) {
            JFileChooser chooser = new JFileChooser();
            if (file != null) {
                chooser.setSelectedFile(file.toFile());
            }
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return false;
            }
            target = chooser.getSelectedFile().toPath();
            if (Files.exists(target) && JOptionPane.showConfirmDialog(this, "Replace " + target.getFileName() + "?",
                    "Confirm overwrite", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return false;
            }
        }
        try {
            writeDocument(target, model.snapshot().text());
            file = target;
            name = target.getFileName().toString();
            dirty = false;
            refresh();
            return true;
        } catch (IOException error) {
            showError("Save failed", error);
            return false;
        }
    }

    private static void writeDocument(Path target, String content) throws IOException {
        Path destination = target.toAbsolutePath();
        Path temporary = Files.createTempFile(destination.getParent(), ".a07-", ".tmp");
        try {
            Files.writeString(temporary, content);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void showError(String title, IOException error) {
        JOptionPane.showMessageDialog(this, error.getMessage(), title, JOptionPane.ERROR_MESSAGE);
    }

    private void applyHistory(EditorModel.Change change) {
        if (change == null) {
            return;
        }
        search.changed();
        mirroring = true;
        try {
            ((AbstractDocument) text.getDocument()).replace(change.offset(), change.removeLength(), change.insert(), null);
            text.setCaretPosition(change.caret().mark());
            text.moveCaretPosition(change.caret().dot());
        } catch (BadLocationException error) {
            throw new IllegalStateException("Editor view is out of sync.", error);
        } finally {
            mirroring = false;
        }
        text.requestFocusInWindow();
        edited();
    }

    private void edited() {
        dirty = true;
        refresh();
    }

    private void refresh() {
        setTitle("Responsive Text Editor  |  " + (dirty ? "*" : "") + name);
        documentName.setText(name);
        documentName.setToolTipText(file == null ? null : file.toString());
        documentState.setText(dirty ? "Unsaved changes" : file == null ? "Local draft" : "Saved");
        documentState.setForeground(dirty ? EditorStyle.WARNING : MUTED);
        undo.setEnabled(model.undoSize() > 0);
        redo.setEnabled(model.redoSize() > 0);
        refreshCaretStatus();
        metrics.edit(model);
    }

    private void refreshCaretStatus() {
        int position = text.getCaretPosition();
        var lines = text.getDocument().getDefaultRootElement();
        int line = lines.getElementIndex(position);
        int column = position - lines.getElement(line).getStartOffset();
        int selected = text.getSelectionEnd() - text.getSelectionStart();
        String selection = selected == 0 ? "" : "   ·   " + EditorMetrics.integer(selected) + " selected";
        caretStatus.setText("Ln " + EditorMetrics.integer(line + 1) + ", Col " + EditorMetrics.integer(column + 1)
                + "   ·   Offset " + EditorMetrics.integer(position) + selection);
    }

    private void showSearch(SearchController.View view) {
        TextSearch.Result result = view.result();
        metrics.search(result);
        if (result == null) {
            searchStatus.setText(view.status());
        } else if (view.selected() >= 0) {
            int selected = view.selected();
            searchStatus.setText(EditorMetrics.integer(selected + 1) + " of " + EditorMetrics.integer(result.size())
                    + "   ·   Offset " + EditorMetrics.integer(result.offsets()[selected]));
        } else {
            searchStatus.setText(result.size() == 0 ? "No matches" : EditorMetrics.integer(result.size()) + " matches");
        }
        searchStatus.setToolTipText(searchStatus.getText());
    }

    private final class InputFilter extends DocumentFilter {
        @Override
        public void insertString(FilterBypass bypass, int offset, String value, AttributeSet attributes)
                throws BadLocationException {
            replace(bypass, offset, 0, value, attributes);
        }

        @Override
        public void remove(FilterBypass bypass, int offset, int length) throws BadLocationException {
            replace(bypass, offset, length, "", null);
        }

        @Override
        public void replace(FilterBypass bypass, int offset, int length, String value, AttributeSet attributes)
                throws BadLocationException {
            String inserted = value == null ? "" : value;
            if (mirroring || (length == 0 && inserted.isEmpty())) {
                bypass.replace(offset, length, inserted, attributes);
                return;
            }
            EditorModel.Caret before = new EditorModel.Caret(text.getCaret().getDot(), text.getCaret().getMark());
            search.changed();
            model.replace(offset, length, inserted, before);
            bypass.replace(offset, length, inserted, attributes);
            edited();
        }
    }
}
