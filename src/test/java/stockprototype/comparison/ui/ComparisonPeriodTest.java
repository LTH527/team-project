package stockprototype.comparison.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import stockprototype.StockComparisonApp;

class ComparisonPeriodTest {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US);
    private ComparisonPanel panel;
    private JComboBox<?> periods;

    @Test
    void comparisonControlsReflowAndChartRemainsUsableAfterResizing() throws Exception {
        SwingUtilities.invokeAndWait(() -> panel = StockComparisonApp.createPanel(new String[]{"--demo"}));
        compareAndCheckDates(60);

        SwingUtilities.invokeAndWait(() -> {
            JButton compare = namedComponent(JButton.class, "Compare");
            Component first = namedComponent(JLabel.class, "Stock 1").getLabelFor();
            IndexedPriceChart chart = namedComponent(IndexedPriceChart.class, "Indexed stock performance");
            panel.setSize(1600, 900);
            layoutTree(panel);
            Point wideButton = SwingUtilities.convertPoint(compare, 0, 0, panel);
            assertEquals(SwingUtilities.convertPoint(first, 0, 0, panel).y, wideButton.y);
            assertTrue(wideButton.x > panel.getWidth() * 3 / 4);
            assertTrue(chart.getWidth() > panel.getWidth() * 3 / 4);

            panel.setSize(520, 580);
            layoutTree(panel);
            assertTrue(SwingUtilities.convertPoint(compare, 0, 0, panel).y
                    >= SwingUtilities.convertPoint(first, 0, first.getHeight(), panel).y);
            assertEquals(compare.getHeight(), compare.getVisibleRect().height);
            assertEquals(compare.getWidth(), compare.getVisibleRect().width);
            assertTrue(chart.getHeight() >= 100);

            panel.setSize(360, 300);
            layoutTree(panel);
            chart.scrollRectToVisible(new Rectangle(0, 0, 160, 100));
            assertTrue(chart.getVisibleRect().height >= 100);
            assertTrue(chart.getVisibleRect().width >= 160);
        });
    }

    private static void layoutTree(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container) {
                layoutTree((Container) child);
            }
        }
    }

    @Test
    void defaultAndShorterPeriodShowTheDatesActuallyCompared() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            panel = StockComparisonApp.createPanel(new String[]{"--demo"});
            JLabel periodLabel = namedComponent(JLabel.class, "Period");
            periods = (JComboBox<?>) periodLabel.getLabelFor();
            assertEquals("60 trading days (about 3 months)", String.valueOf(periods.getSelectedItem()));
        });
        compareAndCheckDates(60);

        SwingUtilities.invokeAndWait(() -> {
            Object shorter = IntStream.range(0, periods.getItemCount())
                    .mapToObj(periods::getItemAt)
                    .filter(item -> "20 trading days (about 1 month)".equals(String.valueOf(item)))
                    .findFirst().orElseThrow();
            periods.setSelectedItem(shorter);
        });
        compareAndCheckDates(20);
    }

    private void compareAndCheckDates(int expectedCount) throws Exception {
        CountDownLatch completed = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            JButton compare = namedComponent(JButton.class, "Compare");
            compare.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    completed.countDown();
                }
            });
            compare.doClick(0);
        });
        assertTrue(completed.await(5, TimeUnit.SECONDS), "Offline comparison timed out");
        SwingUtilities.invokeAndWait(() -> {
            JTable history = namedComponent(JTable.class, "Shared daily closing prices");
            assertEquals(expectedCount, history.getRowCount());
            LocalDate first = (LocalDate) history.getValueAt(0, 0);
            LocalDate last = (LocalDate) history.getValueAt(expectedCount - 1, 0);
            String range = namedComponent(JLabel.class, "Comparison date range").getText();
            assertTrue(range.contains(DATE.format(first) + " to " + DATE.format(last)), range);
            assertTrue(range.contains(expectedCount + " shared trading days"), range);
        });
    }

    private <T extends Component> T namedComponent(Class<T> type, String name) {
        return descendants(panel).filter(type::isInstance).map(type::cast)
                .filter(component -> name.equals(component.getAccessibleContext().getAccessibleName()))
                .findFirst().orElseThrow(() -> new AssertionError("Missing " + name));
    }

    private static Stream<Component> descendants(Component component) {
        Stream<Component> self = Stream.of(component);
        if (component instanceof Container) {
            return Stream.concat(self, Arrays.stream(((Container) component).getComponents())
                    .flatMap(ComparisonPeriodTest::descendants));
        }
        return self;
    }
}
