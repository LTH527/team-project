package view;

import interface_adapter.portfolio.PortfolioController;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchViewModel;
import org.junit.jupiter.api.Test;
import presentation.portfolio.PortfolioViewModel;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortfolioViewTest {

    @Test
    void tradeFormsStackInANarrowWindowAndReturnToTwoColumnsWhenWidened() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel buy = createSearchPanel();
            StockSearchPanel sell = createSearchPanel();
            PortfolioView view = new PortfolioView(
                    new PortfolioController(input -> {}), new PortfolioViewModel(), "investor", () -> {}, buy, sell);
            try {
                view.setSize(1100, 750);
                layoutTree(view);
                assertEquals(positionIn(view, buy).y, positionIn(view, sell).y);
                assertTrue(positionIn(view, sell).x > positionIn(view, buy).x);

                view.setSize(480, 360);
                layoutTree(view);
                assertEquals(positionIn(view, buy).x, positionIn(view, sell).x);
                assertTrue(positionIn(view, sell).y > positionIn(view, buy).y);
                assertTrue(buy.getWidth() >= buy.getPreferredSize().width);

                view.setSize(1440, 900);
                layoutTree(view);
                assertEquals(positionIn(view, buy).y, positionIn(view, sell).y);
                assertTrue(positionIn(view, sell).x > positionIn(view, buy).x);
            } finally {
                view.dispose();
            }
        });
    }

    private Point positionIn(PortfolioView view, Component component) {
        return SwingUtilities.convertPoint(component, 0, 0, view);
    }

    private void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container) {
                layoutTree((Container) child);
            }
        }
    }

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
