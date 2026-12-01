package app;

import data_access.AlpacaStockSearchDataAccessObject;
import interface_adapter.stock_analysis.StockSearchController;
import interface_adapter.stock_analysis.StockSearchPresenter;
import interface_adapter.stock_analysis.StockSearchViewModel;
import stockprototype.AlpacaClient;
import stockprototype.CachedStockDirectory;
import use_case.stock_analysis.StockSearchInteractor;
import view.StockSearchPanel;

import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Builds reusable stock search fields for other features.
 */
public final class StockSearchAppBuilder {

    private StockSearchAppBuilder() {
    }

    private static class SharedDirectory {

        private static final AlpacaStockSearchDataAccessObject DAO =
                new AlpacaStockSearchDataAccessObject(
                        CachedStockDirectory.forAlpaca(
                                AlpacaClient.fromEnvironment()));
    }

    public static StockSearchPanel createSearchPanel(
            Consumer<String> onError) {

        AlpacaStockSearchDataAccessObject dataAccess =
                SharedDirectory.DAO;

        StockSearchViewModel viewModel =
                new StockSearchViewModel();

        StockSearchPresenter presenter =
                new StockSearchPresenter(viewModel);

        StockSearchInteractor interactor =
                new StockSearchInteractor(dataAccess, presenter);

        StockSearchController controller =
                new StockSearchController(interactor);

        StockSearchPanel panel = new StockSearchPanel(
                controller,
                viewModel,
                symbol -> {},
                onError,
                false
        );

        loadDirectory(panel, dataAccess, onError);

        return panel;
    }


    private static void loadDirectory(
            StockSearchPanel panel,
            AlpacaStockSearchDataAccessObject dataAccess,
            Consumer<String> onError) {

        panel.setManualEntryMode(false);
        panel.setLoading(true);

        SwingWorker<Void, Void> worker =
                new SwingWorker<>() {

                    @Override
                    protected Void doInBackground() throws Exception {
                        dataAccess.preload();
                        return null;
                    }

                    @Override
                    protected void done() {
                        try {
                            get();
                            panel.setManualEntryMode(false);
                        }
                        catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            panel.setManualEntryMode(true);

                            onError.accept(
                                    "Stock directory loading interrupted. "
                                            + "Enter a ticker manually.");
                        }
                        catch (ExecutionException exception) {
                            panel.setManualEntryMode(true);

                            onError.accept(
                                    "Stock directory unavailable. "
                                            + "Enter a ticker manually.");
                        }
                        finally {
                            panel.setLoading(false);
                        }
                    }
                };

        worker.execute();
    }
}
