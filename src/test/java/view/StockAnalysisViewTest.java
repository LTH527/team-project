package view;

import interface_adapter.stock_analysis.StockAnalysisController;
import interface_adapter.stock_analysis.StockAnalysisViewModel;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchViewModel;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockAnalysisViewTest {

    private StockAnalysisView createView() {
        return new StockAnalysisView(
                new StockAnalysisController(inputData -> {}),
                new StockAnalysisViewModel(),
                new StockSearchController(inputData -> {}),
                new StockSearchViewModel()
        );
    }

    private JButton findButton(
            Container container, String text) {

        for (Component component : container.getComponents()) {
            if (component instanceof JButton) {
                JButton button = (JButton) component;

                if (text.equals(button.getText())) {
                    return button;
                }
            }

            if (component instanceof Container) {
                JButton result =
                        findButton((Container) component, text);

                if (result != null) {
                    return result;
                }
            }
        }

        return null;
    }

    @Test
    void initialRetryButtonHiddenTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockAnalysisView view = createView();

            JButton retry = findButton(view, "Retry");

            assertNotNull(retry);
            assertFalse(retry.isVisible());
            assertFalse(retry.isEnabled());
        });
    }

    @Test
    void directoryLoadingTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockAnalysisView view = createView();

            view.setDirectoryLoading(true);

            JButton retry = findButton(view, "Retry");
            JButton search = findButton(view, "Search");

            assertFalse(retry.isVisible());
            assertFalse(retry.isEnabled());
            assertFalse(search.isEnabled());
        });
    }

    @Test
    void directoryFailureTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockAnalysisView view = createView();

            view.setRetryAction(() -> {});
            view.showDirectoryError();

            JButton retry = findButton(view, "Retry");
            JButton search = findButton(view, "Search");

            assertTrue(retry.isVisible());
            assertTrue(retry.isEnabled());
            assertFalse(search.isEnabled());
        });
    }

    @Test
    void retryActionTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockAnalysisView view = createView();

            AtomicInteger attempts = new AtomicInteger();

            view.setRetryAction(attempts::incrementAndGet);
            view.showDirectoryError();

            JButton retry = findButton(view, "Retry");

            retry.doClick(0);

            assertEquals(1, attempts.get());
            assertFalse(retry.isVisible());
            assertFalse(retry.isEnabled());

            // Repeated clicks must not start another request.
            retry.doClick(0);

            assertEquals(1, attempts.get());
        });
    }

    @Test
    void retrySuccessTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockAnalysisView view = createView();

            view.setRetryAction(
                    () -> view.setDirectoryLoading(false));

            view.showDirectoryError();

            JButton retry = findButton(view, "Retry");
            JButton search = findButton(view, "Search");

            retry.doClick(0);

            assertFalse(retry.isVisible());
            assertFalse(retry.isEnabled());
            assertTrue(search.isEnabled());
        });
    }

    @Test
    void retryFailureTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockAnalysisView view = createView();

            AtomicInteger attempts = new AtomicInteger();

            view.setRetryAction(() -> {
                attempts.incrementAndGet();
                view.showDirectoryError();
            });

            view.showDirectoryError();

            JButton retry = findButton(view, "Retry");
            JButton search = findButton(view, "Search");

            retry.doClick(0);

            assertEquals(1, attempts.get());
            assertTrue(retry.isVisible());
            assertTrue(retry.isEnabled());
            assertFalse(search.isEnabled());

            retry.doClick(0);

            assertEquals(2, attempts.get());
            assertTrue(retry.isEnabled());
        });
    }
}
