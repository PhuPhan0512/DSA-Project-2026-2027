package editor;

import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Element;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

final class LineNumbers extends JComponent {
    private static final long serialVersionUID = 1L;
    private final JTextArea text;
    private int digits = 3;

    LineNumbers(JTextArea text) {
        this.text = text;
        setOpaque(true);
        setFont(EditorStyle.TEXT.deriveFont(12f));
        text.addCaretListener(event -> repaint());
        text.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                revalidate();
                repaint();
            }
        });
        text.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                updateWidth();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                updateWidth();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                updateWidth();
            }
        });
    }

    private void updateWidth() {
        SwingUtilities.invokeLater(() -> {
            int needed = Math.max(3, Integer.toString(text.getLineCount()).length());
            if (needed != digits) {
                digits = needed;
                revalidate();
            }
            repaint();
        });
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics font = getFontMetrics(getFont());
        return new Dimension(28 + digits * font.charWidth('0'), text.getHeight());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D layer = (Graphics2D) graphics.create();
        try {
            Rectangle visible = layer.getClipBounds();
            if (visible == null) {
                visible = new Rectangle(0, 0, getWidth(), getHeight());
            }
            layer.setColor(EditorStyle.TINT);
            layer.fillRect(visible.x, visible.y, visible.width, visible.height);
            layer.setColor(EditorStyle.LINE);
            layer.drawLine(getWidth() - 1, visible.y, getWidth() - 1, visible.y + visible.height);
            layer.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            layer.setFont(getFont());
            FontMetrics numbers = layer.getFontMetrics();
            int lineHeight = text.getFontMetrics(text.getFont()).getHeight();
            Insets insets = text.getInsets();
            int first = Math.max(0, (visible.y - insets.top) / lineHeight);
            int last = Math.min(text.getLineCount() - 1, (visible.y + visible.height - insets.top) / lineHeight);
            Element lines = text.getDocument().getDefaultRootElement();
            int current = lines.getElementIndex(text.getCaretPosition());
            int baselineOffset = (lineHeight - numbers.getHeight()) / 2 + numbers.getAscent();
            for (int line = first; line <= last; line++) {
                int y = insets.top + line * lineHeight;
                if (line == current) {
                    layer.setColor(EditorStyle.ACCENT_TINT);
                    layer.fillRect(0, y, getWidth() - 1, lineHeight);
                }
                String value = Integer.toString(line + 1);
                layer.setColor(line == current ? EditorStyle.ACCENT : EditorStyle.MUTED);
                layer.drawString(value, getWidth() - 12 - numbers.stringWidth(value), y + baselineOffset);
            }
        } finally {
            layer.dispose();
        }
    }
}
