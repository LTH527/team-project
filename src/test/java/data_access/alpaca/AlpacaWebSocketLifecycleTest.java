package data_access.alpaca;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class AlpacaWebSocketLifecycleTest {
    @Test
    void closingBeforeAuthenticationCancelsTheHandshakeAndIgnoresLateMessages() {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport);
        RecordingSocket socket = transport.sockets.remove();
        AtomicInteger prices = new AtomicInteger();
        feed.setPriceUpdateListener((ticker, price) -> prices.incrementAndGet());

        feed.close();
        feed.close();
        socket.listener.onOpen(socket, null);
        socket.listener.onMessage(socket, "[{\"T\":\"t\",\"S\":\"AAPL\",\"p\":25}]");
        socket.listener.onFailure(socket, new IOException("closed"), null);

        assertEquals(1, socket.cancels);
        assertEquals(0, socket.messages);
        assertEquals(0, prices.get());
    }

    @Test
    void reconnectsAfterFailureAndClosesOnlyTheCurrentAuthenticatedSocket() throws Exception {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport);
        try {
            RecordingSocket first = transport.sockets.remove();
            first.listener.onFailure(first, new IOException("connection lost"), null);
            RecordingSocket second = transport.sockets.poll(5, TimeUnit.SECONDS);
            assertNotNull(second);
            second.listener.onMessage(second, "[{\"T\":\"success\",\"msg\":\"authenticated\"}]");

            first.listener.onClosed(first, 1000, "late close callback");
            feed.close();
            feed.close();
            second.listener.onClosed(second, 1000, "closed");

            assertEquals(1, second.closes);
            assertEquals(0, second.cancels);
        } finally {
            feed.close();
        }
    }

    @Test
    void closingWhileAReconnectIsQueuedPreventsTheNextConnection() throws InterruptedException {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient("key", "secret", transport);
        RecordingSocket socket = transport.sockets.remove();

        socket.listener.onFailure(socket, new IOException("connection lost"), null);
        feed.close();

        assertNull(transport.sockets.poll(2500, TimeUnit.MILLISECONDS));
    }

    @Test
    void unsubscribingStopsTheTickerFromTheTradeFeed() {
        RecordingClient transport = new RecordingClient();
        AlpacaWebSocketClient feed = new AlpacaWebSocketClient(
                "key", "secret", transport);
        try {
            RecordingSocket socket = transport.sockets.remove();
            socket.listener.onMessage(
                    socket, "[{\"T\":\"success\",\"msg\":\"authenticated\"}]");

            feed.subscribe("NVDA");
            feed.unsubscribe("NVDA");

            assertEquals(2, socket.sentMessages.size());
            assertEquals(
                    "subscribe",
                    new JSONObject(socket.sentMessages.get(0)).getString("action"));
            assertEquals(
                    "unsubscribe",
                    new JSONObject(socket.sentMessages.get(1)).getString("action"));
        } finally {
            feed.close();
        }
    }

    private static final class RecordingClient extends OkHttpClient {
        private final BlockingQueue<RecordingSocket> sockets = new LinkedBlockingQueue<>();

        @Override
        public WebSocket newWebSocket(Request request, WebSocketListener listener) {
            RecordingSocket socket = new RecordingSocket(request, listener);
            sockets.add(socket);
            return socket;
        }
    }

    private static final class RecordingSocket implements WebSocket {
        private final Request request;
        private final WebSocketListener listener;
        private final List<String> sentMessages = new ArrayList<>();
        private int messages;
        private int closes;
        private int cancels;

        RecordingSocket(Request request, WebSocketListener listener) {
            this.request = request;
            this.listener = listener;
        }

        @Override
        public Request request() {
            return request;
        }

        @Override
        public long queueSize() {
            return 0;
        }

        @Override
        public boolean send(String text) {
            messages++;
            sentMessages.add(text);
            return true;
        }

        @Override
        public boolean send(ByteString bytes) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean close(int code, String reason) {
            assertEquals(1000, code);
            closes++;
            return true;
        }

        @Override
        public void cancel() {
            cancels++;
        }
    }
}
