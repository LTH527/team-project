package view;

import entity.Watchlist;
import interface_adapter.watchlist.WatchListController;
import interface_adapter.watchlist.WatchListViewModel;
import interface_adapter.watchlist.WatchlistPresenter;
import org.junit.jupiter.api.Test;
import use_case.watchlist.WatchListDataAccessInterface;
import use_case.watchlist.WatchListInteractor;
import use_case.stock_data.LiveStockPriceDataAccessInterface;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchViewModel;

import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatchlistNavigationTest {
    private final CountDownLatch loadStarted = new CountDownLatch(1);
    private final CountDownLatch finishLoad = new CountDownLatch(1);
    private final AtomicBoolean firstLoad = new AtomicBoolean(true);
    private final CompletableFuture<BiConsumer<String, BigDecimal>> ibmPriceListener = new CompletableFuture<>();
    private volatile List<String> stored = List.of("IBM");
    private WatchlistView first;
    private final WatchListDataAccessInterface account = new WatchListDataAccessInterface() {
        @Override
        public Watchlist get(String username) {
            if (firstLoad.getAndSet(false)) {
                loadStarted.countDown();
                try {
                    assertTrue(finishLoad.await(5, TimeUnit.SECONDS), "Initial account read stayed blocked");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            Watchlist list = new Watchlist();
            stored.forEach(list::addStock);
            return list;
        }

        @Override
        public void save(String username, Watchlist list) {
            stored = list.getStocks();
        }
    };

    @Test
    void reopeningReadsTheEditQueuedBeforeBack() throws Exception {
        WatchListViewModel firstModel = new WatchListViewModel();
        WatchListViewModel reopenedModel = new WatchListViewModel();
        CompletableFuture<List<String>> reopenedList = new CompletableFuture<>();
        reopenedModel.addPropertyChangeListener(event -> reopenedList.complete(reopenedModel.getStockWatchers()));
        SwingUtilities.invokeAndWait(() -> first = open(firstModel));
        try {
            assertTrue(loadStarted.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                first.setGoBackAction(first::dispose);
                descendants(first).filter(JTextField.class::isInstance).map(JTextField.class::cast)
                        .findFirst().orElseThrow().setText("AAPL");
                click(first, "Add");
                click(first, "Back");
                open(reopenedModel);
            });
        } finally {
            finishLoad.countDown();
        }

        assertEquals(List.of("IBM", "AAPL"), reopenedList.get(5, TimeUnit.SECONDS));
        assertEquals(List.of("IBM", "AAPL"), stored);
        SwingUtilities.invokeAndWait(() -> assertEquals(0, stockList(first).getModel().getSize()));
    }

    @Test
    void selectedTickerSurvivesPriceUpdatesAndCanBeRemoved() throws Exception {
        stored = List.of("IBM", "TSLA");
        WatchListViewModel model = new WatchListViewModel();
        BlockingQueue<String> updates = new LinkedBlockingQueue<>();
        SwingUtilities.invokeAndWait(() -> {
            first = open(model);
            model.addPropertyChangeListener(event -> updates.add(model.getChangesText()));
        });
        finishLoad.countDown();
        try {
            assertNextPrice(updates, "IBM", 1.0);
            SwingUtilities.invokeAndWait(() -> stockList(first).setSelectedValue("IBM", false));
            ibmPriceListener.get(5, TimeUnit.SECONDS).accept("IBM", BigDecimal.TEN);
            assertNextPrice(updates, "IBM", 10.0);
            SwingUtilities.invokeAndWait(() -> {
                assertEquals("IBM", stockList(first).getSelectedValue());
                // A refresh can also return the stored symbols in a different order.
                stored = List.of("TSLA", "IBM");
                click(first, "Refresh prices");
            });
            assertNextPrice(updates, "TSLA", 1.0);
            SwingUtilities.invokeAndWait(() -> {
                assertEquals(1, stockList(first).getSelectedIndex());
                assertEquals("IBM", stockList(first).getSelectedValue());
                click(first, "Remove Selected");
            });
            assertNextPrice(updates, "TSLA", 1.0);
            assertEquals(List.of("TSLA"), stored);
            SwingUtilities.invokeAndWait(() -> {
                assertEquals(1, stockList(first).getModel().getSize());
                assertNull(stockList(first).getSelectedValue());
            });
        } finally {
            SwingUtilities.invokeAndWait(first::dispose);
        }
    }

    private static void assertNextPrice(BlockingQueue<String> updates, String symbol, double price)
            throws InterruptedException {
        String text = updates.poll(5, TimeUnit.SECONDS);
        assertNotNull(text, "Timed out waiting for a Watchlist update");
        assertTrue(text.startsWith(String.format("%s: %.2f ", symbol, price)), text);
    }

    private static JList<?> stockList(WatchlistView view) {
        return descendants(view).filter(JList.class::isInstance).map(JList.class::cast)
                .findFirst().orElseThrow();
    }

    private WatchlistView open(WatchListViewModel model) {
        LiveStockPriceDataAccessInterface livePriceDataAccess =
                new LiveStockPriceDataAccessInterface() {
                    @Override
                    public BigDecimal getCurrentPrice(String ticker) {
                        return BigDecimal.ONE;
                    }

                    @Override
                    public Subscription subscribe(
                            String ticker,
                            BiConsumer<String, BigDecimal> listener) {
                        if ("IBM".equals(ticker)) {
                            ibmPriceListener.complete(listener);
                        }
                        return () -> { };
                    }

                    @Override
                    public Subscription addPriceUpdateListener(
                            BiConsumer<String, BigDecimal> listener) {
                        return () -> { };
                    }

                    @Override
                    public void close() {
                    }
                };
        WatchListInteractor interactor =
                new WatchListInteractor(
                        account,
                        (stock, days) -> List.of(1.0),
                        livePriceDataAccess,
                        new WatchlistPresenter(model));

        StockSearchPanel searchPanel = new StockSearchPanel(
                new StockSearchController(inputData -> {}),
                new StockSearchViewModel(),
                symbol -> {},
                message -> {},
                false
        );

        return new WatchlistView(
                new WatchListController(interactor),
                model,
                "test-user",
                searchPanel
        );
    }

    private static void click(WatchlistView view, String label) {
        descendants(view).filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(button -> label.equals(button.getText())).findFirst().orElseThrow().doClick(0);
    }

    private static Stream<Component> descendants(Component component) {
        if (component instanceof Container) {
            return Stream.concat(Stream.of(component), Arrays.stream(((Container) component).getComponents())
                    .flatMap(WatchlistNavigationTest::descendants));
        }
        return Stream.of(component);
    }
}
