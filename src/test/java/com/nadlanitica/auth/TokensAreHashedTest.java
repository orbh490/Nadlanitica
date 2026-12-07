package com.nadlanitica.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** טוקן ההתחברות נשמר במסד רק כגיבוב - ועדיין עובד, וההתנתקות מבטלת אותו. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TokensAreHashedTest {

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;
    @Autowired
    AppUserRepository users;
    @Autowired
    UserSessionRepository sessions;

    @Test
    void sessionTokenIsStoredOnlyAsAHash() throws Exception {
        AppUser user = new AppUser("hash-user", "hash.user@example.com", new BCryptPasswordEncoder().encode("secret123"));
        user.setEmailVerified(true);
        users.save(user);

        var login = post("/api/auth/login", "{\"email\":\"hash.user@example.com\",\"password\":\"secret123\"}", null);
        assertThat(login.statusCode()).isEqualTo(200);
        Matcher m = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(login.body());
        assertThat(m.find()).isTrue();
        String token = m.group(1);

        assertThat(sessions.existsById(token)).isFalse();
        assertThat(sessions.existsById(TokenHash.of(token))).isTrue();
        assertThat(get("/api/auth/me", token).body()).contains("\"loggedIn\":true");

        post("/api/auth/logout", "", token);
        assertThat(sessions.existsById(TokenHash.of(token))).isFalse();
        assertThat(get("/api/auth/me", token).body()).contains("\"loggedIn\":false");
    }

    private HttpResponse<String> post(String path, String json, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return client.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofString());
    }
}
