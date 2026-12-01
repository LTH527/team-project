package data_access;


import entity.Watchlist;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import java.nio.file.Path;
import java.util.List;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


public class AccountWatchListDataAccessObjectTest {

    @TempDir
    Path folder;

    @Test
    void getReturnsEmptyWatchlistForNewUser() {
        AccountWatchListDataAccessObject dao = new AccountWatchListDataAccessObject(folder);

        assertTrue(dao.get("sam").getStocks().isEmpty());
    }

    @Test
    void savedStocksAreReadBackInOrder() {
        AccountWatchListDataAccessObject dao = new AccountWatchListDataAccessObject(folder);
        Watchlist watchlist = new Watchlist();
        watchlist.addStock("IBM");
        watchlist.addStock("AAPL");
        watchlist.addStock("MSFT");

        dao.save("sam", watchlist);

        assertEquals(List.of("IBM", "AAPL", "MSFT"), dao.get("sam").getStocks());
    }

    @Test
    void watchlistSurvivesANewDaoInstance() {
        Watchlist watchlist = new Watchlist();
        watchlist.addStock("IBM");
        new AccountWatchListDataAccessObject(folder).save("sam", watchlist);

        assertEquals(List.of("IBM"), new AccountWatchListDataAccessObject(folder).get("sam").getStocks());
    }

    @Test
    void removingAStockAndSavingKeepsTheRest() {
        AccountWatchListDataAccessObject dao = new AccountWatchListDataAccessObject(folder);
        Watchlist watchlist = new Watchlist();
        watchlist.addStock("IBM");
        watchlist.addStock("AAPL");
        dao.save("sam", watchlist);

        Watchlist loaded = dao.get("sam");
        loaded.removeStock("IBM");
        dao.save("sam", loaded);

        assertEquals(List.of("AAPL"), dao.get("sam").getStocks());
    }

    @Test
    void emptyingTheWatchlistIsSaved() {
        AccountWatchListDataAccessObject dao = new AccountWatchListDataAccessObject(folder);
        Watchlist watchlist = new Watchlist();
        watchlist.addStock("IBM");
        dao.save("sam", watchlist);

        watchlist.removeStock("IBM");
        dao.save("sam", watchlist);

        assertTrue(dao.get("sam").getStocks().isEmpty());
    }

    @Test
    void usersHaveSeparateWatchlists() {
        AccountWatchListDataAccessObject dao = new AccountWatchListDataAccessObject(folder);
        Watchlist first = new Watchlist();
        first.addStock("IBM");
        Watchlist second = new Watchlist();
        second.addStock("AAPL");

        dao.save("sam", first);
        dao.save("alex", second);

        assertEquals(List.of("IBM"), dao.get("sam").getStocks());
        assertEquals(List.of("AAPL"), dao.get("alex").getStocks());
    }

    @Test
    void unusualUsernamesStillWork() {
        AccountWatchListDataAccessObject dao = new AccountWatchListDataAccessObject(folder);
        Watchlist watchlist = new Watchlist();
        watchlist.addStock("IBM");

        dao.save("../weird name/x", watchlist);

        assertEquals(List.of("IBM"), dao.get("../weird name/x").getStocks());
    }

}
