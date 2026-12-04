package view;

import view.theme.AppTheme;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Displays historical stock closing prices as a line chart.
 */
public class StockPriceChartPanel extends JPanel {

    private NavigableMap<LocalDate, BigDecimal> prices =
            new TreeMap<>();

    public StockPriceChartPanel() {
        setBackground(AppTheme.BACKGROUND);
        setForeground(AppTheme.TEXT);
        setPreferredSize(new Dimension(750, 320));
        setBorder(AppTheme.section("Historical closing prices"));
        getAccessibleContext().setAccessibleName("Historical closing prices");
    }

    public void setClosingPrices(
            NavigableMap<LocalDate, BigDecimal> newPrices) {
        this.prices = new TreeMap<>(newPrices);
        getAccessibleContext().setAccessibleDescription(prices.isEmpty() ? "No historical prices to display."
                : "Daily closing prices from " + prices.firstKey() + " to " + prices.lastKey()
                    + ". First close: " + prices.firstEntry().getValue()
                    + ". Latest close: " + prices.lastEntry().getValue() + ".");
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D g = (Graphics2D) graphics.create();

        try {
            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            if (prices.isEmpty()) {
                g.setColor(AppTheme.MUTED);
                g.drawString("No historical prices to display.",
                        30, getHeight() / 2);
                return;
            }

            List<Map.Entry<LocalDate, BigDecimal>> data =
                    new ArrayList<>(prices.entrySet());

            int left = 75;
            int right = getWidth() - 30;
            int top = 56;
            int bottom = getHeight() - 50;

            int width = right - left;
            int height = bottom - top;

            if (width <= 0 || height <= 0) {
                return;
            }

            double minPrice = Double.MAX_VALUE;
            double maxPrice = -Double.MAX_VALUE;

            for (Map.Entry<LocalDate, BigDecimal> entry : data) {
                double price = entry.getValue().doubleValue();
                minPrice = Math.min(minPrice, price);
                maxPrice = Math.max(maxPrice, price);
            }

            double range = maxPrice - minPrice;
            double padding = Math.max(range * 0.1, 0.01);

            minPrice -= padding;
            maxPrice += padding;

            g.setColor(AppTheme.MUTED);
            g.drawString("First close: $" + data.get(0).getValue().stripTrailingZeros().toPlainString()
                    + "  ·  Green above, red below", 12, 34);
            for (int i = 0; i <= 4; i++) {
                int y = top + height * i / 4;

                g.setColor(AppTheme.GRID);
                g.drawLine(left, y, right, y);

                double value = maxPrice
                        - (maxPrice - minPrice) * i / 4.0;

                g.setColor(AppTheme.MUTED);
                g.drawString(String.format("%.2f", value),
                        10, y + 5);
            }

            double firstPrice = data.get(0).getValue().doubleValue();
            double baseline = top + (maxPrice - firstPrice) / (maxPrice - minPrice) * height;
            g.setColor(AppTheme.MUTED);
            g.drawLine(left, (int) Math.round(baseline), right, (int) Math.round(baseline));

            // Draw the historical price line.
            Path2D path = new Path2D.Double();

            for (int i = 0; i < data.size(); i++) {
                double price = data.get(i)
                        .getValue().doubleValue();

                double x = data.size() == 1
                        ? left + width / 2.0
                        : left + (double) i * width
                        / (data.size() - 1);

                double y = top
                        + (maxPrice - price)
                        / (maxPrice - minPrice) * height;

                if (i == 0) {
                    path.moveTo(x, y);
                }
                else {
                    path.lineTo(x, y);
                }

                if (data.size() == 1) {
                    g.setColor(AppTheme.TEXT);
                    g.fillOval((int) x - 4, (int) y - 4, 8, 8);
                }
            }

            g.setColor(AppTheme.TEXT);
            g.setStroke(new BasicStroke(2.5f));
            g.draw(path);

            // Clip the same path on either side so the color changes at the first close.
            Graphics2D above = (Graphics2D) g.create();
            Graphics2D below = (Graphics2D) g.create();
            try {
                above.clip(new Rectangle2D.Double(left - 2, top, width + 4, baseline - top - 1.25));
                above.setColor(AppTheme.GAIN);
                above.draw(path);
                below.clip(new Rectangle2D.Double(left - 2, baseline + 1.25, width + 4, bottom - baseline));
                below.setColor(AppTheme.LOSS);
                below.draw(path);
            } finally {
                above.dispose();
                below.dispose();
            }

            // Draw starting and ending dates.
            g.setColor(AppTheme.MUTED);

            String startDate =
                    data.get(0).getKey().toString();
            String endDate =
                    data.get(data.size() - 1).getKey().toString();

            int endWidth = g.getFontMetrics()
                    .stringWidth(endDate);
            if (data.size() > 1 && left + g.getFontMetrics().stringWidth(startDate) + 8 < right - endWidth) {
                g.drawString(startDate, left, bottom + 25);
            }
            int endX = data.size() == 1 ? left + (width - endWidth) / 2 : right - endWidth;
            g.drawString(endDate, endX, bottom + 25);
        }
        finally {
            g.dispose();
        }
    }
}
