package view;

import interface_adapter.watchlist.WatchListController;
import interface_adapter.watchlist.WatchListViewModel;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Collections;
import java.util.List;

public class WatchlistView extends JPanel implements PropertyChangeListener {

    private static final WatchlistTaskQueue ACCOUNT_TASKS = new WatchlistTaskQueue();
    private final WatchListController controller;
    private final WatchListViewModel viewModel;
    private final String username;
    private final Runnable closePriceFeed;
    private volatile boolean disposed;

    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> stockList = new JList<>(listModel);
    private final StockSearchPanel stockWatcherField;
    private final JTextArea changesArea = new JTextArea(6, 25);
    private final JLabel messageLabel = new JLabel(" ");

    private final JButton backButton = new JButton("Back");
    private final JButton explorerButton = new JButton("Open Stock Explorer");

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
        this.controller = controller;
        this.viewModel = viewModel;
        this.username = userName;
        this.closePriceFeed = closePriceFeed;

        this.stockWatcherField = stockSearchPanel;

        viewModel.addPropertyChangeListener(this);
        setLayout(new BorderLayout(5, 5));

        // add stock
        JPanel topPanel = new JPanel();
        JButton addButton = new JButton("Add");
        topPanel.add(new JLabel("Ticker"));
        topPanel.add(stockWatcherField);
        topPanel.add(addButton);
        add(topPanel, BorderLayout.NORTH);

        //List of stockwatchers(tickers) w/ latest changes
        changesArea.setEditable(false);
        JPanel centerPanel = new JPanel(new GridLayout(1, 2, 5, 5));
        centerPanel.add(new JScrollPane(stockList));
        centerPanel.add(new JScrollPane(changesArea));
        add(centerPanel, BorderLayout.CENTER);

        //buttons and message at the bottom
        JPanel bottomPanek = new JPanel(new GridLayout(2, 1));
        JPanel buttonPanel = new JPanel();
        JButton removeButton = new JButton("Remove Selected");
        JButton refreshButton = new JButton("Refresh prices");
        buttonPanel.add(removeButton);
        buttonPanel.add(refreshButton);
        buttonPanel.add(explorerButton);
        buttonPanel.add(backButton);
        bottomPanek.add(buttonPanel);
        bottomPanek.add(messageLabel);
        add(bottomPanek, BorderLayout.SOUTH);

        //Navigation buttons
        explorerButton.setVisible(false);
        backButton.setVisible(false);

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
                messageLabel.setText("No stock selected");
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
            messageLabel.setText(message);
        }
    }

    private void runInBackground(Runnable task) {
        if (!disposed) {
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
        String error = viewModel.getErrorMessage();
        SwingUtilities.invokeLater(() -> {
            if (disposed) {
                return;
            }
            updateStockList(stockWatchers);
            changesArea.setText(changes);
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

    public void setOpenStockExplorerAction(Runnable action){
        explorerButton.addActionListener(event -> action.run());
        explorerButton.setVisible(true);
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
