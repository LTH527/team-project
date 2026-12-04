package view;

import entity.StockSearchResult;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchState;
import interface_adapter.stock_analysis.StockSearchViewModel;
import view.theme.AppTheme;

import javax.swing.AbstractAction;
import javax.swing.AbstractListModel;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Search bar with scrollable stock suggestions.
 */
public class StockSearchPanel extends JPanel {

    private static final int VISIBLE_ROWS = 8;

    private final StockSearchController controller;
    private final StockSearchViewModel viewModel;
    private final Consumer<String> onSearch;
    private final Consumer<String> onError;

    private final JTextField searchField =
            new JTextField("AAPL");

    private final JButton searchButton =
            new JButton("Search");

    private final JPopupMenu dropdown =
            new JPopupMenu();

    private final JList<StockSearchResult> matches =
            new JList<>();

    private final JScrollPane scrollPane =
            new JScrollPane(matches);

    private boolean selecting = false;
    private boolean loading = false;
    private boolean showSuggestions = false;
    private boolean manualEntryMode = false;

    public StockSearchPanel(
            StockSearchController controller,
            StockSearchViewModel viewModel,
            Consumer<String> onSearch,
            Consumer<String> onError) {

        this(controller, viewModel, onSearch, onError, true);
    }

    public StockSearchPanel(
            StockSearchController controller,
            StockSearchViewModel viewModel,
            Consumer<String> onSearch,
            Consumer<String> onError,
            boolean showSearchButton) {

        this.controller = Objects.requireNonNull(controller);
        this.viewModel = Objects.requireNonNull(viewModel);
        this.onSearch = Objects.requireNonNull(onSearch);
        this.onError = Objects.requireNonNull(onError);

        setLayout(new BorderLayout(10, 0));
        setOpaque(false);
        AppTheme.field(searchField);
        searchField.getAccessibleContext().setAccessibleName("Stock symbol or company name");

        add(searchField, BorderLayout.CENTER);

        if (showSearchButton) {
            AppTheme.button(searchButton);
            add(searchButton, BorderLayout.EAST);
        }
        else {
            searchField.setText("");
            searchField.setColumns(12);
        }

        searchField.setToolTipText(
                "Search by stock symbol or company name");

        configureDropdown();

        viewModel.addPropertyChangeListener(event -> {
            if (StockSearchViewModel.STATE_PROPERTY.equals(
                    event.getPropertyName())) {

                StockSearchState state =
                        (StockSearchState) event.getNewValue();

                if (SwingUtilities.isEventDispatchThread()) {
                    updateDropdown(state.getResults());
                }
                else {
                    SwingUtilities.invokeLater(
                            () -> updateDropdown(state.getResults()));
                }
            }
        });

        searchField.getDocument().addDocumentListener(
                new DocumentListener() {

                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        updateSearch();
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        updateSearch();
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        updateSearch();
                    }
                });

        searchField.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (!loading
                        && !manualEntryMode
                        && isEnabled()
                        && SwingUtilities.isLeftMouseButton(event)
                        && !dropdown.isVisible()) {

                    searchField.selectAll();
                    showSuggestions = true;
                    controller.execute("");
                }
            }
        });

        searchField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                hideDropdown();
            }
        });

        configureKeyboard();

        searchButton.addActionListener(e -> submitSearch());

        searchField.addActionListener(e -> {
            StockSearchResult selected =
                    matches.getSelectedValue();

            if (dropdown.isVisible() && selected != null) {
                selectStock(selected);
            }
            else if (showSearchButton) {
                submitSearch();
            }
        });
    }

    private void configureDropdown() {

        dropdown.setFocusable(false);
        dropdown.setRequestFocusEnabled(false);
        dropdown.setBackground(AppTheme.SURFACE);
        dropdown.setBorder(BorderFactory.createLineBorder(AppTheme.GRID));

        AppTheme.list(matches);
        matches.setFocusable(false);
        matches.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION);

        matches.setFixedCellHeight(26);
        matches.setFixedCellWidth(420);

        matches.setCellRenderer(
                new DefaultListCellRenderer() {

                    @Override
                    public java.awt.Component
                    getListCellRendererComponent(
                            JList<?> list,
                            Object value,
                            int index,
                            boolean selected,
                            boolean focused) {

                        StockSearchResult stock =
                                (StockSearchResult) value;

                        String label = stock.getSymbol()
                                + "   "
                                + stock.getCompanyName();

                        return super.getListCellRendererComponent(
                                list, label, index,
                                selected, focused);
                    }
                });

        scrollPane.setFocusable(false);

        scrollPane.getVerticalScrollBar()
                .setFocusable(false);

        scrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        scrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);

        AppTheme.scroll(scrollPane);
        scrollPane.setBorder(
                BorderFactory.createEmptyBorder());

        dropdown.add(scrollPane);

        matches.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {

                int index = matches.locationToIndex(
                        event.getPoint());

                Rectangle bounds = index < 0
                        ? null
                        : matches.getCellBounds(index, index);

                if (SwingUtilities.isLeftMouseButton(event)
                        && bounds != null
                        && bounds.contains(event.getPoint())) {

                    selectStock(
                            matches.getModel().getElementAt(index));
                }
            }
        });
    }

    private void configureKeyboard() {

        InputMap inputMap =
                searchField.getInputMap(JComponent.WHEN_FOCUSED);

        ActionMap actionMap = searchField.getActionMap();

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0),
                "nextStock");

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0),
                "previousStock");

        inputMap.put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                "closeDropdown");

        actionMap.put("nextStock", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                moveSelection(1);
            }
        });

        actionMap.put("previousStock", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                moveSelection(-1);
            }
        });

        actionMap.put("closeDropdown", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                hideDropdown();
            }
        });
    }

    private void moveSelection(int direction) {

        if (loading || manualEntryMode || !isEnabled()) {
            return;
        }

        if (!dropdown.isVisible()) {
            showSuggestions = true;
            controller.execute(searchField.getText().trim());
        }

        int size = matches.getModel().getSize();

        if (!dropdown.isVisible() || size == 0) {
            return;
        }

        int selected = matches.getSelectedIndex();

        int next;

        if (selected < 0) {
            next = direction > 0 ? 0 : size - 1;
        }
        else {
            next = Math.max(0,
                    Math.min(size - 1, selected + direction));
        }

        matches.setSelectedIndex(next);
        matches.ensureIndexIsVisible(next);
    }

    private void updateSearch() {

        if (selecting || loading || manualEntryMode
                || !isEnabled()
                || !searchField.isFocusOwner()) {
            return;
        }

        showSuggestions = true;

        controller.execute(searchField.getText().trim());
    }

    private void updateDropdown(
            List<StockSearchResult> results) {

        if (!showSuggestions
                || loading
                || manualEntryMode
                || !isEnabled()
                || !searchField.isShowing()
                || !searchField.isFocusOwner()) {
            return;
        }

        if (results == null || results.isEmpty()) {
            dropdown.setVisible(false);
            matches.clearSelection();
            matches.setModel(new DefaultListModel<>());
            return;
        }

        matches.setModel(new AbstractListModel<>() {

            @Override
            public int getSize() {
                return results.size();
            }

            @Override
            public StockSearchResult getElementAt(int index) {
                return results.get(index);
            }
        });

        matches.clearSelection();
        matches.ensureIndexIsVisible(0);

        int rows = Math.min(results.size(), VISIBLE_ROWS);

        int width = Math.max(440, searchField.getWidth());
        int height = rows * matches.getFixedCellHeight() + 4;

        Dimension size = new Dimension(width, height);

        scrollPane.setPreferredSize(size);
        dropdown.setPopupSize(size);

        if (!dropdown.isVisible()) {
            dropdown.show(
                    searchField, 0, searchField.getHeight());
        }
        else {
            dropdown.revalidate();
            dropdown.repaint();
        }
    }

    private void selectStock(StockSearchResult stock) {

        selecting = true;

        try {
            searchField.setText(stock.getSymbol());

            searchField.setCaretPosition(
                    stock.getSymbol().length());
        }
        finally {
            selecting = false;
        }

        hideDropdown();
    }

    private void hideDropdown() {
        showSuggestions = false;
        dropdown.setVisible(false);
        matches.clearSelection();
    }

    private void submitSearch() {

        if (loading) {
            return;
        }

        hideDropdown();

        String input = searchField.getText().trim();

        if (input.isEmpty()) {
            onError.accept("Please enter a stock.");
            return;
        }

        controller.execute(input);

        StockSearchState state = viewModel.getState();

        for (StockSearchResult stock : state.getResults()) {

            if (stock.getSymbol().equalsIgnoreCase(input)
                    || stock.getCompanyName()
                    .equalsIgnoreCase(input)) {

                onSearch.accept(stock.getSymbol());
                return;
            }
        }

        if (!state.getErrorMessage().isEmpty()) {
            onError.accept(state.getErrorMessage());
        }
        else {
            onError.accept(
                    "Stock not found in supported stock list.");
        }
    }

    public void setLoading(boolean loading) {
        this.loading = loading;
        searchButton.setEnabled(isEnabled() && !loading);
        searchField.setEnabled(isEnabled() && !loading);

        if (loading) {
            hideDropdown();
        }
    }

    public void setManualEntryMode(boolean manualEntryMode) {
        this.manualEntryMode = manualEntryMode;

        if (manualEntryMode) {
            hideDropdown();
            searchField.setToolTipText(
                    "Stock directory unavailable. Enter a ticker manually.");
        }
        else {
            searchField.setToolTipText(
                    "Search by stock symbol or company name");
        }
    }

    public String getText() {
        return searchField.getText();
    }

    public void setText(String text) {
        selecting = true;

        try {
            searchField.setText(text);
        }
        finally {
            selecting = false;
        }

        hideDropdown();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);

        if (searchField != null) {
            searchField.setEnabled(enabled && !loading);
        }

        if (searchButton != null) {
            searchButton.setEnabled(enabled && !loading);
        }

        if (!enabled && dropdown != null) {
            hideDropdown();
        }
    }
}
