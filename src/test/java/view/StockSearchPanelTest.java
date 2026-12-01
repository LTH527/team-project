package view;

import entity.StockSearchResult;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchPresenter;
import interface_adapter.stock_analysis.StockSearchViewModel;
import org.junit.jupiter.api.Test;
import use_case.stock_analysis.StockSearchInteractor;

import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JList;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.DefaultListModel;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.Rectangle;
import java.lang.reflect.Field;
import javax.swing.JFrame;
import java.awt.GraphicsEnvironment;

import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockSearchPanelTest {

    private final List<String> searches = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();

    private StockSearchPanel createPanel() {
        return createPanel(true);
    }

    private StockSearchPanel createPanel(boolean showSearchButton) {
        StockSearchViewModel viewModel =
                new StockSearchViewModel();

        StockSearchPresenter presenter =
                new StockSearchPresenter(viewModel);

        StockSearchInteractor interactor =
                new StockSearchInteractor(
                        keywords -> {
                            if ("AAPL".equalsIgnoreCase(keywords)
                                    || "Apple Inc.".equalsIgnoreCase(keywords)) {
                                return List.of(
                                        new StockSearchResult(
                                                "AAPL", "Apple Inc."));
                            }
                            return List.of();
                        },
                        presenter
                );

        return new StockSearchPanel(
                new StockSearchController(interactor),
                viewModel,
                searches::add,
                errors::add,
                showSearchButton
        );
    }

    private JTextField getSearchField(StockSearchPanel panel) {
        for (Component component : panel.getComponents()) {
            if (component instanceof JTextField) {
                return (JTextField) component;
            }
        }
        throw new AssertionError("Search field not found");
    }

    private JButton getSearchButton(StockSearchPanel panel) {
        for (Component component : panel.getComponents()) {
            if (component instanceof JButton) {
                return (JButton) component;
            }
        }
        throw new AssertionError("Search button not found");
    }

    private Object getPrivateField(
            StockSearchPanel panel, String name) {
        try {
            Field field =
                    StockSearchPanel.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(panel);
        }
        catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private JList<StockSearchResult> getMatches(
            StockSearchPanel panel) {
        return (JList<StockSearchResult>)
                getPrivateField(panel, "matches");
    }

    private JPopupMenu getDropdown(StockSearchPanel panel) {
        return (JPopupMenu)
                getPrivateField(panel, "dropdown");
    }

    private void pressKey(JTextField field, int keyCode) {
        Object actionKey = field.getInputMap(
                JComponent.WHEN_FOCUSED
        ).get(KeyStroke.getKeyStroke(keyCode, 0));

        assertNotNull(actionKey);
        assertNotNull(field.getActionMap().get(actionKey));

        field.getActionMap().get(actionKey).actionPerformed(
                new ActionEvent(
                        field,
                        ActionEvent.ACTION_PERFORMED,
                        actionKey.toString()
                )
        );
    }

    @Test
    void validSymbolSearchTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            getSearchField(panel).setText("AAPL");
            getSearchButton(panel).doClick(0);

            assertEquals(List.of("AAPL"), searches);
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void companyNameSearchTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            getSearchField(panel).setText("Apple Inc.");
            getSearchButton(panel).doClick(0);

            assertEquals(List.of("AAPL"), searches);
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void invalidStockTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            getSearchField(panel).setText("NOTREAL");
            getSearchButton(panel).doClick(0);

            assertTrue(searches.isEmpty());
            assertEquals(
                    List.of("No matching stocks found."),
                    errors
            );
        });
    }

    @Test
    void emptyInputTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            getSearchField(panel).setText("");
            getSearchButton(panel).doClick(0);

            assertTrue(searches.isEmpty());
            assertEquals(
                    List.of("Please enter a stock."),
                    errors
            );
        });
    }

    @Test
    void loadingDisablesSearchTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            panel.setLoading(true);

            assertFalse(getSearchField(panel).isEnabled());
            assertFalse(getSearchButton(panel).isEnabled());

            getSearchButton(panel).doClick(0);

            assertTrue(searches.isEmpty());
            assertTrue(errors.isEmpty());

            panel.setLoading(false);

            assertTrue(getSearchField(panel).isEnabled());
            assertTrue(getSearchButton(panel).isEnabled());
        });
    }

    @Test
    void enterSubmitsSearchTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            getSearchField(panel).setText("AAPL");
            getSearchField(panel).postActionEvent();

            assertEquals(List.of("AAPL"), searches);
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void keyboardBindingsTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();
            JTextField field = getSearchField(panel);

            assertEquals("nextStock",
                    field.getInputMap().get(
                            KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)));

            assertEquals("previousStock",
                    field.getInputMap().get(
                            KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)));

            assertEquals("closeDropdown",
                    field.getInputMap().get(
                            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)));
        });
    }

    @Test
    void escapeClearsSelectionTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();
            JList<StockSearchResult> matches = getMatches(panel);

            DefaultListModel<StockSearchResult> model =
                    new DefaultListModel<>();

            model.addElement(
                    new StockSearchResult("AAPL", "Apple Inc."));

            matches.setModel(model);
            matches.setSelectedIndex(0);

            assertEquals(0, matches.getSelectedIndex());

            pressKey(getSearchField(panel), KeyEvent.VK_ESCAPE);

            assertFalse(getDropdown(panel).isVisible());
            assertEquals(-1, matches.getSelectedIndex());
        });
    }

    @Test
    void scrollableDropdownConfigurationTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();

            JScrollPane scrollPane = (JScrollPane)
                    getPrivateField(panel, "scrollPane");

            assertEquals(
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                    scrollPane.getVerticalScrollBarPolicy());

            assertEquals(
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER,
                    scrollPane.getHorizontalScrollBarPolicy());

            assertSame(
                    getMatches(panel),
                    scrollPane.getViewport().getView());
        });
    }

    @Test
    void mouseSelectionTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();
            JList<StockSearchResult> matches = getMatches(panel);

            DefaultListModel<StockSearchResult> model =
                    new DefaultListModel<>();

            model.addElement(
                    new StockSearchResult("AAPL", "Apple Inc."));
            model.addElement(
                    new StockSearchResult("MSFT", "Microsoft"));
            model.addElement(
                    new StockSearchResult("AMD", "AMD"));

            matches.setModel(model);
            matches.setSize(440, 100);

            Rectangle bounds = matches.getCellBounds(1, 1);
            assertNotNull(bounds);

            MouseEvent event = new MouseEvent(
                    matches,
                    MouseEvent.MOUSE_CLICKED,
                    System.currentTimeMillis(),
                    0,
                    bounds.x + 5,
                    bounds.y + 5,
                    1,
                    false,
                    MouseEvent.BUTTON1
            );

            matches.dispatchEvent(event);

            assertEquals("MSFT",
                    getSearchField(panel).getText());

            assertFalse(getDropdown(panel).isVisible());
            assertTrue(searches.isEmpty());
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void keyboardNavigationAndSelectionTest() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());

        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();
            JTextField field = getSearchField(panel);
            JList<StockSearchResult> matches = getMatches(panel);
            JPopupMenu dropdown = getDropdown(panel);

            JFrame frame = new JFrame();

            try {
                frame.add(panel);
                frame.setSize(600, 150);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);

                DefaultListModel<StockSearchResult> model =
                        new DefaultListModel<>();

                model.addElement(
                        new StockSearchResult("AAPL", "Apple Inc."));
                model.addElement(
                        new StockSearchResult("MSFT", "Microsoft"));
                model.addElement(
                        new StockSearchResult("AMD", "AMD"));

                matches.setModel(model);

                dropdown.show(field, 0, field.getHeight());

                pressKey(field, KeyEvent.VK_DOWN);
                assertEquals(0, matches.getSelectedIndex());

                pressKey(field, KeyEvent.VK_DOWN);
                assertEquals(1, matches.getSelectedIndex());

                pressKey(field, KeyEvent.VK_UP);
                assertEquals(0, matches.getSelectedIndex());

                // Verify the upper boundary.
                pressKey(field, KeyEvent.VK_UP);
                assertEquals(0, matches.getSelectedIndex());

                pressKey(field, KeyEvent.VK_DOWN);
                assertEquals(1, matches.getSelectedIndex());

                // Select Microsoft using Enter.
                field.postActionEvent();

                assertEquals("MSFT", field.getText());
                assertFalse(dropdown.isVisible());
                assertTrue(searches.isEmpty());
                assertTrue(errors.isEmpty());
            }
            finally {
                dropdown.setVisible(false);
                frame.dispose();
            }
        });
    }

    @Test
    void scrollingTest() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());

        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel();
            JTextField field = getSearchField(panel);
            JList<StockSearchResult> matches = getMatches(panel);
            JPopupMenu dropdown = getDropdown(panel);

            JScrollPane scrollPane = (JScrollPane)
                    getPrivateField(panel, "scrollPane");

            JFrame frame = new JFrame();

            try {
                frame.add(panel);
                frame.setSize(600, 150);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);

                DefaultListModel<StockSearchResult> model =
                        new DefaultListModel<>();

                for (int i = 0; i < 20; i++) {
                    model.addElement(
                            new StockSearchResult(
                                    "STOCK" + i,
                                    "Company " + i));
                }

                matches.setModel(model);

                dropdown.setPopupSize(440, 212);
                dropdown.show(field, 0, field.getHeight());
                dropdown.validate();

                assertEquals(20, matches.getModel().getSize());

                for (int i = 0; i < 20; i++) {
                    pressKey(field, KeyEvent.VK_DOWN);
                }

                assertEquals(19, matches.getSelectedIndex());

                // Verify the lower boundary.
                pressKey(field, KeyEvent.VK_DOWN);
                assertEquals(19, matches.getSelectedIndex());

                // Verify that the list has scrolled.
                assertTrue(
                        scrollPane.getViewport()
                                .getViewPosition().y > 0);

                field.postActionEvent();

                assertEquals("STOCK19", field.getText());
                assertFalse(dropdown.isVisible());
            }
            finally {
                dropdown.setVisible(false);
                frame.dispose();
            }
        });
    }


    @Test
    void inputOnlyModeHasNoSearchButtonTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel(false);

            for (Component component : panel.getComponents()) {
                assertFalse(component instanceof JButton);
            }

            assertNotNull(getSearchField(panel));
        });
    }

    @Test
    void inputOnlyModeStartsEmptyTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel(false);

            assertEquals("", panel.getText());
        });
    }

    @Test
    void inputOnlyModeEnterDoesNotSubmitTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel(false);

            panel.setText("AAPL");
            getSearchField(panel).postActionEvent();

            assertEquals("AAPL", panel.getText());
            assertTrue(searches.isEmpty());
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void sharedPanelTextAccessTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel(false);

            panel.setText("MSFT");
            assertEquals("MSFT", panel.getText());

            panel.setText("");
            assertEquals("", panel.getText());

            assertTrue(searches.isEmpty());
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void manualEntryModeAllowsTypingTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> directoryRequests = new ArrayList<>();

            StockSearchPanel panel = new StockSearchPanel(
                    new StockSearchController(
                            input -> directoryRequests.add("request")),
                    new StockSearchViewModel(),
                    searches::add,
                    errors::add,
                    false
            );

            panel.setLoading(true);
            panel.setManualEntryMode(true);
            panel.setLoading(false);

            JTextField field = getSearchField(panel);

            assertTrue(field.isEnabled());

            field.setText("MSFT");

            pressKey(field, KeyEvent.VK_DOWN);
            pressKey(field, KeyEvent.VK_UP);

            field.dispatchEvent(new MouseEvent(
                    field,
                    MouseEvent.MOUSE_CLICKED,
                    System.currentTimeMillis(),
                    0,
                    5, 5,
                    1,
                    false,
                    MouseEvent.BUTTON1
            ));

            assertEquals("MSFT", panel.getText());
            assertFalse(getDropdown(panel).isVisible());
            assertTrue(directoryRequests.isEmpty());
            assertTrue(searches.isEmpty());
            assertTrue(errors.isEmpty());
        });
    }

    @Test
    void loadingCompletionRespectsDisabledStateTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel panel = createPanel(false);
            JTextField field = getSearchField(panel);

            panel.setLoading(true);
            panel.setEnabled(false);

            assertFalse(field.isEnabled());

            panel.setLoading(false);

            assertFalse(field.isEnabled());

            panel.setEnabled(true);

            assertTrue(field.isEnabled());

            panel.setLoading(true);
            panel.setEnabled(true);

            assertFalse(field.isEnabled());

            panel.setLoading(false);

            assertTrue(field.isEnabled());
        });
    }

    @Test
    void separatePanelsKeepIndependentStateTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StockSearchPanel buyPanel = createPanel(false);
            StockSearchPanel sellPanel = createPanel(false);

            buyPanel.setText("AAPL");
            sellPanel.setText("MSFT");

            assertEquals("AAPL", buyPanel.getText());
            assertEquals("MSFT", sellPanel.getText());

            buyPanel.setText("");

            assertEquals("", buyPanel.getText());
            assertEquals("MSFT", sellPanel.getText());

            buyPanel.setLoading(true);

            assertFalse(getSearchField(buyPanel).isEnabled());
            assertTrue(getSearchField(sellPanel).isEnabled());

            assertNotSame(
                    getPrivateField(buyPanel, "viewModel"),
                    getPrivateField(sellPanel, "viewModel")
            );

            assertNotSame(
                    getMatches(buyPanel),
                    getMatches(sellPanel)
            );
        });
    }
}
