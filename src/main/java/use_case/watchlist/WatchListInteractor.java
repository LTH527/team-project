package use_case.watchlist;

import entity.Watchlist;
import use_case.stock_data.LiveStockPriceDataAccessInterface;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


public class WatchListInteractor implements WatchlistInputBoundary {

    private final WatchListDataAccessInterface watchListDataAccess;
    private final WatchlistStockDataAccessInterface watchListStockDataAccessObject;
    private final LiveStockPriceDataAccessInterface liveStockPriceDataAccess;
    private final WatchlistOutputBoundary watchlistPresenter;
    private final Map<String, Double> previousClosePrices = new HashMap<>();
    private final Map<String, Double> latestPrices = new HashMap<>();
    private final Map<String, String> priceErrors = new HashMap<>();
    private final Map<String, LiveStockPriceDataAccessInterface.Subscription>
            priceSubscriptions = new HashMap<>();
    private List<String> currentStocks = List.of();

    public WatchListInteractor(
            WatchListDataAccessInterface watchListDataAccess,
            WatchlistStockDataAccessInterface watchListStockDataAccessObject,
            LiveStockPriceDataAccessInterface liveStockPriceDataAccess,
            WatchlistOutputBoundary watchlistPresenter){
        this.watchListDataAccess = watchListDataAccess;
        this.watchListStockDataAccessObject = watchListStockDataAccessObject;
        this.liveStockPriceDataAccess = liveStockPriceDataAccess;
        this.watchlistPresenter = watchlistPresenter;
    }

    @Override
    public synchronized void showWatchlist(WatchlistInputData inputData){
        Watchlist watchlist;
        try{
            watchlist = watchListDataAccess.get(inputData.getUsername());
        }   catch (RuntimeException error){
            watchlistPresenter.prepareFailView(error.getMessage());
            return;
        }

        watchlistPresenter.prepareSuccessView(buildOutput(watchlist));
    }

    @Override
    public synchronized void addStock(WatchlistInputData inputData){
        String userName = inputData.getUsername();
        String stockWatcher = inputData.getStockWatcher();

        if (stockWatcher == null || stockWatcher.isBlank()) {
            watchlistPresenter.prepareFailView("Cannot leave entry blank");
            return;
        }

        String stock = stockWatcher.trim().toUpperCase(Locale.ROOT);
        if (!stock.matches("[A-Z0-9.\\-]{1,10}")){
            watchlistPresenter.prepareFailView("Enter a valid stock symbol");
            return;
        }

        Watchlist watchlist;
        try{
            watchlist = watchListDataAccess.get(userName);

            if (watchlist.getStocks().contains(stock)){
                watchlistPresenter.prepareFailView(stock + " is already on the watchlist");
                return;
            }
            watchlist.addStock(stock);
            watchListDataAccess.save(userName, watchlist);
        } catch (RuntimeException error){
            watchlistPresenter.prepareFailView(error.getMessage());
            return;
        }

        watchlistPresenter.prepareSuccessView(buildOutput(watchlist));
    }

    @Override
    public synchronized void removeStock (WatchlistInputData inputData){
        String username = inputData.getUsername();
        String stockWatcher = inputData.getStockWatcher();

        if (stockWatcher == null || stockWatcher.isBlank()){
            watchlistPresenter.prepareFailView("No stock selected");
            return;
        }

        String stock = stockWatcher.trim().toUpperCase(Locale.ROOT);

        Watchlist watchlist;
        try{
            watchlist = watchListDataAccess.get(username);

            if(!watchlist.getStocks().contains(stock)){
                watchlistPresenter.prepareFailView(stock + " is not on the watchlist");
                return;
            }

            watchlist.removeStock(stock);
            watchListDataAccess.save(username, watchlist);
        }
        catch (RuntimeException error){
            watchlistPresenter.prepareFailView(error.getMessage());
            return;
        }

        watchlistPresenter.prepareSuccessView(buildOutput(watchlist));
    }

    private WatchListOutputdata.Change loadChange(String stockWatcher){
        try {
            List<Double> closes =
                    watchListStockDataAccessObject.getStockPrice(stockWatcher, 1);

            if (closes == null || closes.isEmpty()){
                priceErrors.put(stockWatcher, "Not enough data available from API");
                return WatchListOutputdata.Change.failure(stockWatcher,0, 0,
                        "Not enough data available from API");
            }

            Double previousClose = closes.get(closes.size() - 1);

            if (!isValidPrice(previousClose)){
                priceErrors.put(stockWatcher, "invalid price data");
                return WatchListOutputdata.Change.failure(stockWatcher, 0, 0,"invalid price data");
            }

            previousClosePrices.put(stockWatcher, previousClose);
            LiveStockPriceDataAccessInterface.Subscription subscription =
                    priceSubscriptions.get(stockWatcher);
            if (subscription == null) {
                subscription = liveStockPriceDataAccess.subscribe(
                        stockWatcher, this::updateLivePrice);
                priceSubscriptions.put(stockWatcher, subscription);
            }

            BigDecimal currentPrice =
                    liveStockPriceDataAccess.getCurrentPrice(stockWatcher);
            if (currentPrice == null) {
                throw new IOException("No live price was returned for " + stockWatcher + ".");
            }
            double latest = currentPrice.doubleValue();
            if (!isValidPrice(latest)){
                priceErrors.put(stockWatcher, "invalid price data");
                return WatchListOutputdata.Change.failure(
                        stockWatcher, 0, 0, "invalid price data");
            }

            latestPrices.put(stockWatcher, latest);
            priceErrors.remove(stockWatcher);
            return createChange(stockWatcher, previousClose, latest);
        }
        catch (IOException | RuntimeException error){
            String message = error.getMessage() == null
                    ? "Could not retrieve the live price."
                    : error.getMessage();
            priceErrors.put(stockWatcher, message);
            return WatchListOutputdata.Change.failure(
                    stockWatcher, 0, 0, message);
        }
    }

    private boolean isValidPrice (Double price){

        return price != null && Double.isFinite(price) && price > 0;
    }

    @Override
    public synchronized void refreshChange(WatchlistInputData inputData){

        Watchlist watchlist;

        try{
            watchlist = watchListDataAccess.get(inputData.getUsername());
        }
        catch (RuntimeException error){
            watchlistPresenter.prepareFailView(error.getMessage());
            return;
        }

        watchlistPresenter.prepareSuccessView(buildOutput(watchlist));
    }

    private WatchListOutputdata buildOutput(Watchlist watchlist){
        List<String> stocks = watchlist.getStocks();
        currentStocks = List.copyOf(stocks);
        removeInactiveSubscriptions(stocks);

        List<WatchListOutputdata.Change> changes = new ArrayList<>();

        for (String stockWatcher : stocks){
            changes.add(loadChange(stockWatcher));
        }
        return new WatchListOutputdata(stocks, changes);
    }

    public synchronized void updateLivePrice(String ticker, BigDecimal price) {
        if (price == null || !currentStocks.contains(ticker)) {
            return;
        }

        Double previousClose = previousClosePrices.get(ticker);
        double latest = price.doubleValue();
        if (!isValidPrice(previousClose) || !isValidPrice(latest)) {
            return;
        }

        latestPrices.put(ticker, latest);
        priceErrors.remove(ticker);
        List<WatchListOutputdata.Change> changes = new ArrayList<>();
        for (String stock : currentStocks) {
            changes.add(createCachedChange(stock));
        }
        watchlistPresenter.prepareSuccessView(
                new WatchListOutputdata(currentStocks, changes));
    }

    private WatchListOutputdata.Change createCachedChange(String ticker) {
        String error = priceErrors.get(ticker);
        if (error != null) {
            return WatchListOutputdata.Change.failure(ticker, 0, 0, error);
        }

        Double previousClose = previousClosePrices.get(ticker);
        Double latest = latestPrices.get(ticker);
        if (previousClose == null || latest == null) {
            return WatchListOutputdata.Change.failure(
                    ticker, 0, 0, "Waiting for live price");
        }
        return createChange(ticker, previousClose, latest);
    }

    private WatchListOutputdata.Change createChange(
            String ticker, double previousClose, double latest) {
        double percent = (latest - previousClose) / previousClose * 100;
        return WatchListOutputdata.Change.success(ticker, latest, percent);
    }

    private void removeInactiveSubscriptions(List<String> stocks) {
        Set<String> active = new HashSet<>(stocks);
        for (String subscribed : new ArrayList<>(priceSubscriptions.keySet())) {
            if (!active.contains(subscribed)) {
                priceSubscriptions.remove(subscribed).close();
                previousClosePrices.remove(subscribed);
                latestPrices.remove(subscribed);
                priceErrors.remove(subscribed);
            }
        }
    }
}
