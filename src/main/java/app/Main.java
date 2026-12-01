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

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;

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
            JPanel mainPanel = new JPanel(new CardLayout());

            mainPanel.add(signupView, "signup");
            mainPanel.add(loginView, "login");
            mainPanel.add(mainMenuView, "mainMenu");

            CardLayout cardLayout =
                    (CardLayout) mainPanel.getLayout();

            // Navigation buttons
            JButton signupButton = new JButton("Sign Up");
            JButton loginButton = new JButton("Log In");

            signupButton.addActionListener(e ->
                    cardLayout.show(mainPanel, "signup"));

            loginButton.addActionListener(e ->
                    cardLayout.show(mainPanel, "login"));

            JPanel navigationPanel = new JPanel();
            navigationPanel.add(signupButton);
            navigationPanel.add(loginButton);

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
                frame.setSize(500, 400);
                cardLayout.show(mainPanel, "login");
            });

            // Open the single stock analysis screen
            mainMenuView.setStockAnalysisAction(() -> {
                try {
                    JPanel stockAnalysisView =
                            StockAnalysisApp.createStockAnalysisView();

                    JPanel stockPage = new JPanel(new BorderLayout());

                    JButton backButton = new JButton("Back to Main Menu");

                    backButton.addActionListener(e -> {
                        cardLayout.show(mainPanel, "mainMenu");
                        mainPanel.remove(stockPage);
                        frame.setSize(500, 400);
                    });

                    JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
                    topPanel.add(backButton);

                    stockPage.add(topPanel, BorderLayout.NORTH);
                    stockPage.add(stockAnalysisView, BorderLayout.CENTER);

                    mainPanel.add(stockPage, "stockAnalysis");

                    frame.setSize(900, 650);
                    cardLayout.show(mainPanel, "stockAnalysis");

                } catch (IllegalArgumentException e) {
                    JOptionPane.showMessageDialog(
                            frame,
                            e.getMessage(),
                            "Stock Analysis",
                            JOptionPane.ERROR_MESSAGE);
                }
            });

            // Open the stock comparison screen
            mainMenuView.setComparisonAction(() -> {
                try {
                    JPanel comparisonView =
                            StockComparisonApp.createPanel(args);

                    JPanel comparisonPage =
                            new JPanel(new BorderLayout());

                    JButton backButton =
                            new JButton("Back to Main Menu");

                    backButton.addActionListener(e -> {
                        cardLayout.show(mainPanel, "mainMenu");
                        mainPanel.remove(comparisonPage);
                        frame.setSize(500, 400);
                    });

                    JPanel topPanel =
                            new JPanel(new FlowLayout(FlowLayout.LEFT));

                    topPanel.add(backButton);

                    comparisonPage.add(topPanel, BorderLayout.NORTH);
                    comparisonPage.add(comparisonView, BorderLayout.CENTER);

                    mainPanel.add(comparisonPage, "comparison");

                    frame.setSize(1100, 750);
                    cardLayout.show(mainPanel, "comparison");

                } catch (Exception e) {
                    JOptionPane.showMessageDialog(
                            frame,
                            e.getMessage(),
                            "Stock Comparison",
                            JOptionPane.ERROR_MESSAGE);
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

                    watchlistView.setGoBackAction(() -> {
                        watchlistView.dispose();
                        cardLayout.show(mainPanel, "mainMenu");
                        mainPanel.remove(watchlistView);
                        frame.setSize(500, 400);
                    });

                    mainPanel.add(watchlistView, "watchlist");

                    frame.setSize(900, 600);
                    cardLayout.show(mainPanel, "watchlist");

                } catch (Exception e) {
                    JOptionPane.showMessageDialog(
                            frame,
                            e.getMessage(),
                            "Watchlist",
                            JOptionPane.ERROR_MESSAGE);
                }
            });

            // Open the investment portfolio screen
            mainMenuView.setPortfolioAction(() -> {
                try {
                    String username = userDAO.getCurrentUsername();

                    PortfolioView portfolioView =
                            PortfolioAppBuilder.createPortfolioView(username);

                    JPanel portfolioPage =
                            new JPanel(new BorderLayout());

                    JButton backButton =
                            new JButton("Back to Main Menu");

                    backButton.addActionListener(event -> {
                        portfolioView.dispose();
                        cardLayout.show(mainPanel, "mainMenu");
                        mainPanel.remove(portfolioPage);
                        frame.setSize(500, 400);
                    });

                    JPanel topPanel =
                            new JPanel(new FlowLayout(FlowLayout.LEFT));

                    topPanel.add(backButton);

                    portfolioPage.add(topPanel, BorderLayout.NORTH);
                    portfolioPage.add(portfolioView, BorderLayout.CENTER);

                    mainPanel.add(portfolioPage, "portfolio");

                    frame.setSize(1100, 750);
                    cardLayout.show(mainPanel, "portfolio");

                } catch (Exception e) {
                    JOptionPane.showMessageDialog(
                            frame,
                            e.getMessage(),
                            "Investment Portfolio",
                            JOptionPane.ERROR_MESSAGE);
                }
            });

            // Combine navigation and views
            JPanel contentPanel = new JPanel(
                    new BorderLayout());

            contentPanel.add(
                    navigationPanel, BorderLayout.NORTH);

            contentPanel.add(
                    mainPanel, BorderLayout.CENTER);

            frame.setContentPane(contentPanel);

            frame.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            frame.setSize(500, 400);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
