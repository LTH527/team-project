package data_access.alpaca;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlpacaWebSocketLifecycleTest {
    private static final String AUTHENTICATED = "[{\"T\":\"success\",\"msg\":\"authenticated\"}]";
    private static final String TRADE = "[{\"T\":\"t\",\"S\":\"AAPL\",\"p\":25}]";

    @Test
    void closingBeforeAuthenticationCancelsTheHandshakeAndIgnoresLateMessages() {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport::connect);
        RecordingSocket socket = transport.sockets.remove();
        AtomicInteger prices = new AtomicInteger();
        feed.setPriceUpdateListener((ticker, price) -> prices.incrementAndGet());

        feed.close();
        feed.close();
        assertTrue(socket.handshake.isCancelled());
        socket.open();
        socket.listener.onText(socket, TRADE, true);
        socket.listener.onError(socket, new IOException("closed"));

        assertEquals(1, socket.aborts);
        assertTrue(socket.sentMessages.isEmpty());
        assertEquals(0, prices.get());
    }

    @Test
    void reconnectsAfterFailedHandshakeAndClosesOnlyTheCurrentAuthenticatedSocket() throws Exception {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport::connect);
        try {
            RecordingSocket first = transport.sockets.remove();
            first.handshake.completeExceptionally(new IOException("connection lost"));
            RecordingSocket second = transport.sockets.poll(5, TimeUnit.SECONDS);
            assertNotNull(second);
            second.open();
            second.listener.onText(second, AUTHENTICATED, true);

            first.listener.onClose(first, 1000, "late close callback");
            feed.close();
            feed.close();
            second.listener.onClose(second, 1000, "closed");

            assertEquals(1, second.closes);
            assertEquals(0, second.aborts);
        } finally {
            feed.close();
        }
    }

    @Test
    void closingWhileAReconnectIsQueuedPreventsTheNextConnection() throws InterruptedException {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport::connect);
        RecordingSocket socket = transport.sockets.remove();
        socket.open();
        socket.listener.onError(socket, new IOException("connection lost"));
        feed.close();

        assertNull(transport.sockets.poll(2500, TimeUnit.MILLISECONDS));
    }

    @Test
    void subscribesAndUnsubscribesInOrderWhenAnEarlierSendIsStillInFlight() {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport::connect);
        try {
            RecordingSocket socket = transport.sockets.remove();
            socket.open();
            socket.listener.onText(socket, AUTHENTICATED, true);

            CompletableFuture<WebSocket> pendingSubscribe = new CompletableFuture<>();
            socket.nextSend = pendingSubscribe;
            feed.subscribe("NVDA");
            feed.unsubscribe("NVDA");
            assertEquals(List.of("auth", "subscribe"), socket.sentMessages);
            pendingSubscribe.complete(socket);
            assertEquals(List.of("auth", "subscribe", "unsubscribe"), socket.sentMessages);
        } finally {
            feed.close();
        }
    }

    @Test
    void requestsEachFragmentAndProcessesOnlyCompleteTextAndBinaryTrades() {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport::connect);
        try {
            RecordingSocket socket = transport.sockets.remove();
            socket.open();
            socket.listener.onText(socket, TRADE.substring(0, 6), false);
            assertNull(feed.getLatestPrice("AAPL"));
            socket.listener.onText(socket, TRADE.substring(6), true);
            assertEquals(new BigDecimal("25"), feed.getLatestPrice("AAPL"));

            String payload = new JSONArray().put(new JSONObject().put("T", "t").put("S", "ÄBC").put("p", 12))
                    .toString();
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            int split = payload.substring(0, payload.indexOf('Ä')).getBytes(StandardCharsets.UTF_8).length + 1;
            socket.listener.onBinary(socket, ByteBuffer.wrap(bytes, 0, split), false);
            assertNull(feed.getLatestPrice("ÄBC"));
            socket.listener.onBinary(socket, ByteBuffer.wrap(bytes, split, bytes.length - split), true);

            assertEquals(new BigDecimal("12"), feed.getLatestPrice("ÄBC"));
            assertEquals(5, socket.requested);
        } finally {
            feed.close();
        }
    }

    private static final class RecordingClient {
        private final BlockingQueue<RecordingSocket> sockets = new LinkedBlockingQueue<>();

        CompletableFuture<WebSocket> connect(WebSocket.Listener listener) {
            RecordingSocket socket = new RecordingSocket(listener);
            sockets.add(socket);
            return socket.handshake;
        }
    }

    private static final class RecordingSocket implements WebSocket {
        private final CompletableFuture<WebSocket> handshake = new CompletableFuture<>();
        private final WebSocket.Listener listener;
        private final List<String> sentMessages = new ArrayList<>();
        private int closes;
        private int aborts;
        private long requested;
        private CompletableFuture<WebSocket> nextSend;

        RecordingSocket(WebSocket.Listener listener) {
            this.listener = listener;
        }

        void open() {
            listener.onOpen(this);
            handshake.complete(this);
        }

        @Override
        public CompletableFuture<WebSocket> sendText(CharSequence text, boolean last) {
            assertTrue(last);
            sentMessages.add(new JSONObject(text.toString()).getString("action"));
            CompletableFuture<WebSocket> result = nextSend;
            nextSend = null;
            return result == null ? CompletableFuture.completedFuture(this) : result;
        }

        @Override
        public CompletableFuture<WebSocket> sendClose(int code, String reason) {
            assertEquals(1000, code);
            closes++;
            return CompletableFuture.completedFuture(this);
        }

        @Override
        public void abort() {
            aborts++;
        }

        @Override
        public void request(long amount) {
            requested += amount;
        }

        @Override
        public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<WebSocket> sendPing(ByteBuffer message) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<WebSocket> sendPong(ByteBuffer message) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String getSubprotocol() {
            return "";
        }

        @Override
        public boolean isOutputClosed() {
            return closes > 0 || aborts > 0;
        }

        @Override
        public boolean isInputClosed() {
            return aborts > 0;
        }
    }
}
