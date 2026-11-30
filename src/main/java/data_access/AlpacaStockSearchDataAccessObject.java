package data_access;

import entity.StockSearchResult;
import stockprototype.StockListing;
import stockprototype.StockSymbolDirectory;
import use_case.stock_analysis.StockSearchDataAccessInterface;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Searches stocks using the Alpaca stock directory.
 */
public class AlpacaStockSearchDataAccessObject
        implements StockSearchDataAccessInterface {

    private final StockSymbolDirectory directory;

    private List<StockListing> listings;

    public AlpacaStockSearchDataAccessObject(
            StockSymbolDirectory directory) {
        this.directory = Objects.requireNonNull(directory);
    }

    /**
     * Preloads the stock directory.
     */
    public void preload() throws IOException {
        getListings();
    }

    /**
     * Loads the stock directory once for this DAO instance.
     */
    private synchronized List<StockListing> getListings()
            throws IOException {

        if (listings == null) {
            List<StockListing> loaded =
                    new ArrayList<>(directory.getListings());

            if (loaded.isEmpty()) {
                throw new IOException(
                        "Stock directory is unavailable.");
            }

            loaded.sort(
                    Comparator.comparing(stock -> stock.symbol));

            listings = List.copyOf(loaded);
        }

        return listings;
    }

    @Override
    public List<StockSearchResult> searchStocks(String keywords)
            throws IOException {

        if (keywords == null) {
            return List.of();
        }

        if (keywords.isBlank()) {
            List<StockSearchResult> results = new ArrayList<>();

            for (StockListing stock : getListings()) {
                results.add(new StockSearchResult(
                        stock.symbol, stock.name));
            }

            return results;
        }

        String query =
                keywords.strip().toUpperCase(Locale.ROOT);

        List<StockSearchResult> exactMatches =
                new ArrayList<>();

        List<StockSearchResult> symbolMatches =
                new ArrayList<>();

        List<StockSearchResult> nameMatches =
                new ArrayList<>();

        for (StockListing stock : getListings()) {

            String symbol =
                    stock.symbol.toUpperCase(Locale.ROOT);

            String name =
                    stock.name.toUpperCase(Locale.ROOT);

            StockSearchResult result =
                    new StockSearchResult(
                            stock.symbol, stock.name);

            if (symbol.equals(query)
                    || name.equals(query)) {
                exactMatches.add(result);
            }
            else if (symbol.startsWith(query)) {
                symbolMatches.add(result);
            }
            else if (query.length() >= 2
                    && name.startsWith(query)) {
                nameMatches.add(result);
            }
        }

        List<StockSearchResult> results =
                new ArrayList<>();

        results.addAll(exactMatches);
        results.addAll(symbolMatches);
        results.addAll(nameMatches);

        return results;
    }
}
