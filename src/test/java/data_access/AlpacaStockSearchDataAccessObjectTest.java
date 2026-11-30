package data_access;

import entity.StockSearchResult;
import org.junit.jupiter.api.Test;
import stockprototype.StockListing;
import stockprototype.StockSymbolDirectory;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlpacaStockSearchDataAccessObjectTest {

    private static class FakeDirectory
            implements StockSymbolDirectory {

        int loadCount = 0;
        boolean shouldFail = false;

        List<StockListing> listings = List.of(
                new StockListing("MSFT", "Microsoft Corporation"),
                new StockListing("AAPL", "Apple Inc."),
                new StockListing("AMD", "Advanced Micro Devices"),
                new StockListing("AMZN", "Amazon.com Inc."),
                new StockListing("TSLA", "Tesla Inc.")
        );

        @Override
        public List<String> getSymbols() throws IOException {
            return getListings().stream()
                    .map(stock -> stock.symbol)
                    .collect(Collectors.toList());
        }

        @Override
        public List<StockListing> getListings()
                throws IOException {

            loadCount++;

            if (shouldFail) {
                throw new IOException("API error");
            }

            return listings;
        }
    }

    @Test
    void exactSymbolMatchTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        List<StockSearchResult> results =
                dao.searchStocks("AAPL");

        assertEquals(1, results.size());
        assertEquals("AAPL", results.get(0).getSymbol());
        assertEquals("Apple Inc.",
                results.get(0).getCompanyName());
    }

    @Test
    void prefixMatchTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        List<StockSearchResult> results =
                dao.searchStocks("A");

        List<String> symbols = results.stream()
                .map(StockSearchResult::getSymbol)
                .collect(Collectors.toList());

        assertEquals(
                List.of("AAPL", "AMD", "AMZN"),
                symbols);
    }

    @Test
    void companyNameMatchTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        List<StockSearchResult> results =
                dao.searchStocks("Advanced");

        assertEquals(1, results.size());
        assertEquals("AMD", results.get(0).getSymbol());
    }

    @Test
    void caseInsensitiveTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        List<StockSearchResult> results =
                dao.searchStocks("  aapl  ");

        assertEquals(1, results.size());
        assertEquals("AAPL", results.get(0).getSymbol());
    }

    @Test
    void emptyKeywordsTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        List<StockSearchResult> results =
                dao.searchStocks("");

        List<String> symbols = results.stream()
                .map(StockSearchResult::getSymbol)
                .collect(Collectors.toList());

        assertEquals(
                List.of("AAPL", "AMD", "AMZN", "MSFT", "TSLA"),
                symbols);
    }

    @Test
    void noMatchesTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        assertTrue(dao.searchStocks("ZZZZZZZ").isEmpty());

        // Company names must match from the beginning.
        assertTrue(dao.searchStocks("Corporation").isEmpty());
    }

    @Test
    void cacheTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        dao.preload();

        dao.searchStocks("AAPL");
        dao.searchStocks("AMD");
        dao.searchStocks("");

        assertEquals(1, directory.loadCount);
    }

    @Test
    void apiFailureTest() {
        FakeDirectory directory = new FakeDirectory();
        directory.shouldFail = true;

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        assertThrows(IOException.class,
                () -> dao.searchStocks("AAPL"));
    }

    @Test
    void emptyDirectoryTest() {
        FakeDirectory directory = new FakeDirectory();
        directory.listings = List.of();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        assertThrows(IOException.class,
                () -> dao.searchStocks("AAPL"));
    }

    @Test
    void nullKeywordsTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        assertTrue(dao.searchStocks(null).isEmpty());
        assertEquals(0, directory.loadCount);
    }

    @Test
    void retryAfterApiFailureTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();
        directory.shouldFail = true;

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        // First attempt fails.
        assertThrows(IOException.class, dao::preload);
        assertEquals(1, directory.loadCount);

        // API becomes available again.
        directory.shouldFail = false;

        // Retry succeeds.
        assertDoesNotThrow(dao::preload);
        assertEquals(2, directory.loadCount);

        List<StockSearchResult> results =
                dao.searchStocks("AAPL");

        assertEquals(1, results.size());
        assertEquals("AAPL", results.get(0).getSymbol());

        // Successful results are cached.
        assertEquals(2, directory.loadCount);
    }

    @Test
    void retryAfterRepeatedFailuresTest() throws IOException {
        FakeDirectory directory = new FakeDirectory();
        directory.shouldFail = true;

        AlpacaStockSearchDataAccessObject dao =
                new AlpacaStockSearchDataAccessObject(directory);

        // First attempt fails.
        assertThrows(IOException.class, dao::preload);

        // Second attempt also fails.
        assertThrows(IOException.class, dao::preload);

        assertEquals(2, directory.loadCount);

        // Third attempt succeeds.
        directory.shouldFail = false;

        assertDoesNotThrow(dao::preload);
        assertEquals(3, directory.loadCount);

        List<StockSearchResult> results =
                dao.searchStocks("MSFT");

        assertEquals(1, results.size());
        assertEquals("MSFT", results.get(0).getSymbol());

        assertEquals(3, directory.loadCount);
    }
}
