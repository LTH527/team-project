package view;

import interface_adapter.watchlist.WatchListController;
import interface_adapter.watchlist.WatchListViewModel;

import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class WatchlistView extends JPanel implements PropertyChangeListener {

    private static final WatchlistTaskQueue ACCOUNT_TASKS = new WatchlistTaskQueue();
    private final WatchListViewModel viewModel;
    private final String username;
    private final Runnable closePriceFeed;
    private volatile boolean disposed;

    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> stockList = new JList<>(listModel);
    private final StockSearchPanel stockWatcherField;
    private final JTextArea changesArea = new JTextArea(6, 25);
    private final JLabel messageLabel = AppTheme.label(" ", AppTheme.MUTED);
    private Map<String, Integer> changeDirections = Map.of();

    private final JButton backButton = new JButton("Back");

    public WatchlistView(
            WatchListController controller,
            WatchListViewModel viewModel,
            String userName,
            StockSearchPanel stockSearchPanel) {
        this(controller, viewModel, userName, stockSearchPanel, () -> { });
    }

    public WatchlistView(
            WatchListController controller,
            WatchListViewModel viewModel,
            String userName,
            StockSearchPanel stockSearchPanel,
            Runnable closePriceFeed) {
        this.viewModel = viewModel;
        this.username = userName;
        this.closePriceFeed = closePriceFeed;

        this.stockWatcherField = stockSearchPanel;

        viewModel.addPropertyChangeListener(this);
        setLayout(new BorderLayout());
        setBackground(AppTheme.BACKGROUND);
        JPanel content = AppTheme.panel(new BorderLayout(0, 12));
        content.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JButton addButton = new JButton("Add");
        AppTheme.button(addButton);
        JPanel search = AppTheme.panel(new BorderLayout(6, 0));
        search.add(AppTheme.label("Ticker", AppTheme.MUTED), BorderLayout.WEST);
        search.add(stockWatcherField, BorderLayout.CENTER);
        search.add(addButton, BorderLayout.EAST);
        JPanel header = AppTheme.panel(new BorderLayout(0, 6));
        JPanel titleBar = AppTheme.panel(new BorderLayout());
        titleBar.add(AppTheme.heading("Watchlist"), BorderLayout.WEST);
        AppTheme.secondaryButton(backButton);
        backButton.setVisible(false);
        titleBar.add(backButton, BorderLayout.EAST);
        header.add(titleBar, BorderLayout.NORTH);
        header.add(search, BorderLayout.CENTER);
        content.add(header, BorderLayout.NORTH);

        AppTheme.list(stockList);
        stockList.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
        stockList.getAccessibleContext().setAccessibleName("Saved tickers");
        ListCellRenderer<? super String> renderer = stockList.getCellRenderer();
        stockList.setCellRenderer((list, symbol, index, selected, focused) -> {
            Component cell = renderer.getListCellRendererComponent(list, symbol, index, selected, focused);
            cell.setForeground(AppTheme.changeColor(changeDirections.getOrDefault(symbol, 0)));
            return cell;
        });
        JScrollPane tickers = new JScrollPane(stockList);
        AppTheme.scroll(tickers);
        tickers.setBorder(AppTheme.section("Saved tickers"));
        tickers.setPreferredSize(new Dimension(190, 150));

        AppTheme.textArea(changesArea);
        changesArea.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
        changesArea.setEditable(false);
        changesArea.getAccessibleContext().setAccessibleName("Latest prices and daily changes");
        JScrollPane quotes = new JScrollPane(changesArea);
        AppTheme.scroll(quotes);
        quotes.setBorder(AppTheme.section("Price and daily change"));

        JPanel prices = AppTheme.panel(new GridBagLayout());
        GridBagConstraints pane = new GridBagConstraints();
        pane.fill = GridBagConstraints.BOTH;
        pane.weighty = 1;
        pane.weightx = 0.3;
        pane.insets = new Insets(0, 0, 0, 12);
        prices.add(tickers, pane);
        pane.weightx = 0.7;
        pane.insets = new Insets(0, 0, 0, 0);
        prices.add(quotes, pane);
        content.add(prices, BorderLayout.CENTER);

        JButton removeButton = new JButton("Remove Selected");
        JButton refreshButton = new JButton("Refresh prices");
        AppTheme.secondaryButton(removeButton);
        AppTheme.secondaryButton(refreshButton);
        JPanel actions = AppTheme.panel(new FlowLayout(FlowLayout.LEADING, 6, 4));
        actions.add(removeButton);
        actions.add(refreshButton);
        JPanel footer = AppTheme.panel(new BorderLayout(0, 4));
        footer.add(actions, BorderLayout.NORTH);
        footer.add(messageLabel, BorderLayout.SOUTH);
        content.add(footer, BorderLayout.SOUTH);
        add(AppTheme.fitToWindow(content, new Dimension(325, 260)), BorderLayout.CENTER);

        addButton.addActionListener(event -> {
            String stockWatcher = stockWatcherField.getText();
            runInBackground(() -> {
                controller.addStock(userName, stockWatcher);
                if (viewModel.getErrorMessage() == null) {
                    SwingUtilities.invokeLater(() -> {
                        if (!disposed && stockWatcher.equals(stockWatcherField.getText())) {
                            stockWatcherField.setText("");
                        }
                    });
                }
            });
        });

        removeButton.addActionListener(event -> {
            String selected = stockList.getSelectedValue();
            if(selected == null){
                showSearchError("No stock selected");
            }
            else{
                runInBackground(() -> controller.removeStock(userName, selected));
            }
        });

        refreshButton.addActionListener(event -> loadInBackground(() -> controller.getChanges(username)));
        loadInBackground(() -> controller.showWatchList(username));
    }

    public void showSearchError(String message) {
        if (!disposed) {
            messageLabel.setForeground(AppTheme.LOSS);
            messageLabel.setText(message);
        }
    }

    private void runInBackground(Runnable task) {
        if (!disposed) {
            messageLabel.setForeground(AppTheme.MUTED);
            messageLabel.setText("Loading");
            ACCOUNT_TASKS.execute(username, task);
        }
    }

    private void loadInBackground(Runnable load) {
        runInBackground(() -> {
            if (!disposed) {
                load.run();
            }
        });
    }

    @Override
    public void propertyChange(PropertyChangeEvent event){
        List<String> stockWatchers = List.copyOf(viewModel.getStockWatchers());
        String changes = viewModel.getChangesText();
        Map<String, Integer> directions = viewModel.getChangeDirections();
        String error = viewModel.getErrorMessage();
        SwingUtilities.invokeLater(() -> {
            if (disposed) {
                return;
            }
            changeDirections = directions;
            updateStockList(stockWatchers);
            stockList.repaint();
            changesArea.setText(changes);
            messageLabel.setForeground(error == null ? AppTheme.MUTED : AppTheme.LOSS);
            messageLabel.setText(error == null ? " " : error);
        });
    }

    private void updateStockList(List<String> symbols) {
        if (symbols.equals(Collections.list(listModel.elements()))) {
            return;
        }

        List<String> selectedSymbols = stockList.getSelectedValuesList();
        listModel.clear();
        listModel.addAll(symbols);
        for (String symbol : selectedSymbols) {
            int index = listModel.indexOf(symbol);
            if (index >= 0) {
                stockList.addSelectionInterval(index, index);
            }
        }
    }

    public void setGoBackAction(Runnable action){
        backButton.addActionListener(event -> action.run());
        backButton.setVisible(true);
    }

    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        viewModel.removePropertyChangeListener(this);
        closePriceFeed.run();
    }
}
