package app;

import data_access.portfolio.PortfolioDataAccessObject;
import data_access.alpaca.AlpacaStockDataAccess;
import interface_adapter.portfolio.PortfolioController;
import presentation.portfolio.PortfolioPresenter;
import presentation.portfolio.PortfolioViewModel;
import use_case.portfolio.PortfolioDataAccessInterface;
import use_case.portfolio.PortfolioInteractor;
import use_case.portfolio.PortfolioOutputBoundary;
import use_case.portfolio.StockPriceDataAccessInterface;
import use_case.portfolio.PortfolioInputData;
import view.PortfolioView;
import view.StockSearchPanel;
import java.util.concurrent.atomic.AtomicReference;

import java.sql.SQLException;
import java.util.Objects;

public final class PortfolioAppBuilder {

    private PortfolioAppBuilder() {
    }

    public static PortfolioView createPortfolioView(String username)
            throws SQLException {

        Objects.requireNonNull(username, "username must not be null");
        PortfolioDataAccessInterface portfolioDAO =
                new PortfolioDataAccessObject();

        String alpacaKey = System.getenv("APCA_API_KEY_ID");
        String alpacaSecret = System.getenv("APCA_API_SECRET_KEY");
        if (alpacaKey == null || alpacaKey.trim().isEmpty()
                || alpacaSecret == null || alpacaSecret.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Please configure Alpaca API credentials.");
        }
        StockPriceDataAccessInterface priceDataAccess =
                new AlpacaStockDataAccess(alpacaKey, alpacaSecret);

        PortfolioViewModel viewModel = new PortfolioViewModel();
        PortfolioOutputBoundary presenter =
                new PortfolioPresenter(viewModel);

        PortfolioInteractor interactor =
                new PortfolioInteractor(
                        portfolioDAO,
                        priceDataAccess,
                        presenter);

        PortfolioController controller =
                new PortfolioController(interactor);

        AtomicReference<PortfolioView> viewReference =
                new AtomicReference<>();

        StockSearchPanel buySearchPanel =
                StockSearchAppBuilder.createSearchPanel(message -> {
                    PortfolioView view = viewReference.get();
                    if (view != null) {
                        view.showSearchError(message);
                    }
                });

        StockSearchPanel sellSearchPanel =
                StockSearchAppBuilder.createSearchPanel(message -> {
                    PortfolioView view = viewReference.get();
                    if (view != null) {
                        view.showSearchError(message);
                    }
                });

        if (priceDataAccess instanceof AlpacaStockDataAccess) {
            AlpacaStockDataAccess alpacaDataAccess =
                    (AlpacaStockDataAccess) priceDataAccess;
            alpacaDataAccess.setPriceUpdateListener((ticker, price) ->
                    interactor.execute(new PortfolioInputData(
                            username,
                            PortfolioInputData.Operation.VIEW)));
            PortfolioView view = new PortfolioView(
                    controller,
                    viewModel,
                    username,
                    alpacaDataAccess::close,
                    buySearchPanel,
                    sellSearchPanel
            );

            viewReference.set(view);
            return view;
        }

        PortfolioView view = new PortfolioView(
                controller,
                viewModel,
                username,
                buySearchPanel,
                sellSearchPanel
        );

        viewReference.set(view);
        return view;
    }

}
