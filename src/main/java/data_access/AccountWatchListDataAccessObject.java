package data_access;

import entity.Watchlist;
import use_case.watchlist.WatchListDataAccessInterface;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class AccountWatchListDataAccessObject implements WatchListDataAccessInterface {

    private static final String DEFAULT_FOLDER = "watchlists";

    private final Path folder;

    public AccountWatchListDataAccessObject() {
        this(Paths.get(DEFAULT_FOLDER));
    }

    public AccountWatchListDataAccessObject(Path folder) {
        this.folder = folder;
    }

    @Override
    public Watchlist get(String username) {
        Watchlist watchlist = new Watchlist();
        Path file = fileFor(username);

        if (!Files.exists(file)) {
            return watchlist;
        }

        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) {
                    watchlist.addStock(line.trim());
                }
            }
        } catch (IOException error) {
            throw new RuntimeException("Could not read watchlist", error);
        }
        return watchlist;
    }

    @Override
    public void save(String username, Watchlist watchlist) {
        try {
            Files.createDirectories(folder);
            Files.write(fileFor(username), watchlist.getStocks(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new RuntimeException("Could not save watchlist", error);
        }
    }

    private Path fileFor(String username) {
        // URL-encode the name so unusual characters cannot break the file path
        return folder.resolve(URLEncoder.encode(username, StandardCharsets.UTF_8) + ".txt");
    }

}
