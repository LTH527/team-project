package view;

import view.theme.AppTheme;

import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

/** Illustrations for the four destinations on the main menu. */
enum MenuFeatureIcon {
    ANALYSIS {
        @Override
        void draw(Graphics2D g) {
            chartGrid(g);
            Path2D trend = path(6, 47, 28, 40, 48, 44, 70, 28, 89, 33, 114, 16, 133, 22, 160, 7);
            Path2D area = (Path2D) trend.clone();
            area.lineTo(160, 55);
            area.lineTo(6, 55);
            area.closePath();
            g.setColor(new Color(77, 221, 147, 32));
            g.fill(area);
            g.setColor(AppTheme.GAIN);
            g.draw(trend);
            g.fillOval(157, 4, 6, 6);
        }
    },
    COMPARISON {
        @Override
        void draw(Graphics2D g) {
            chartGrid(g);
            g.setColor(AppTheme.GAIN);
            g.draw(path(6, 47, 29, 40, 50, 43, 72, 29, 90, 33, 113, 17, 134, 22, 160, 7));
            g.setColor(AppTheme.LOSS);
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    10f, new float[]{6f, 5f}, 0));
            g.draw(path(6, 12, 29, 19, 50, 15, 72, 24, 90, 22, 113, 37, 134, 33, 160, 47));
        }
    },
    WATCHLIST {
        @Override
        void draw(Graphics2D g) {
            int[] rowEnds = {137, 114, 128};
            for (int i = 0; i < rowEnds.length; i++) {
                int y = 5 + 19 * i;
                g.setColor(i == 0 ? AppTheme.GAIN : AppTheme.MUTED);
                g.draw(path(28, y, 38, y, 38, y + 12, 33, y + 8, 28, y + 12, 28, y));
                g.drawLine(51, y + 5, rowEnds[i], y + 5);
            }
        }
    },
    PORTFOLIO {
        @Override
        void draw(Graphics2D g) {
            Color[] holdings = {AppTheme.GAIN, AppTheme.TEXT, AppTheme.MUTED};
            int[] arcs = {184, 105, 71};
            int start = 90;
            for (int i = 0; i < holdings.length; i++) {
                g.setColor(holdings[i]);
                g.setStroke(new BasicStroke(7f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                g.drawArc(28, 8, 43, 43, start, arcs[i] - 7);
                int y = 13 + 16 * i;
                g.fillRoundRect(88, y, 9, 5, 3, 3);
                g.setColor(AppTheme.MUTED);
                g.fillRoundRect(104, y + 1, 36 - i * 6, 3, 3, 3);
                start += arcs[i];
            }
        }
    };

    private static final int WIDTH = 166;
    private static final int HEIGHT = 60;
    private static final BasicStroke SERIES_STROKE =
            new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    Icon forButton(JButton button) {
        return new Icon() {
            private double scale() {
                double byWidth = button.getWidth() * 0.7 / WIDTH;
                double byHeight = button.getHeight() * 0.45 / HEIGHT;
                return Math.max(1, Math.min(2, Math.min(byWidth, byHeight)));
            }

            @Override
            public int getIconWidth() {
                return (int) Math.ceil(WIDTH * scale());
            }

            @Override
            public int getIconHeight() {
                return (int) Math.ceil(HEIGHT * scale());
            }

            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.translate(x, y);
                    double factor = scale();
                    g.scale(factor, factor);
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setStroke(SERIES_STROKE);
                    draw(g);
                } finally {
                    g.dispose();
                }
            }
        };
    }

    abstract void draw(Graphics2D g);

    private static void chartGrid(Graphics2D g) {
        g.setColor(AppTheme.GRID);
        g.setStroke(new BasicStroke(1f));
        for (int y = 15; y <= 55; y += 20) {
            g.drawLine(5, y, 161, y);
        }
        g.setStroke(SERIES_STROKE);
    }

    private static Path2D path(int... points) {
        Path2D line = new Path2D.Float();
        line.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            line.lineTo(points[i], points[i + 1]);
        }
        return line;
    }
}
