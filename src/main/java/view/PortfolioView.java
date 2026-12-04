package view;

import interface_adapter.portfolio.PortfolioController;
import presentation.portfolio.PortfolioViewModel;
import use_case.portfolio.HoldingOutputData;
import use_case.portfolio.TransactionOutputData;
import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.beans.PropertyChangeListener;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Swing view for the simulated investment portfolio.
 */
public final class PortfolioView extends JPanel {

    private static final Logger LOGGER = Logger.getLogger(PortfolioView.class.getName());

    private final PortfolioController controller;
    private final PortfolioViewModel viewModel;
    private final String username;
    private final Runnable closePriceFeed;
    private final PropertyChangeListener displayListener =
            event -> SwingUtilities.invokeLater(this::updateDisplay);
    private boolean disposed;

    private final JLabel cashLabel = AppTheme.label("—", AppTheme.TEXT);
    private final JLabel valueLabel = AppTheme.label("—", AppTheme.TEXT);
    private final JLabel profitLossLabel = AppTheme.label("—", AppTheme.TEXT);
    private final JLabel messageLabel = AppTheme.label(" ", AppTheme.MUTED);

    private final JButton buyButton = new JButton("Buy");
    private final JButton sellButton = new JButton("Sell");
    private final JButton refreshButton = new JButton("Refresh");

    private boolean operationInProgress;

    private final StockSearchPanel buyTickerField;
    private final JTextField buyQuantityField = new JTextField(5);

    private final StockSearchPanel sellTickerField;
    private final JTextField sellQuantityField = new JTextField(5);

    private final DefaultTableModel holdingsModel =
            new DefaultTableModel(
                    new String[]{"Ticker", "Quantity", "Avg. Purchase Price",
                            "Current Price", "Market Value"},
                    0
            );

    private final DefaultTableModel transactionsModel =
            new DefaultTableModel(
                    new String[]{"Type", "Ticker", "Quantity", "Price",
                            "Timestamp"},
                    0
            );

    private final JTable holdingsTable = new JTable(holdingsModel);
    private final JTable transactionsTable = new JTable(transactionsModel);


    public PortfolioView(
            PortfolioController controller,
            PortfolioViewModel viewModel,
            String username,
            Runnable closePriceFeed,
            StockSearchPanel buySearchPanel,
            StockSearchPanel sellSearchPanel) {

        this.buyTickerField = Objects.requireNonNull(buySearchPanel);
        this.sellTickerField = Objects.requireNonNull(sellSearchPanel);

        this.closePriceFeed = Objects.requireNonNull(closePriceFeed);
        this.controller = Objects.requireNonNull(controller);
        this.viewModel = Objects.requireNonNull(viewModel);
        this.username = Objects.requireNonNull(username);

        setLayout(new BorderLayout());
        JPanel content = AppTheme.panel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        AppTheme.button(buyButton);
        AppTheme.button(sellButton);
        AppTheme.secondaryButton(refreshButton);
        AppTheme.field(buyQuantityField);
        AppTheme.field(sellQuantityField);

        content.add(createSummaryPanel(), BorderLayout.NORTH);
        content.add(createMainPanel(), BorderLayout.CENTER);
        content.add(createMessagePanel(), BorderLayout.SOUTH);
        add(AppTheme.fitToWindow(content, new Dimension(400, 530)), BorderLayout.CENTER);

        configureTables();
        viewModel.addPropertyChangeListener(displayListener);
        refreshPortfolio();
    }

    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        viewModel.removePropertyChangeListener(displayListener);
        closePriceFeed.run();
    }

    private JPanel createSummaryPanel() {
        JPanel summary = AppTheme.panel(new GridLayout(1, 3, 10, 0));
        summary.add(createSummaryCard("Available Cash", cashLabel));
        summary.add(createSummaryCard("Portfolio Value", valueLabel));
        summary.add(createSummaryCard("Profit / Loss", profitLossLabel));

        JPanel header = AppTheme.panel(new BorderLayout(0, 8));
        header.add(AppTheme.heading("Investment Portfolio"), BorderLayout.NORTH);
        header.add(summary, BorderLayout.CENTER);
        return header;
    }

    private JPanel createSummaryCard(String title, JLabel value) {
        JPanel card = AppTheme.panel(new BorderLayout());
        card.setBackground(AppTheme.SURFACE);
        card.setBorder(AppTheme.section(title));
        value.setFont(value.getFont().deriveFont(Font.BOLD, 20f));
        value.setBorder(BorderFactory.createEmptyBorder(0, 8, 5, 8));
        value.getAccessibleContext().setAccessibleName(title);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private JPanel createMainPanel() {
        GridLayout tradeGrid = new GridLayout(0, 2, 10, 8);
        JPanel trades = AppTheme.panel(tradeGrid);
        JPanel buy = createTradePanel("Buy Stocks", buyTickerField, buyQuantityField, buyButton);
        JPanel sell = createTradePanel("Sell Stocks", sellTickerField, sellQuantityField, sellButton);
        trades.add(buy);
        trades.add(sell);
        buyButton.addActionListener(event -> handleBuy());
        sellButton.addActionListener(event -> handleSell());

        JPanel tables = AppTheme.panel(new GridLayout(2, 1, 0, 8));
        tables.add(createTablePanel("Holdings", holdingsTable));
        tables.add(createTablePanel("Transaction History", transactionsTable));

        JPanel main = AppTheme.panel(new BorderLayout(0, 8) {
            @Override
            public void layoutContainer(Container parent) {
                int formWidth = Math.max(buy.getPreferredSize().width, sell.getPreferredSize().width);
                tradeGrid.setColumns(parent.getWidth() >= 2 * formWidth + tradeGrid.getHgap() ? 2 : 1);
                super.layoutContainer(parent);
            }
        });
        main.add(trades, BorderLayout.NORTH);
        main.add(tables, BorderLayout.CENTER);
        return main;
    }

    private JPanel createTradePanel(String title, StockSearchPanel ticker, JTextField quantity, JButton submit) {
        JPanel fields = AppTheme.panel(new BorderLayout(8, 0));
        fields.add(labeledField("Ticker", ticker), BorderLayout.CENTER);
        fields.add(labeledField("Quantity", quantity), BorderLayout.EAST);
        JPanel action = AppTheme.panel(new BorderLayout());
        action.add(submit, BorderLayout.SOUTH);
        JPanel panel = AppTheme.panel(new BorderLayout(10, 0));
        panel.setBorder(AppTheme.section(title));
        panel.add(fields, BorderLayout.CENTER);
        panel.add(action, BorderLayout.EAST);
        return panel;
    }

    private JPanel labeledField(String text, JComponent input) {
        JLabel label = AppTheme.label(text, AppTheme.MUTED);
        label.setLabelFor(input);
        JPanel panel = AppTheme.panel(new BorderLayout(0, 4));
        panel.add(label, BorderLayout.NORTH);
        panel.add(input, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createTablePanel(String title, JTable table) {
        JPanel panel = AppTheme.panel(new BorderLayout());
        panel.setBorder(AppTheme.section(title));
        table.getAccessibleContext().setAccessibleName(title);
        JScrollPane scroll = new JScrollPane(table);
        AppTheme.scroll(scroll);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createMessagePanel() {
        JPanel panel = AppTheme.panel(new BorderLayout(8, 0));
        refreshButton.addActionListener(event -> refreshPortfolio());
        panel.add(messageLabel, BorderLayout.CENTER);
        panel.add(refreshButton, BorderLayout.EAST);
        return panel;
    }

    private void configureTables() {
        AppTheme.table(holdingsTable);
        AppTheme.table(transactionsTable);
        holdingsTable.setFillsViewportHeight(true);
        transactionsTable.setFillsViewportHeight(true);

        holdingsTable.setAutoCreateRowSorter(true);
        transactionsTable.setAutoCreateRowSorter(true);

        holdingsTable.setDefaultEditor(Object.class, null);
        transactionsTable.setDefaultEditor(Object.class, null);
    }

    private void handleBuy() {
        handleTrade(
                buyTickerField,
                buyQuantityField,
                true
        );
    }

    private void handleSell() {
        handleTrade(
                sellTickerField,
                sellQuantityField,
                false
        );
    }

    private void handleTrade(
            StockSearchPanel tickerField,
            JTextField quantityField,
            boolean isBuy) {

        String ticker = tickerField.getText().trim().toUpperCase();
        String quantityText = quantityField.getText().trim();

        if (ticker.isEmpty() || quantityText.isEmpty()) {
            showMessage("Please enter a ticker and quantity.", false);
            return;
        }

        int quantity;

        try {
            quantity = Integer.parseInt(quantityText);

            if (quantity <= 0) {
                showMessage("Quantity must be positive.", false);
                return;
            }
        }
        catch (NumberFormatException ex) {
            showMessage("Quantity must be a valid integer.", false);
            return;
        }

        if (operationInProgress) {
            return;
        }

        setOperationInProgress(true);
        showProgress("Processing trade...");

        SwingWorker<Void, Void> worker = new SwingWorker<>() {

            @Override
            protected Void doInBackground() {
                if (isBuy) {
                    controller.buy(username, ticker, quantity);
                } else {
                    controller.sell(username, ticker, quantity);
                }

                controller.viewPortfolio(username);
                controller.viewTransactionHistory(username);
                return null;
            }

            @Override
            protected void done() {
                if (disposed) {
                    return;
                }
                setOperationInProgress(false);

                try {
                    get();
                    updateDisplay();

                    String tradeMessage = viewModel.getMessage();
                    boolean tradeSuccess = viewModel.isSuccess();

                    showMessage(tradeMessage, tradeSuccess);

                    if (tradeSuccess) {
                        tickerField.setText("");
                        quantityField.setText("");
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    showMessage("Trade processing was interrupted.", false);
                } catch (java.util.concurrent.ExecutionException ex) {
                    LOGGER.log(Level.WARNING, "Portfolio trade processing failed", ex.getCause());
                    showMessage("Unable to complete the trade.", false);
                }
            }
        };

        worker.execute();
    }

    private void refreshPortfolio() {
        if (operationInProgress) {
            return;
        }

        setOperationInProgress(true);
        showProgress("Refreshing portfolio...");

        SwingWorker<Void, Void> worker = new SwingWorker<>() {

            @Override
            protected Void doInBackground() {
                controller.viewPortfolio(username);
                controller.viewTransactionHistory(username);
                return null;
            }

            @Override
            protected void done() {
                if (disposed) {
                    return;
                }
                setOperationInProgress(false);

                try {
                    get();
                    updateDisplay();
                    showMessage("Portfolio refreshed.", true);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    showMessage("Portfolio refresh was interrupted.", false);
                } catch (java.util.concurrent.ExecutionException ex) {
                    LOGGER.log(Level.WARNING, "Portfolio refresh failed", ex.getCause());
                    showMessage("Unable to load portfolio.", false);
                }
            }
        };

        worker.execute();
    }

    private void setOperationInProgress(boolean inProgress) {
        operationInProgress = inProgress;
        buyButton.setEnabled(!inProgress);
        sellButton.setEnabled(!inProgress);
        refreshButton.setEnabled(!inProgress);
        buyTickerField.setEnabled(!inProgress);
        buyQuantityField.setEnabled(!inProgress);
        sellTickerField.setEnabled(!inProgress);
        sellQuantityField.setEnabled(!inProgress);
    }

    private void updateDisplay() {
        if (disposed) {
            return;
        }
        cashLabel.setText(formatMoney(viewModel.getAvailableCash()));
        valueLabel.setText(formatMoney(viewModel.getPortfolioValue()));
        BigDecimal profitLoss = viewModel.getProfitLoss();
        profitLossLabel.setText(formatMoney(profitLoss));
        profitLossLabel.setForeground(AppTheme.changeColor(profitLoss.signum()));

        holdingsModel.setRowCount(0);

        for (HoldingOutputData holding : viewModel.getHoldings()) {
            holdingsModel.addRow(new Object[]{
                    holding.getTicker(),
                    holding.getQuantity(),
                    formatMoney(holding.getAveragePurchasePrice()),
                    formatMoney(holding.getCurrentPrice()),
                    formatMoney(holding.getMarketValue())
            });
        }

        transactionsModel.setRowCount(0);

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        for (TransactionOutputData transaction : viewModel.getTransactions()) {
            String timestamp = transaction.getTimestamp() == null
                    ? ""
                    : formatter.format(
                            transaction.getTimestamp()
                                    .atZone(java.time.ZoneId.systemDefault()));

            transactionsModel.addRow(new Object[]{
                    transaction.getType(),
                    transaction.getTicker(),
                    transaction.getQuantity(),
                    formatMoney(transaction.getPrice()),
                    timestamp
            });
        }
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) {
            return "$0.00";
        }

        return String.format("$%.2f", amount);
    }

    private void showProgress(String message) {
        messageLabel.setText(message);
        messageLabel.setForeground(AppTheme.MUTED);
    }

    private void showMessage(String message, boolean success) {
        messageLabel.setText(message == null ? "" : message);
        messageLabel.setForeground(success ? AppTheme.GAIN : AppTheme.LOSS);
    }

    public void showSearchError(String message) {
        if (!disposed) {
            showMessage(message, false);
        }
    }
}
