package view;

import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class MainMenuView extends JPanel {

    private final JLabel welcomeLabel =
            AppTheme.heading("Welcome!");

    private final JButton stockAnalysisButton =
            new JButton("Single Stock Analysis");

    private final JButton comparisonButton =
            new JButton("Stock Comparison");

    private final JButton watchlistButton =
            new JButton("Watchlist");

    private final JButton portfolioButton =
            new JButton("Investment Portfolio");

    private final JButton logoutButton =
            new JButton("Log Out");

    public MainMenuView() {
        setLayout(new BorderLayout(0, 20));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 16, 20));
        setBackground(AppTheme.BACKGROUND);
        add(welcomeLabel, BorderLayout.NORTH);

        JPanel actions = AppTheme.panel(new GridLayout(2, 2, 12, 12));
        for (JButton button : new JButton[] {
                stockAnalysisButton, comparisonButton, watchlistButton, portfolioButton}) {
            AppTheme.secondaryButton(button);
            actions.add(button);
        }
        add(actions, BorderLayout.CENTER);

        AppTheme.secondaryButton(logoutButton);
        JPanel bottomPanel = AppTheme.panel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        bottomPanel.add(logoutButton);
        add(bottomPanel, BorderLayout.SOUTH);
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
