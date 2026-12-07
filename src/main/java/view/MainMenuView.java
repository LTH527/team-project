package view;

import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class MainMenuView extends JPanel {

    private final JLabel welcomeLabel =
            AppTheme.heading("Welcome!");

    private final JButton stockAnalysisButton =
            featureButton("Single Stock Analysis", MenuFeatureIcon.ANALYSIS);

    private final JButton comparisonButton =
            featureButton("Stock Comparison", MenuFeatureIcon.COMPARISON);

    private final JButton watchlistButton =
            featureButton("Watchlist", MenuFeatureIcon.WATCHLIST);

    private final JButton portfolioButton =
            featureButton("Investment Portfolio", MenuFeatureIcon.PORTFOLIO);

    private final JButton logoutButton =
            new JButton("Log Out");

    private final GridLayout tiles = new GridLayout(0, 2, 12, 12);
    private final JScrollPane tileScroller;
    private final int twoColumnWidth;

    public MainMenuView() {
        super(new BorderLayout(0, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 16, 20));
        setBackground(AppTheme.BACKGROUND);
        add(welcomeLabel, BorderLayout.NORTH);

        JPanel actions = AppTheme.panel(tiles);
        actions.add(stockAnalysisButton);
        actions.add(comparisonButton);
        actions.add(watchlistButton);
        actions.add(portfolioButton);
        twoColumnWidth = actions.getPreferredSize().width;
        tileScroller = AppTheme.scroll(new JScrollPane(actions));
        tileScroller.setBorder(BorderFactory.createEmptyBorder());
        tileScroller.getVerticalScrollBar().setUnitIncrement(20);
        add(tileScroller, BorderLayout.CENTER);

        AppTheme.secondaryButton(logoutButton);
        JPanel bottomPanel = AppTheme.panel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        bottomPanel.add(logoutButton);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    @Override
    public void doLayout() {
        super.doLayout();
        // Leave room for the scrollbar so a short window cannot force a second column offscreen.
        int available = tileScroller.getWidth() - tileScroller.getVerticalScrollBar().getPreferredSize().width;
        int columns = available >= twoColumnWidth ? 2 : 1;
        if (tiles.getColumns() != columns) {
            tiles.setColumns(columns);
            tileScroller.getViewport().getView().invalidate();
            tileScroller.revalidate();
        }
    }

    private static JButton featureButton(String title, MenuFeatureIcon icon) {
        JButton button = new JButton(title);
        button.setIcon(icon.forButton(button));
        AppTheme.secondaryButton(button);
        button.setHorizontalTextPosition(SwingConstants.CENTER);
        button.setVerticalTextPosition(SwingConstants.TOP);
        button.setIconTextGap(12);
        Dimension preferred = button.getPreferredSize();
        button.setPreferredSize(new Dimension(Math.max(232, preferred.width), Math.max(124, preferred.height)));
        return button;
    }

    public void setUsername(String username) {
        welcomeLabel.setText("Welcome, " + username + "!");
    }

    public void setStockAnalysisAction(Runnable action) {
        stockAnalysisButton.addActionListener(e -> action.run());
    }

    public void setComparisonAction(Runnable action) {
        comparisonButton.addActionListener(e -> action.run());
    }

    public void setWatchlistAction(Runnable action) {
        watchlistButton.addActionListener(e -> action.run());
    }

    public void setPortfolioAction(Runnable action) {
        portfolioButton.addActionListener(e -> action.run());
    }

    public void setLogoutAction(Runnable action) {
        logoutButton.addActionListener(e -> action.run());
    }
}
