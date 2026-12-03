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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatchlistNavigationTest {
    private final CountDownLatch loadStarted = new CountDownLatch(1);
    private final CountDownLatch finishLoad = new CountDownLatch(1);
    private final AtomicBoolean firstLoad = new AtomicBoolean(true);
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
        SwingUtilities.invokeAndWait(() -> assertEquals(0,
                descendants(first).filter(JList.class::isInstance).map(JList.class::cast)
                        .findFirst().orElseThrow().getModel().getSize()));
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
                        (stock, days) -> List.of(),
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
