package view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;

public class MainMenuView extends JPanel {

    private final JLabel welcomeLabel =
            new JLabel("Welcome!", SwingConstants.CENTER);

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
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(
                30, 40, 30, 40));

        welcomeLabel.setFont(
                new Font("SansSerif", Font.BOLD, 24));

        add(welcomeLabel, BorderLayout.NORTH);

        JPanel buttonPanel =
                new JPanel(new GridLayout(4, 1, 10, 15));

        buttonPanel.add(stockAnalysisButton);
        buttonPanel.add(comparisonButton);
        buttonPanel.add(watchlistButton);
        buttonPanel.add(portfolioButton);

        add(buttonPanel, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel();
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
