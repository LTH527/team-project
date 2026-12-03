package data_access.alpaca;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import stockprototype.StockSymbol;
import use_case.portfolio.StockPriceDataAccessInterface;
import use_case.stock_data.LiveStockPriceDataAccessInterface;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public final class AlpacaStockDataAccess
        implements StockPriceDataAccessInterface,
        LiveStockPriceDataAccessInterface {

    private static final String SNAPSHOT_URL =
            "https://data.alpaca.markets/v2/stocks/snapshots";

    private final String apiKey;
    private final String apiSecret;
    private final AlpacaWebSocketClient webSocketClient;
    private final OkHttpClient httpClient;
    private final ConcurrentHashMap<String, Set<BiConsumer<String, BigDecimal>>>
            tickerListeners = new ConcurrentHashMap<>();
    private final Set<BiConsumer<String, BigDecimal>> allPriceListeners =
            ConcurrentHashMap.newKeySet();

    public AlpacaStockDataAccess(String apiKey, String apiSecret) {
        this(apiKey, apiSecret, new OkHttpClient(),
                new AlpacaWebSocketClient(apiKey, apiSecret));
    }

    public AlpacaStockDataAccess(
            String apiKey,
            String apiSecret,
            OkHttpClient httpClient,
            AlpacaWebSocketClient webSocketClient) {
        this.apiKey = requireCredential(apiKey, "APCA_API_KEY_ID");
        this.apiSecret = requireCredential(apiSecret, "APCA_API_SECRET_KEY");
        this.httpClient = Objects.requireNonNull(httpClient);
        this.webSocketClient = Objects.requireNonNull(webSocketClient);
        this.webSocketClient.setPriceUpdateListener(this::notifyPriceUpdate);
    }

    @Override
    public synchronized BigDecimal getCurrentPrice(String ticker) throws IOException {
        String normalized = StockSymbol.normalize(ticker);
        webSocketClient.subscribe(normalized);

        BigDecimal cachedPrice = webSocketClient.getLatestPrice(normalized);
        if (cachedPrice != null) {
            return cachedPrice;
        }

        Request request = new Request.Builder()
                .url(SNAPSHOT_URL + "?symbols=" + normalized + "&feed=iex")
                .header("Accept", "application/json")
                .header("APCA-API-KEY-ID", apiKey)
                .header("APCA-API-SECRET-KEY", apiSecret)
                .get()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.code() == 401 || response.code() == 403) {
                throw new IOException("Alpaca credentials were rejected.");
            }
            if (!response.isSuccessful()) {
                throw new IOException("Alpaca returned HTTP " + response.code() + ".");
            }
            if (response.body() == null) {
                throw new IOException("Alpaca returned an empty snapshot.");
            }

            AlpacaPriceParser.AlpacaSnapshot snapshot =
                    AlpacaPriceParser.parseSnapshot(response.body().string(), normalized);
            webSocketClient.setLatestPrice(normalized,
                    snapshot.getPrice(), snapshot.getTimestamp());
            return webSocketClient.getLatestPrice(normalized);
        } catch (IOException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IOException("Could not retrieve the Alpaca stock snapshot.");
        }
    }

    @Override
    public void close() {
        tickerListeners.clear();
        allPriceListeners.clear();
        webSocketClient.close();
        httpClient.dispatcher().executorService().shutdown();
        httpClient.connectionPool().evictAll();
    }

    @Override
    public Subscription subscribe(
            String ticker,
            BiConsumer<String, BigDecimal> priceUpdateListener) {
        String normalized = StockSymbol.normalize(ticker);
        BiConsumer<String, BigDecimal> listener = Objects.requireNonNull(
                priceUpdateListener, "priceUpdateListener must not be null");
        tickerListeners.compute(normalized, (key, existing) -> {
            Set<BiConsumer<String, BigDecimal>> listeners = existing;
            if (listeners == null) {
                listeners = ConcurrentHashMap.newKeySet();
            }
            listeners.add(listener);
            webSocketClient.subscribe(normalized);
            return listeners;
        });

        return () -> {
            tickerListeners.computeIfPresent(normalized, (key, listeners) -> {
                listeners.remove(listener);
                if (listeners.isEmpty()) {
                    webSocketClient.unsubscribe(normalized);
                    return null;
                }
                return listeners;
            });
        };
    }

    @Override
    public Subscription addPriceUpdateListener(
            BiConsumer<String, BigDecimal> priceUpdateListener) {
        BiConsumer<String, BigDecimal> listener = Objects.requireNonNull(
                priceUpdateListener, "priceUpdateListener must not be null");
        allPriceListeners.add(listener);
        return () -> allPriceListeners.remove(listener);
    }

    private void notifyPriceUpdate(String ticker, BigDecimal price) {
        Set<BiConsumer<String, BigDecimal>> listeners =
                tickerListeners.get(ticker);
        if (listeners != null) {
            for (BiConsumer<String, BigDecimal> listener : listeners) {
                listener.accept(ticker, price);
            }
        }
        for (BiConsumer<String, BigDecimal> listener : allPriceListeners) {
            listener.accept(ticker, price);
        }
    }

    private static String requireCredential(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Set " + name + " and APCA_API_SECRET_KEY in your run configuration.");
        }
        return value.trim();
    }
}
