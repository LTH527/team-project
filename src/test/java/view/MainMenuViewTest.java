package view;

import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainMenuViewTest {
    @Test
    void tilesReflowAndRemainReachableWhenTheWindowShrinksAndGrows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MainMenuView menu = new MainMenuView();
            JScrollPane scroll = Arrays.stream(menu.getComponents()).filter(JScrollPane.class::isInstance)
                    .map(JScrollPane.class::cast).findFirst().orElseThrow();
            JPanel tiles = (JPanel) scroll.getViewport().getView();
            JButton[] buttons = Arrays.stream(tiles.getComponents()).filter(JButton.class::isInstance)
                    .toArray(JButton[]::new);
            assertEquals(4, buttons.length);

            menu.setSize(900, 650);
            layoutTree(menu);
            assertTwoColumns(buttons);
            int initialWidth = buttons[0].getWidth();

            menu.setSize(360, 300);
            layoutTree(menu);
            for (int i = 1; i < buttons.length; i++) {
                assertEquals(buttons[0].getX(), buttons[i].getX());
                assertTrue(buttons[i].getY() >= buttons[i - 1].getY() + buttons[i - 1].getHeight());
            }
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            JButton last = buttons[buttons.length - 1];
            last.scrollRectToVisible(new Rectangle(last.getSize()));
            assertTrue(scroll.getViewport().getViewRect().contains(last.getBounds()));

            menu.setSize(1440, 900);
            layoutTree(menu);
            assertTwoColumns(buttons);
            assertTrue(buttons[0].getWidth() > initialWidth);
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            for (JButton button : buttons) {
                assertTrue(scroll.getViewport().getViewRect().contains(button.getBounds()));
            }
        });
    }

    private static void assertTwoColumns(JButton[] buttons) {
        assertEquals(buttons[0].getY(), buttons[1].getY());
        assertEquals(buttons[2].getY(), buttons[3].getY());
        assertTrue(buttons[1].getX() > buttons[0].getX());
        assertTrue(buttons[2].getY() > buttons[0].getY());
        assertEquals(buttons[0].getX(), buttons[2].getX());
        assertEquals(buttons[1].getX(), buttons[3].getX());
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container) {
                layoutTree((Container) child);
            }
        }
    }
}
