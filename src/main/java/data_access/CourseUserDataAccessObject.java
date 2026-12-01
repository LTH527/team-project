package data_access;

import entity.User;
import entity.UserFactory;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONObject;
import use_case.login.LoginUserDataAccessInterface;
import use_case.login.UserDataAccessException;
import use_case.signup.SignupUserDataAccessInterface;

import java.io.IOException;

public class CourseUserDataAccessObject
        implements LoginUserDataAccessInterface,
        SignupUserDataAccessInterface {

    private static final String BASE_URL =
            "https://csc207-20269-vm.teach.cs.toronto.edu";

    private final OkHttpClient client = new OkHttpClient();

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

        HttpUrl url = HttpUrl.parse(
                        baseUrl + "/checkIfUserExists")
                .newBuilder()
                .addQueryParameter("username", username)
                .build();

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        JSONObject result = executeRequest(request);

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

        HttpUrl url = HttpUrl.parse(baseUrl + "/user")
                .newBuilder()
                .addQueryParameter("username", username)
                .build();

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        JSONObject result = executeRequest(request);

        if (result.getInt("status_code") != 200) {
            throw new UserDataAccessException(
                    result.optString("message", "User not found."));
        }

        JSONObject user = result.getJSONObject("user");

        return userFactory.create(
                user.getString("username"),
                user.getString("password"));
    }

    @Override
    public void save(User user) {

        JSONObject json = new JSONObject();

        json.put("username", user.getName());
        json.put("password", user.getPassword());

        RequestBody body = RequestBody.create(
                json.toString(),
                MediaType.parse("application/json"));

        Request request = new Request.Builder()
                .url(baseUrl + "/user")
                .post(body)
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


    private JSONObject executeRequest(Request request) {

        try (Response response = client.newCall(request).execute()) {

            if (response.body() == null) {
                throw new UserDataAccessException("Empty API response.");
            }

            JSONObject result = new JSONObject(response.body().string());
            int statusCode = result.getInt("status_code");
            if (!response.isSuccessful() && response.code() != statusCode) {
                throw new UserDataAccessException("User API returned HTTP " + response.code());
            }
            return result;

        } catch (IOException e) {
            throw new UserDataAccessException(
                    "Could not connect to the User API.", e);
        } catch (org.json.JSONException e) {
            throw new UserDataAccessException(
                    "Invalid response from the User API.", e);
        }
    }
}
