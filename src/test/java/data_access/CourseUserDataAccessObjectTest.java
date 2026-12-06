package data_access;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import entity.CommonUserFactory;
import entity.User;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseUserDataAccessObjectTest {
    @Test
    void saveAndGetUser() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<JSONObject> saved = new AtomicReference<>();
        List<String> queries = new CopyOnWriteArrayList<>();
        server.createContext("/checkIfUserExists", exchange -> {
            queries.add(exchange.getRequestURI().getRawQuery());
            int status = saved.get() == null ? 404 : 200;
            reply(exchange, status, new JSONObject().put("status_code", status));
        });
        server.createContext("/user", exchange -> {
            if ("POST".equals(exchange.getRequestMethod())) {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                saved.set(new JSONObject(body));
                reply(exchange, 200, new JSONObject().put("status_code", 200));
            } else {
                queries.add(exchange.getRequestURI().getRawQuery());
                reply(exchange, 200, new JSONObject().put("status_code", 200).put("user", saved.get()));
            }
        });
        server.start();
        try {
            CommonUserFactory factory = new CommonUserFactory();
            CourseUserDataAccessObject dao = new CourseUserDataAccessObject(factory,
                    "http://127.0.0.1:" + server.getAddress().getPort());
            String username = "René +&/=?#";
            String password = "example \"value\"";
            assertFalse(dao.existsByName(username));
            dao.save(factory.create(username, password));
            assertTrue(dao.existsByName(username));
            User user = dao.get(username);
            assertEquals(username, user.getName());
            assertEquals(password, user.getPassword());

            String encodedQuery = "username=Ren%C3%A9%20%2B%26%2F%3D%3F%23";
            assertEquals(List.of(encodedQuery, encodedQuery, encodedQuery), queries);
            dao.setCurrentUsername(username);
            assertEquals(username, dao.getCurrentUsername());
        } finally {
            server.stop(0);
        }
    }

    private static void reply(HttpExchange exchange, int status, JSONObject json) throws IOException {
        byte[] body = json.toString().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream response = exchange.getResponseBody()) {
            response.write(body);
        }
    }
}
