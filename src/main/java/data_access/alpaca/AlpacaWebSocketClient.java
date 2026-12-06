package data_access.alpaca;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class AlpacaWebSocketClient {

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final URI FEED_URI = URI.create("wss://stream.data.alpaca.markets/v2/iex");

    private final String apiKey;
    private final String apiSecret;
    private final Function<WebSocket.Listener, CompletableFuture<WebSocket>> openSocket;
    private final Map<String, CachedPrice> latestPrices =
            new ConcurrentHashMap<>();
    private final Set<String> subscribedTickers =
            ConcurrentHashMap.newKeySet();

    private Connection current;
    private boolean closed;
    private volatile BiConsumer<String, BigDecimal> priceUpdateListener =
            (ticker, price) -> { };
    private final ScheduledExecutorService reconnectExecutor =
            Executors.newSingleThreadScheduledExecutor();

    public AlpacaWebSocketClient(String apiKey, String apiSecret) {
        this(apiKey, apiSecret, HTTP_CLIENT);
    }

    public AlpacaWebSocketClient(String apiKey, String apiSecret,
                                 HttpClient httpClient) {
        this(apiKey, apiSecret, listener -> httpClient.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(10)).buildAsync(FEED_URI, listener));
    }

    AlpacaWebSocketClient(String apiKey, String apiSecret,
                          Function<WebSocket.Listener, CompletableFuture<WebSocket>> openSocket) {
        this.apiKey = requireCredential(apiKey, "APCA_API_KEY_ID");
        this.apiSecret = requireCredential(apiSecret, "APCA_API_SECRET_KEY");
        this.openSocket = Objects.requireNonNull(openSocket);
        connect();
    }

    public synchronized void subscribe(String ticker) {
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        if (closed || !subscribedTickers.add(normalized)) {
            return;
        }

        if (current != null && current.authenticated) {
            current.sendSubscription("subscribe", new JSONArray().put(normalized));
        }
    }

    public synchronized void unsubscribe(String ticker) {
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        if (closed || !subscribedTickers.remove(normalized)) {
            return;
        }

        if (current != null && current.authenticated) {
            current.sendSubscription("unsubscribe", new JSONArray().put(normalized));
        }
        latestPrices.remove(normalized);
    }

    public BigDecimal getLatestPrice(String ticker) {
        CachedPrice cached = latestPrices.get(
                ticker.trim().toUpperCase(Locale.ROOT));
        return cached == null ? null : cached.getPrice();
    }

    public void setLatestPrice(String ticker, BigDecimal price, Instant timestamp) {
        latestPrices.compute(ticker.trim().toUpperCase(Locale.ROOT),
                (key, existing) -> existing == null
                        || timestamp.compareTo(existing.getTimestamp()) >= 0
                        ? new CachedPrice(price, timestamp)
                        : existing);
    }

    public void setPriceUpdateListener(
            BiConsumer<String, BigDecimal> priceUpdateListener) {
        this.priceUpdateListener = Objects.requireNonNull(
                priceUpdateListener, "priceUpdateListener must not be null");
    }

    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        priceUpdateListener = (ticker, price) -> { };
        reconnectExecutor.shutdownNow();
        if (current != null) {
            Connection connection = current;
            current = null;
            connection.stop();
        }
    }

    private synchronized void connect() {
        if (closed) {
            return;
        }
        Connection connection = new Connection();
        current = connection;
        connection.handshake = openSocket.apply(connection);
        connection.handshake.whenComplete((socket, failure) -> {
            if (failure != null) {
                disconnected(connection);
            }
        });
    }

    private synchronized void disconnected(Connection connection) {
        if (current == connection) {
            current = null;
            reconnectExecutor.schedule(this::connect, 2, TimeUnit.SECONDS);
        }
    }

    private synchronized boolean isCurrent(Connection connection) {
        return current == connection;
    }

    private final class Connection implements WebSocket.Listener {
        private final StringBuilder text = new StringBuilder();
        private final ByteArrayOutputStream binary = new ByteArrayOutputStream();
        private CompletableFuture<WebSocket> handshake;
        private CompletableFuture<WebSocket> lastSend;
        private WebSocket socket;
        private boolean authenticated;

        @Override
        public void onOpen(WebSocket opened) {
            synchronized (AlpacaWebSocketClient.this) {
                if (current != this) {
                    opened.abort();
                    return;
                }
                socket = opened;
                lastSend = CompletableFuture.completedFuture(opened);
                send(new JSONObject().put("action", "auth").put("key", apiKey).put("secret", apiSecret));
            }
            opened.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket opened, CharSequence fragment, boolean last) {
            text.append(fragment);
            if (last) {
                handleMessages(text.toString());
                text.setLength(0);
            }
            opened.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket opened, ByteBuffer fragment, boolean last) {
            byte[] bytes = new byte[fragment.remaining()];
            fragment.get(bytes);
            binary.write(bytes, 0, bytes.length);
            if (last) {
                handleMessages(binary.toString(StandardCharsets.UTF_8));
                binary.reset();
            }
            opened.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket opened, int statusCode, String reason) {
            disconnected(this);
            return null;
        }

        @Override
        public void onError(WebSocket opened, Throwable error) {
            disconnected(this);
        }

        private void handleMessages(String payload) {
            if (!isCurrent(this)) {
                return;
            }
            try {
                JSONArray messages = new JSONArray(payload);
                for (int index = 0; index < messages.length(); index++) {
                    JSONObject message = messages.getJSONObject(index);
                    String type = message.optString("T");
                    if ("success".equals(type) && "authenticated".equals(message.optString("msg"))) {
                        onAuthenticated();
                    } else if ("t".equals(type)) {
                        String ticker = message.optString("S").trim().toUpperCase(Locale.ROOT);
                        if (AlpacaPriceParser.updateTradePrices(message, latestPrices)) {
                            BigDecimal price = getLatestPrice(ticker);
                            if (price != null && isCurrent(this)) {
                                priceUpdateListener.accept(ticker, price);
                            }
                        }
                    } else if ("error".equals(type)) {
                        System.err.println("Alpaca WebSocket error: " + message.optString("msg", "Unknown error"));
                    }
                }
            } catch (RuntimeException ignored) {
                // Keep the last valid cached prices on malformed feed messages.
            }
        }

        private void onAuthenticated() {
            synchronized (AlpacaWebSocketClient.this) {
                if (current == this) {
                    authenticated = true;
                    if (!subscribedTickers.isEmpty()) {
                        sendSubscription("subscribe", new JSONArray(subscribedTickers));
                    }
                }
            }
        }

        private void sendSubscription(String action, JSONArray tickers) {
            send(new JSONObject().put("action", action).put("trades", tickers));
        }

        private void send(JSONObject message) {
            // The JDK allows only one outstanding text send per socket.
            lastSend = lastSend.thenCompose(opened -> isCurrent(this)
                    ? opened.sendText(message.toString(), true)
                    : CompletableFuture.completedFuture(opened));
            lastSend.whenComplete((opened, failure) -> {
                if (failure != null) {
                    disconnected(this);
                    socket.abort();
                }
            });
        }

        private void stop() {
            if (socket == null) {
                handshake.cancel(true);
            } else if (authenticated) {
                socket.sendClose(WebSocket.NORMAL_CLOSURE, "Price feed closed")
                        .exceptionally(failure -> {
                            socket.abort();
                            return socket;
                        });
            } else {
                socket.abort();
            }
        }
    }

    private static String requireCredential(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Set " + name + " and APCA_API_SECRET_KEY in your run configuration.");
        }
        return value.trim();
    }

    public static final class CachedPrice {
        private final BigDecimal price;
        private final Instant timestamp;

        public CachedPrice(BigDecimal price, Instant timestamp) {
            this.price = price;
            this.timestamp = timestamp;
        }

        public BigDecimal getPrice() {
            return price;
        }

        public Instant getTimestamp() {
            return timestamp;
        }
    }
}
