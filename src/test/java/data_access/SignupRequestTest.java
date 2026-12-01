package data_access;

import app.SignupAppBuilder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import entity.CommonUserFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import view.SignupView;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignupRequestTest {
    private HttpServer server;
    private SignupView form;
    private JButton submit;
    private JLabel status;
    private final Semaphore formReady = new Semaphore(0);
    private final AtomicBoolean offEdtUpdate = new AtomicBoolean();
    private final CountDownLatch releaseLookup = new CountDownLatch(1);

    @BeforeEach
    void createForm() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        CommonUserFactory factory = new CommonUserFactory();
        CourseUserDataAccessObject dao = new CourseUserDataAccessObject(factory, url);
        SwingUtilities.invokeAndWait(() -> {
            form = SignupAppBuilder.createSignupView(dao, factory);
            form.setSize(480, 320);
            for (Component component : form.getComponents()) {
                if (component instanceof JTextField) {
                    ((JTextField) component).setText("test-input");
                } else if (component instanceof JButton) {
                    submit = (JButton) component;
                } else if (component instanceof JLabel && ((JLabel) component).getText().isEmpty()) {
                    status = (JLabel) component;
                }
            }
            submit.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    formReady.release();
                }
            });
            status.addPropertyChangeListener("text", event -> {
                if (!SwingUtilities.isEventDispatchThread()) {
                    offEdtUpdate.set(true);
                }
            });
        });
    }

    @AfterEach
    void stopServer() {
        releaseLookup.countDown();
        server.stop(0);
    }

    @Test
    void delayedLookupKeepsFormResponsiveAndFailedLookupAllowsRetry() throws Exception {
        AtomicInteger lookups = new AtomicInteger();
        AtomicInteger saves = new AtomicInteger();
        CountDownLatch firstLookup = new CountDownLatch(1);
        server.createContext("/checkIfUserExists", exchange -> {
            if (lookups.incrementAndGet() == 1) {
                firstLookup.countDown();
                try {
                    releaseLookup.await(5, SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                reply(exchange, 503);
            } else {
                reply(exchange, 404);
            }
        });
        server.createContext("/user", exchange -> {
            saves.incrementAndGet();
            reply(exchange, 200);
        });
        server.start();

        SwingUtilities.invokeLater(() -> submit.doClick(0));
        assertTrue(firstLookup.await(3, SECONDS));
        FutureTask<Void> checkForm = new FutureTask<>(() -> {
            assertFalse(submit.isEnabled());
            assertEquals("Signing up...", status.getText());
            submit.doClick(0);
            return null;
        });
        SwingUtilities.invokeLater(checkForm);
        checkForm.get(2, SECONDS);
        releaseLookup.countDown();
        assertReadyWith("Could not check the username. Please try again.");
        assertEquals(1, lookups.get());
        assertEquals(0, saves.get());

        SwingUtilities.invokeLater(() -> submit.doClick(0));
        assertReadyWith("Signup successful!");
        assertEquals(2, lookups.get());
        assertEquals(1, saves.get());
    }

    @Test
    void failedSaveDisplaysUnconfirmedResult() throws Exception {
        server.createContext("/checkIfUserExists", exchange -> reply(exchange, 404));
        server.createContext("/user", exchange -> reply(exchange, 503));
        server.start();

        SwingUtilities.invokeLater(() -> submit.doClick(0));
        assertReadyWith("Could not confirm sign-up. Try logging in before signing up again.");
    }

    private void assertReadyWith(String message) throws Exception {
        assertTrue(formReady.tryAcquire(4, SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(submit.isEnabled());
            assertEquals(message, status.getText());
            form.doLayout();
            assertTrue(status.getFontMetrics(status.getFont()).stringWidth(message) <= status.getWidth());
        });
        assertFalse(offEdtUpdate.get());
    }

    private static void reply(HttpExchange exchange, int statusCode) throws IOException {
        byte[] body = ("{\"status_code\":" + statusCode + "}").getBytes(StandardCharsets.UTF_8);
        try {
            exchange.sendResponseHeaders(statusCode, body.length);
            exchange.getResponseBody().write(body);
        } finally {
            exchange.close();
        }
    }
}
