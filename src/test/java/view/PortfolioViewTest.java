package view;

import interface_adapter.portfolio.PortfolioController;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchViewModel;
import org.junit.jupiter.api.Test;
import presentation.portfolio.PortfolioViewModel;

import javax.swing.SwingUtilities;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PortfolioViewTest {

    @Test
    void disposingThePortfolioReleasesItsPriceFeedOnce()
            throws Exception {

        AtomicInteger closes = new AtomicInteger();

        SwingUtilities.invokeAndWait(() -> {
            PortfolioView view = new PortfolioView(
                    new PortfolioController(input -> {}),
                    new PortfolioViewModel(),
                    "investor",
                    closes::incrementAndGet,
                    createSearchPanel(),
                    createSearchPanel()
            );

            view.dispose();
            view.dispose();
        });

        assertEquals(1, closes.get());
    }

    private StockSearchPanel createSearchPanel() {
        return new StockSearchPanel(
                new StockSearchController(input -> {}),
                new StockSearchViewModel(),
                symbol -> {},
                message -> {},
                false
        );
    }
}
