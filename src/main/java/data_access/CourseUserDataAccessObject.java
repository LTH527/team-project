package data_access;

import entity.User;
import entity.UserFactory;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.login.LoginUserDataAccessInterface;
import use_case.login.UserDataAccessException;
import use_case.signup.SignupUserDataAccessInterface;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class CourseUserDataAccessObject
        implements LoginUserDataAccessInterface,
        SignupUserDataAccessInterface {

    private static final String BASE_URL =
            "https://csc207-20269-vm.teach.cs.toronto.edu";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final UserFactory userFactory;
    private final String baseUrl;

    private String currentUsername;

    public CourseUserDataAccessObject(UserFactory userFactory) {
        this(userFactory, BASE_URL);
    }

    CourseUserDataAccessObject(UserFactory userFactory, String baseUrl) {
        this.userFactory = userFactory;
        this.baseUrl = baseUrl;
    }

    @Override
    public boolean existsByName(String username) {
        JSONObject result = lookup("/checkIfUserExists", username);
        int statusCode = result.getInt("status_code");

        if (statusCode == 200) {
            return true;
        }
        if (statusCode == 404) {
            return false;
        }
        throw new UserDataAccessException(
                "User API returned unexpected status: " + statusCode);
    }

    @Override
    public User get(String username) {
        JSONObject result = lookup("/user", username);

        if (result.getInt("status_code") != 200) {
            throw new UserDataAccessException(
                    result.optString("message", "User not found."));
        }

        JSONObject user = result.getJSONObject("user");
        return userFactory.create(
                user.getString("username"),
                user.getString("password"));
    }

    private JSONObject lookup(String path, String username) {
        String query = "?username";
        if (username != null) {
            query += "=" + URLEncoder.encode(username, StandardCharsets.UTF_8).replace("+", "%20");
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path + query))
                .timeout(TIMEOUT)
                .GET()
                .build();
        return executeRequest(request);
    }

    @Override
    public void save(User user) {
        JSONObject json = new JSONObject();
        json.put("username", user.getName());
        json.put("password", user.getPassword());

        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/user"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                .build();

        JSONObject result = executeRequest(request);
        if (result.getInt("status_code") != 200) {
            throw new UserDataAccessException(
                    result.optString("message", "Could not save user."));
        }
    }

    @Override
    public void setCurrentUsername(String username) {
        this.currentUsername = username;
    }

    @Override
    public String getCurrentUsername() {
        return currentUsername;
    }

    private JSONObject executeRequest(HttpRequest request) {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject result = new JSONObject(response.body());
            int httpStatus = response.statusCode();
            int statusCode = result.getInt("status_code");
            if ((httpStatus < 200 || httpStatus >= 300) && httpStatus != statusCode) {
                throw new UserDataAccessException("User API returned HTTP " + httpStatus);
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UserDataAccessException("User API request interrupted.", e);
        } catch (IOException e) {
            throw new UserDataAccessException("Could not connect to the User API.", e);
        } catch (JSONException e) {
            throw new UserDataAccessException("Invalid response from the User API.", e);
        }
    }
}
