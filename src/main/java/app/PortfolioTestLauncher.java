package app;

import view.PortfolioView;
import view.theme.AppTheme;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.SQLException;

public final class PortfolioTestLauncher {

    private PortfolioTestLauncher() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                String username = "portfolio_test";

                JFrame frame = AppTheme.frame("Portfolio Test");
                PortfolioView portfolioView = PortfolioAppBuilder.createPortfolioView(username);
                frame.setContentPane(portfolioView);
                frame.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosing(WindowEvent event) {
                        portfolioView.dispose();
                    }
                });

                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.setSize(900, 650);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);

            } catch (SQLException | IllegalArgumentException exception) {
                AppTheme.showError(null, exception.getMessage(), "Portfolio Launch Error");
            }
        });
    }
}
