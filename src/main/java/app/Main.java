package app;

import data_access.CourseUserDataAccessObject;
import data_access.AccountWatchListDataAccessObject;
import entity.CommonUserFactory;
import entity.UserFactory;
import view.LoginView;
import view.SignupView;
import view.MainMenuView;
import stockprototype.StockComparisonApp;
import stockprototype.AlpacaClient;
import view.WatchlistView;
import view.PortfolioView;
import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;

public class Main {

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            // Create one shared DAO
            UserFactory userFactory = new CommonUserFactory();

            CourseUserDataAccessObject userDAO =
                    new CourseUserDataAccessObject(userFactory);

            // Build views
            SignupView signupView =
                    SignupAppBuilder.createSignupView(
                            userDAO, userFactory);

            LoginView loginView =
                    LoginAppBuilder.createLoginView(userDAO);

            MainMenuView mainMenuView = new MainMenuView();

            // Create main window
            JFrame frame =
                    new JFrame("Stock Analysis Platform");

            // Use CardLayout to switch between views
            JPanel mainPanel = AppTheme.panel(new CardLayout());

            Dimension accountSize = new Dimension(445, 250);
            mainPanel.add(AppTheme.fitToWindow(signupView, accountSize), "signup");
            mainPanel.add(AppTheme.fitToWindow(loginView, accountSize), "login");
            mainPanel.add(AppTheme.fitToWindow(mainMenuView, new Dimension(390, 235)), "mainMenu");

            CardLayout cardLayout =
                    (CardLayout) mainPanel.getLayout();

            // Navigation buttons
            JButton signupButton = new JButton("Sign Up");
            JButton loginButton = new JButton("Log In");

            JPanel navigationPanel = navigationBar(new FlowLayout(FlowLayout.CENTER, 8, 0), signupButton, loginButton);
            Runnable showSignup = () -> showAccountForm(mainPanel, cardLayout, "signup", signupButton, loginButton);
            Runnable showLogin = () -> showAccountForm(mainPanel, cardLayout, "login", loginButton, signupButton);
            signupButton.addActionListener(e -> showSignup.run());
            loginButton.addActionListener(e -> showLogin.run());
            showSignup.run();

            // Navigate to main menu after successful login
            loginView.setLoginSuccessAction(username -> {
                mainMenuView.setUsername(username);
                navigationPanel.setVisible(false);
                cardLayout.show(mainPanel, "mainMenu");
            });

            // Log out and return to the login screen
            mainMenuView.setLogoutAction(() -> {
                userDAO.setCurrentUsername(null);
                loginView.resetLoginForm();
                navigationPanel.setVisible(true);
                showLogin.run();
            });

            // Open the single stock analysis screen
            mainMenuView.setStockAnalysisAction(() -> {
                try {
                    JPanel stockAnalysisView =
                            StockAnalysisApp.createStockAnalysisView();

                    openFeature(mainPanel, "stockAnalysis", stockAnalysisView, null);

                } catch (IllegalArgumentException e) {
                    AppTheme.showError(frame, e.getMessage(), "Stock Analysis");
                }
            });

            // Open the stock comparison screen
            mainMenuView.setComparisonAction(() -> {
                try {
                    JPanel comparisonView =
                            StockComparisonApp.createPanel(args);

                    openFeature(mainPanel, "comparison", comparisonView, null);

                } catch (Exception e) {
                    AppTheme.showError(frame, e.getMessage(), "Stock Comparison");
                }
            });

            // Open the watchlist screen
            mainMenuView.setWatchlistAction(() -> {
                try {
                    String username = userDAO.getCurrentUsername();

                    WatchlistView watchlistView =
                            WatchListAppBuilder.createWatchlistView(
                                    username,
                                    AlpacaClient.fromEnvironment(),
                                    new AccountWatchListDataAccessObject()
                            );

                    openFeature(mainPanel, "watchlist", watchlistView, watchlistView::dispose);

                } catch (Exception e) {
                    AppTheme.showError(frame, e.getMessage(), "Watchlist");
                }
            });

            // Open the investment portfolio screen
            mainMenuView.setPortfolioAction(() -> {
                try {
                    String username = userDAO.getCurrentUsername();

                    PortfolioView portfolioView =
                            PortfolioAppBuilder.createPortfolioView(username);

                    openFeature(mainPanel, "portfolio", portfolioView, portfolioView::dispose);

                } catch (Exception e) {
                    AppTheme.showError(frame, e.getMessage(), "Investment Portfolio");
                }
            });

            // Combine navigation and views
            JPanel contentPanel = AppTheme.panel(new BorderLayout());

            contentPanel.add(
                    navigationPanel, BorderLayout.NORTH);

            contentPanel.add(
                    mainPanel, BorderLayout.CENTER);

            frame.setContentPane(contentPanel);

            frame.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            Rectangle available = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setSize(Math.min(1100, available.width), Math.min(750, available.height));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    private static void openFeature(JPanel pages, String name, JPanel view, Runnable onLeave) {
        CardLayout cards = (CardLayout) pages.getLayout();
        JPanel page = AppTheme.panel(new BorderLayout());
        JButton back = new JButton("Back to Main Menu");
        back.addActionListener(event -> {
            if (onLeave != null) {
                onLeave.run();
            }
            cards.show(pages, "mainMenu");
            pages.remove(page);
        });
        page.add(navigationBar(new FlowLayout(FlowLayout.LEADING, 8, 0), back), BorderLayout.NORTH);
        page.add(view, BorderLayout.CENTER);
        pages.add(page, name);
        cards.show(pages, name);
    }

    private static void showAccountForm(JPanel pages, CardLayout cards, String page,
                                        JButton active, JButton other) {
        active.setSelected(true);
        active.setBackground(AppTheme.TEXT);
        active.setForeground(AppTheme.BACKGROUND);
        other.setSelected(false);
        other.setBackground(AppTheme.SURFACE);
        other.setForeground(AppTheme.TEXT);
        cards.show(pages, page);
    }

    private static JPanel navigationBar(FlowLayout layout, JButton... buttons) {
        JPanel bar = AppTheme.panel(layout);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.GRID),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        for (JButton button : buttons) {
            AppTheme.secondaryButton(button);
            bar.add(button);
        }
        return bar;
    }
}
