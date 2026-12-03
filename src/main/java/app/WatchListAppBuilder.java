package app;

import data_access.WatchListStockDataAccessObject;
import data_access.alpaca.AlpacaStockDataAccess;
import interface_adapter.watchlist.WatchListController;
import interface_adapter.watchlist.WatchListViewModel;
import interface_adapter.watchlist.WatchlistPresenter;
import stockprototype.StockDataSource;
import use_case.stock_data.LiveStockPriceDataAccessInterface;
import use_case.watchlist.WatchListDataAccessInterface;
import use_case.watchlist.WatchListInteractor;
import use_case.watchlist.WatchlistOutputBoundary;
import use_case.watchlist.WatchlistStockDataAccessInterface;
import view.WatchlistView;
import view.StockSearchPanel;
import java.util.concurrent.atomic.AtomicReference;

public class WatchListAppBuilder {

    public static WatchlistView createWatchlistView(String userName, StockDataSource stockDataSource, WatchListDataAccessInterface watchListDAO){
        LiveStockPriceDataAccessInterface livePriceDataAccess =
                new AlpacaStockDataAccess(
                        System.getenv("APCA_API_KEY_ID"),
                        System.getenv("APCA_API_SECRET_KEY"));
        return createWatchlistView(
                userName, stockDataSource, watchListDAO, livePriceDataAccess);
    }

    public static WatchlistView createWatchlistView(
            String userName,
            StockDataSource stockDataSource,
            WatchListDataAccessInterface watchListDAO,
            LiveStockPriceDataAccessInterface livePriceDataAccess) {
        WatchlistStockDataAccessInterface priceDAO = new WatchListStockDataAccessObject(stockDataSource);
        WatchListViewModel viewModel = new WatchListViewModel();

        WatchlistOutputBoundary presenter = new WatchlistPresenter(viewModel);

        WatchListInteractor interactor = new WatchListInteractor(
                watchListDAO, priceDAO, livePriceDataAccess, presenter);

        WatchListController controller = new WatchListController(interactor);

        AtomicReference<WatchlistView> viewReference =
                new AtomicReference<>();

        StockSearchPanel searchPanel =
                StockSearchAppBuilder.createSearchPanel(message -> {
                    WatchlistView view = viewReference.get();

                    if (view != null) {
                        view.showSearchError(message);
                    }
                });

        WatchlistView view = new WatchlistView(
                controller,
                viewModel,
                userName,
                searchPanel,
                livePriceDataAccess::close
        );

        viewReference.set(view);

        return view;
    }
}
