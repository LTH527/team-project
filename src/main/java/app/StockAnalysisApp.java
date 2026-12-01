package app;

import data_access.AlpacaStockSearchDataAccessObject;
import data_access.StockAnalysisDataAccessAdapter;

import interface_adapter.stock_analysis.StockAnalysisController;
import interface_adapter.stock_analysis.StockAnalysisPresenter;
import interface_adapter.stock_analysis.StockAnalysisViewModel;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchPresenter;
import interface_adapter.stock_analysis.StockSearchViewModel;

import stockprototype.AlpacaClient;
import stockprototype.CachedStockDirectory;

import use_case.stock_analysis.StockAnalysisDataAccessInterface;
import use_case.stock_analysis.StockAnalysisInputBoundary;
import use_case.stock_analysis.StockAnalysisInteractor;
import use_case.stock_analysis.StockSearchInputBoundary;
import use_case.stock_analysis.StockSearchInteractor;

import view.StockAnalysisView;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;

/**
 * Builds and launches the stock analysis feature.
 */
public final class StockAnalysisApp {

    private StockAnalysisApp() {
    }

    public static StockAnalysisView createStockAnalysisView() {

        String keyId = System.getenv("APCA_API_KEY_ID");
        String secretKey = System.getenv("APCA_API_SECRET_KEY");

        if (keyId == null || keyId.isBlank()
                || secretKey == null || secretKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Please configure Alpaca API credentials.");
        }

        // Step 1: Create the Stock Analysis ViewModel.
        StockAnalysisViewModel viewModel =
                new StockAnalysisViewModel();

        // Step 2: Create the Stock Analysis Presenter.
        StockAnalysisPresenter presenter =
                new StockAnalysisPresenter(viewModel);

        // Step 3: Connect the Alpaca API.
        AlpacaClient apiClient =
                AlpacaClient.fromEnvironment();

        StockAnalysisDataAccessInterface dataAccess =
                new StockAnalysisDataAccessAdapter(apiClient);

        // Step 4: Create the Stock Analysis Interactor.
        StockAnalysisInputBoundary interactor =
                new StockAnalysisInteractor(
                        dataAccess, presenter);

        // Step 5: Create the Stock Analysis Controller.
        StockAnalysisController controller =
                new StockAnalysisController(interactor);

        // Step 6: Create the Stock Search ViewModel.
        StockSearchViewModel searchViewModel =
                new StockSearchViewModel();

        // Step 7: Create the Stock Search Presenter.
        StockSearchPresenter searchPresenter =
                new StockSearchPresenter(searchViewModel);

        // Step 8: Create the Alpaca Stock Search Data Access.
        AlpacaStockSearchDataAccessObject searchDataAccess =
                new AlpacaStockSearchDataAccessObject(
                        CachedStockDirectory.forAlpaca(apiClient));

        // Step 9: Create the Stock Search Interactor.
        StockSearchInputBoundary searchInteractor =
                new StockSearchInteractor(
                        searchDataAccess, searchPresenter);

        // Step 10: Create the Stock Search Controller.
        StockSearchController searchController =
                new StockSearchController(searchInteractor);

        // Step 11: Create the Stock Analysis View.
        StockAnalysisView view = new StockAnalysisView(
                controller,
                viewModel,
                searchController,
                searchViewModel
        );

// Step 12: Configure retry and load the stock directory.
        view.setRetryAction(
                () -> loadStockDirectory(view, searchDataAccess));

        loadStockDirectory(view, searchDataAccess);

        return view;
    }

    private static void loadStockDirectory(
            StockAnalysisView view,
            AlpacaStockSearchDataAccessObject searchDataAccess) {

        view.setDirectoryLoading(true);

        SwingWorker<Void, Void> directoryLoader =
                new SwingWorker<>() {

                    @Override
                    protected Void doInBackground() throws Exception {
                        searchDataAccess.preload();
                        return null;
                    }

                    @Override
                    protected void done() {
                        try {
                            get();
                            view.setDirectoryLoading(false);
                        }
                        catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            view.showDirectoryError();
                        }
                        catch (ExecutionException exception) {
                            view.showDirectoryError();
                        }
                    }
                };

        directoryLoader.execute();
    }

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {
            try {
                StockAnalysisView view =
                        createStockAnalysisView();

                JFrame frame = new JFrame("Stock Analysis");

                frame.setDefaultCloseOperation(
                        JFrame.EXIT_ON_CLOSE);

                frame.setContentPane(view);
                frame.setSize(900, 650);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);

            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(
                        null,
                        e.getMessage(),
                        "Stock Analysis",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
