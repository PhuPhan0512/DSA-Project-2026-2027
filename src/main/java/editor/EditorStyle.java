package editor;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;

final class EditorStyle {
    static final Color CANVAS = new Color(0xF0F3F8);
    static final Color SURFACE = Color.WHITE;
    static final Color TINT = new Color(0xF7F9FD);
    static final Color LINE = new Color(0xDEE5F0);
    static final Color INK = new Color(0x16243A);
    static final Color MUTED = new Color(0x52637A);
    static final Color ACCENT = new Color(0x384BC3);
    static final Color ACCENT_TINT = new Color(0xE9EDFF);
    static final Color WARNING = new Color(0x8B4B17);
    static final Color SELECTION = new Color(0xDCE2FF);
    static final Font UI = new Font("Segoe UI", Font.PLAIN, 13);
    static final Font TEXT = new Font(Font.MONOSPACED, Font.PLAIN, 15);

    static JPanel panel(LayoutManager layout, Color background) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(background);
        return panel;
    }

    static JLabel label(String text, int size, int weight, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(UI.deriveFont(weight, (float) size));
        label.setForeground(color);
        return label;
    }

    static JButton button(String label, boolean primary) {
        JButton button = new ToolbarButton(label, primary);
        button.setUI(new BasicButtonUI());
        button.setFont(UI.deriveFont(Font.BOLD, 12f));
        button.setBorder(BorderFactory.createEmptyBorder(8, 11, 8, 11));
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setForeground(primary ? Color.WHITE : INK);
        return button;
    }

    static void styleScrollBar(JScrollBar bar) {
        bar.setUI(new EditorScrollBar());
    }

    private static final class EditorScrollBar extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            scrollBarWidth = 11;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return hiddenButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return hiddenButton();
        }

        private JButton hiddenButton() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension());
            button.setFocusable(false);
            return button;
        }

        @Override
        protected void paintTrack(Graphics graphics, javax.swing.JComponent component, Rectangle bounds) {
            graphics.setColor(TINT);
            graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override
        protected void paintThumb(Graphics graphics, javax.swing.JComponent component, Rectangle bounds) {
            if (bounds.isEmpty() || !component.isEnabled()) {
                return;
            }
            Graphics2D layer = (Graphics2D) graphics.create();
            try {
                layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                layer.setColor(isThumbRollover() || isDragging ? new Color(0x8797B4) : new Color(0xB5C1D6));
                layer.fillRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 7, 7);
            } finally {
                layer.dispose();
            }
        }
    }

    private static final class ToolbarButton extends JButton {
        private static final long serialVersionUID = 1L;
        private final boolean primary;

        private ToolbarButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D layer = (Graphics2D) graphics.create();
            try {
                layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean active = isEnabled() && (getModel().isRollover() || getModel().isPressed());
                if (primary) {
                    layer.setColor(active ? new Color(0x2B3CAA) : ACCENT);
                } else {
                    layer.setColor(active ? ACCENT_TINT : SURFACE);
                }
                layer.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 11, 11);
                layer.setColor(isFocusOwner() || primary ? ACCENT : LINE);
                layer.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 11, 11);
                if (primary && isFocusOwner()) {
                    layer.setColor(Color.WHITE);
                    layer.drawRoundRect(4, 4, getWidth() - 9, getHeight() - 9, 8, 8);
                }
            } finally {
                layer.dispose();
            }
            super.paintComponent(graphics);
        }
    }
}
