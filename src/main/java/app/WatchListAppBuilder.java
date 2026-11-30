package app;

import data_access.WatchListStockDataAccessObject;
import interface_adapter.watchlist.WatchListController;
import interface_adapter.watchlist.WatchListViewModel;
import interface_adapter.watchlist.WatchlistPresenter;
import stockprototype.StockDataSource;
import use_case.watchlist.WatchListDataAccessInterface;
import use_case.watchlist.WatchListInteractor;
import use_case.watchlist.WatchlistInputBoundary;
import use_case.watchlist.WatchlistOutputBoundary;
import use_case.watchlist.WatchlistStockDataAccessInterface;
import view.WatchlistView;
import view.StockSearchPanel;
import java.util.concurrent.atomic.AtomicReference;

public class WatchListAppBuilder {

    public static WatchlistView createWatchlistView(String userName, StockDataSource stockDataSource, WatchListDataAccessInterface watchListDAO){
        WatchlistStockDataAccessInterface priceDAO = new WatchListStockDataAccessObject(stockDataSource);
        WatchListViewModel viewModel = new WatchListViewModel();

        WatchlistOutputBoundary presenter = new WatchlistPresenter(viewModel);

        WatchlistInputBoundary interactor = new WatchListInteractor(watchListDAO, priceDAO, presenter);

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
                searchPanel
        );

        viewReference.set(view);

        return view;
    }
}
