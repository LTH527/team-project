package view;

import interface_adapter.stock_analysis.StockAnalysisController;
import interface_adapter.stock_analysis.StockAnalysisState;
import interface_adapter.stock_analysis.StockAnalysisViewModel;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchViewModel;
import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.Collections;

/**
 * Swing view for analyzing a single stock.
 */
public class StockAnalysisView extends JPanel
        implements PropertyChangeListener {

    private final StockAnalysisController controller;
    private final StockSearchPanel searchPanel;
    private final JLabel statusLabel;
    private final JTextArea resultArea;
    private final StockPriceChartPanel chartPanel;
    private final JButton retryButton = new JButton("Retry");
    private Runnable retryAction;

    public StockAnalysisView(
            StockAnalysisController controller,
            StockAnalysisViewModel viewModel,
            StockSearchController searchController,
            StockSearchViewModel searchViewModel) {

        this.controller = Objects.requireNonNull(controller);
        Objects.requireNonNull(viewModel);

        setLayout(new BorderLayout());
        JPanel content = AppTheme.panel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        searchPanel = new StockSearchPanel(
                searchController,
                searchViewModel,
                this::searchStock,
                this::showSearchError
        );

        statusLabel = AppTheme.label("Enter a stock symbol.", AppTheme.MUTED);
        resultArea = new JTextArea(7, 0);
        AppTheme.textArea(resultArea);
        resultArea.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        resultArea.setEditable(false);
        resultArea.setFont(
                new Font(Font.MONOSPACED, Font.PLAIN, 14));

        AppTheme.secondaryButton(retryButton);
        retryButton.setVisible(false);
        retryButton.setEnabled(false);

        retryButton.addActionListener(event -> {
            if (retryAction != null && retryButton.isEnabled()) {
                setDirectoryLoading(true);
                retryAction.run();
            }
        });

        JPanel statusPanel = AppTheme.panel(
                new BorderLayout(10, 0));

        statusPanel.add(statusLabel, BorderLayout.CENTER);
        statusPanel.add(retryButton, BorderLayout.EAST);

        JPanel topPanel = AppTheme.panel(
                new BorderLayout(0, 10));

        topPanel.add(AppTheme.heading("Analyze a stock"), BorderLayout.NORTH);
        topPanel.add(searchPanel, BorderLayout.CENTER);
        topPanel.add(statusPanel, BorderLayout.SOUTH);

        content.add(topPanel, BorderLayout.NORTH);
        chartPanel = new StockPriceChartPanel();

        JScrollPane resultScroll = new JScrollPane(resultArea);
        AppTheme.scroll(resultScroll);
        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                chartPanel,
                resultScroll
        );

        BasicSplitPaneUI splitUI = new BasicSplitPaneUI();
        splitPane.setUI(splitUI);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setBackground(AppTheme.BACKGROUND);
        splitUI.getDivider().setBorder(BorderFactory.createEmptyBorder());
        splitUI.getDivider().setBackground(AppTheme.GRID);
        splitPane.setDividerSize(5);
        splitPane.setResizeWeight(0.65);

        content.add(splitPane, BorderLayout.CENTER);
        add(AppTheme.fitToWindow(content, new Dimension(360, 390)), BorderLayout.CENTER);

        viewModel.addPropertyChangeListener(this);
    }

    public void setRetryAction(Runnable retryAction) {
        this.retryAction = Objects.requireNonNull(retryAction);
    }

    public void setDirectoryLoading(boolean loading) {
        searchPanel.setLoading(loading);
        statusLabel.setForeground(AppTheme.MUTED);

        retryButton.setVisible(false);
        retryButton.setEnabled(false);

        if (loading) {
            statusLabel.setText("Loading stock directory...");
        }
        else {
            statusLabel.setText("Enter a stock symbol.");
        }
    }

    public void showDirectoryError() {
        searchPanel.setLoading(true);

        statusLabel.setForeground(AppTheme.LOSS);
        statusLabel.setText(
                "Stock directory unavailable. Please try again.");

        retryButton.setVisible(true);
        retryButton.setEnabled(retryAction != null);
    }


    private void searchStock(String symbol) {

        searchPanel.setLoading(true);
        statusLabel.setForeground(AppTheme.MUTED);
        statusLabel.setText("Loading stock data...");

        SwingWorker<Void, Void> worker = new SwingWorker<>() {

            @Override
            protected Void doInBackground() {
                controller.execute(symbol);
                return null;
            }

            @Override
            protected void done() {
                searchPanel.setLoading(false);

                try {
                    get();
                }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showSearchError("Search interrupted.");
                }
                catch (ExecutionException exception) {
                    showSearchError(
                            "Unexpected error while loading stock data.");
                }
            }
        };

        worker.execute();
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {
        if (StockAnalysisViewModel.STATE_PROPERTY
                .equals(event.getPropertyName())) {

            StockAnalysisState state =
                    (StockAnalysisState) event.getNewValue();

            SwingUtilities.invokeLater(() -> updateView(state));
        }
    }

    private void showSearchError(String message) {

        statusLabel.setForeground(AppTheme.LOSS);
        statusLabel.setText(message);
        resultArea.setText("");

        chartPanel.setClosingPrices(
                Collections.emptyNavigableMap());
    }

    private void updateView(StockAnalysisState state) {
        if (!state.getErrorMessage().isEmpty()) {
            showSearchError(state.getErrorMessage());
            return;
        }

        statusLabel.setForeground(AppTheme.MUTED);
        if (state.getClosingPrices().isEmpty()) {
            statusLabel.setText("No stock data available.");
            resultArea.setText("");
            chartPanel.setClosingPrices(Collections.emptyNavigableMap());
            return;
        }

        chartPanel.setClosingPrices(state.getClosingPrices());

        statusLabel.setText(
                "Analysis loaded: " + state.getSymbol());

        StringBuilder result = new StringBuilder();
        result.append("Symbol: ")
                .append(state.getSymbol()).append("\n");

        result.append("Latest Close: ")
                .append(state.getClosingPrices()
                        .lastEntry().getValue())
                .append("\n");

        result.append("Historical Records: ")
                .append(state.getClosingPrices().size())
                .append("\n\n");

        result.append("Recent Closing Prices:\n");

        int count = 0;

        for (Map.Entry<LocalDate, BigDecimal> entry
                : state.getClosingPrices()
                .descendingMap().entrySet()) {

            if (count >= 10) {
                break;
            }

            result.append(entry.getKey())
                    .append(" : ")
                    .append(entry.getValue())
                    .append("\n");

            count++;
        }

        resultArea.setText(result.toString());
        resultArea.setCaretPosition(0);
    }
}
