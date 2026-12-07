package view.theme;

import com.sun.jna.Platform;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.LayoutManager;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/** Shared colors and controls for the stock analysis screens. */
public final class AppTheme {
    public static final Color BACKGROUND = Color.BLACK;
    public static final Color SURFACE = new Color(23, 25, 29);
    public static final Color TEXT = new Color(236, 238, 241);
    public static final Color MUTED = new Color(169, 176, 185);
    public static final Color GRID = new Color(61, 66, 74);
    public static final Color GAIN = new Color(77, 221, 147);
    public static final Color LOSS = new Color(255, 115, 126);

    private AppTheme() { }

    /** Create a stock application window that tracks native full-screen transitions. */
    public static JFrame frame(String title) {
        JFrame frame = new JFrame(title);
        if (Platform.isMac()) {
            MacFullScreen.install();
        }
        return frame;
    }

    public static Color changeColor(int sign) {
        if (sign > 0) return GAIN;
        if (sign < 0) return LOSS;
        return TEXT;
    }

    public static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(BACKGROUND);
        return panel;
    }

    public static JLabel label(String text, Color color) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        return label;
    }

    public static JLabel heading(String text) {
        JLabel title = label(text, TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        return title;
    }

    public static TitledBorder section(String text) {
        Border frame = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GRID),
                BorderFactory.createEmptyBorder(3, 6, 4, 6));
        return BorderFactory.createTitledBorder(frame, text, TitledBorder.LEADING, TitledBorder.TOP, null, MUTED);
    }

    public static void field(JTextField field) {
        field.setOpaque(true);
        field.setBackground(SURFACE);
        field.setForeground(TEXT);
        field.setCaretColor(TEXT);
        field.setSelectionColor(GRID);
        field.setSelectedTextColor(TEXT);
        field.setDisabledTextColor(MUTED);
        outline(field, 5, 8);
    }

    public static void button(JButton button) {
        styleButton(button, TEXT, BACKGROUND);
    }

    public static void secondaryButton(JButton button) {
        styleButton(button, SURFACE, TEXT);
    }

    private static void styleButton(JButton button, Color background, Color foreground) {
        button.setUI(new BasicButtonUI());
        button.setOpaque(true);
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        outline(button, 5, 14);
    }

    public static void period(JComboBox<?> combo) {
        combo.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                return new BasicArrowButton(SwingConstants.SOUTH, SURFACE, SURFACE, TEXT, SURFACE);
            }
        });
        combo.setBackground(SURFACE);
        combo.setForeground(TEXT);
        outline(combo, 1, 4);
    }

    private static void outline(JComponent component, int vertical, int horizontal) {
        Border padding = BorderFactory.createEmptyBorder(vertical, horizontal, vertical, horizontal);
        Border unfocused = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GRID), padding);
        Border focused = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MUTED, 1), padding);
        component.setBorder(unfocused);
        component.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) { component.setBorder(focused); }
            @Override
            public void focusLost(FocusEvent event) { component.setBorder(unfocused); }
        });
    }

    public static void textArea(JTextArea area) {
        area.setBackground(SURFACE);
        area.setForeground(TEXT);
        area.setCaretColor(TEXT);
        area.setSelectionColor(GRID);
        area.setSelectedTextColor(TEXT);
    }

    public static void list(JList<?> list) {
        list.setBackground(SURFACE);
        list.setForeground(TEXT);
        list.setSelectionBackground(GRID);
        list.setSelectionForeground(TEXT);
    }

    public static JScrollPane scroll(JScrollPane pane) {
        pane.setBackground(BACKGROUND);
        pane.getViewport().setBackground(SURFACE);
        pane.setBorder(BorderFactory.createLineBorder(GRID));
        styleScrollBar(pane.getVerticalScrollBar());
        styleScrollBar(pane.getHorizontalScrollBar());
        return pane;
    }

    /** Fill the viewport, with scrollbars only below the content's usable size. */
    public static JScrollPane fitToWindow(JPanel content, Dimension minimumContentSize) {
        JPanel page = panel(new BorderLayout());
        page.setPreferredSize(minimumContentSize);
        page.add(content, BorderLayout.CENTER);
        JScrollPane pane = scroll(new JScrollPane(page));
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.getHorizontalScrollBar().setUnitIncrement(20);
        pane.getVerticalScrollBar().setUnitIncrement(20);
        return pane;
    }

    private static void styleScrollBar(JScrollBar bar) {
        bar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                trackColor = SURFACE;
                thumbColor = GRID;
                thumbDarkShadowColor = thumbHighlightColor = thumbLightShadowColor = GRID;
            }

            @Override
            protected JButton createDecreaseButton(int direction) {
                return new BasicArrowButton(direction, SURFACE, GRID, MUTED, SURFACE);
            }

            @Override
            protected JButton createIncreaseButton(int direction) {
                return createDecreaseButton(direction);
            }
        });
    }

    public static void showError(Component owner, String message, String title) {
        JOptionPane pane = new JOptionPane(message, JOptionPane.ERROR_MESSAGE);
        JDialog dialog = pane.createDialog(owner, title);
        try {
            styleDialog(pane);
            dialog.pack();
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
        } finally {
            dialog.dispose();
        }
    }

    private static void styleDialog(Component component) {
        component.setBackground(BACKGROUND);
        component.setForeground(TEXT);
        if (component instanceof JButton) {
            button((JButton) component);
        } else if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                styleDialog(child);
            }
        }
    }

    public static void tabs(JTabbedPane tabs) {
        tabs.setBackground(BACKGROUND);
        tabs.setForeground(TEXT);
        tabs.setUI(new BasicTabbedPaneUI() {
            @Override
            protected void installDefaults() {
                super.installDefaults();
                highlight = lightHighlight = shadow = darkShadow = GRID;
                focus = MUTED;
            }
            @Override
            protected void paintTabBackground(Graphics g, int placement, int index, int x, int y,
                                               int width, int height, boolean selected) {
                g.setColor(selected ? SURFACE : BACKGROUND);
                g.fillRect(x, y, width, height);
            }
            @Override
            protected void paintContentBorder(Graphics g, int placement, int selectedIndex) { }
        });
    }

    public static void table(JTable table) {
        table.setForeground(TEXT);
        table.setBackground(SURFACE);
        table.setSelectionBackground(GRID);
        table.setSelectionForeground(TEXT);
        table.setGridColor(GRID);
        table.setShowVerticalLines(false);
        table.setRowHeight(26);
        table.getTableHeader().setBackground(BACKGROUND);
        table.getTableHeader().setForeground(MUTED);
        TableCellRenderer headerRenderer = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, value, selected, focused, row, column) -> {
            Component header = headerRenderer.getTableCellRendererComponent(t, value, selected, focused, row, column);
            header.setBackground(BACKGROUND);
            header.setForeground(MUTED);
            if (header instanceof JLabel) {
                JLabel label = (JLabel) header;
                label.setOpaque(true);
                label.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            }
            return header;
        });
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int column) {
                super.getTableCellRendererComponent(t, value, selected, focus, row, column);
                setBorder(BorderFactory.createCompoundBorder(getBorder(),
                        BorderFactory.createEmptyBorder(2, 5, 2, 5)));
                return this;
            }
        });
    }
}
