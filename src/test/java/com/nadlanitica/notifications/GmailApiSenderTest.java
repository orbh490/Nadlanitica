package com.nadlanitica.notifications;

import com.sun.net.httpserver.HttpServer;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** שליחה דרך Gmail API מול שרת מדומה של Google: הרשאה, שליחת ההודעה כ-raw, וחידוש הרשאה אחרי 401. */
class GmailApiSenderTest {

    private final HttpServer google;
    private final AtomicInteger tokenCalls = new AtomicInteger();
    private final List<String> sentBodies = new ArrayList<>();
    private final List<String> sentAuth = new ArrayList<>();
    private volatile int rejectSendsLeft;
    private volatile int tokenStatus = 200;

    GmailApiSenderTest() throws IOException {
        google = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        google.createContext("/token", ex -> {
            String form = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(form).contains("grant_type=refresh_token").contains("refresh_token=r-1").contains("client_id=c-1");
            int n = tokenCalls.incrementAndGet();
            byte[] body = (tokenStatus == 200
                    ? "{\"access_token\": \"a-" + n + "\", \"expires_in\": 3599, \"token_type\": \"Bearer\"}"
                    : "{\"error\": \"invalid_grant\"}").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(tokenStatus, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        google.createContext("/send", ex -> {
            sentAuth.add(ex.getRequestHeaders().getFirst("Authorization"));
            sentBodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int status = rejectSendsLeft-- > 0 ? 401 : 200;
            byte[] body = "{\"id\": \"m1\"}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        google.start();
    }

    @AfterEach
    void stop() {
        google.stop(0);
    }

    private GmailApiSender sender() {
        String base = "http://127.0.0.1:" + google.getAddress().getPort();
        return new GmailApiSender("c-1", "s-1", "r-1", URI.create(base + "/token"), URI.create(base + "/send"));
    }

    private static MimeMessage message() throws Exception {
        MimeMessage m = new MimeMessage(Session.getInstance(new Properties()));
        m.setFrom(new InternetAddress("nadlanitica@gmail.com", "נדלניטיקה", "UTF-8"));
        m.setRecipients(MimeMessage.RecipientType.TO, "someone@example.com");
        m.setSubject("[נדלניטיקה] בדיקת מייל", "UTF-8");
        m.setText("שלום", "UTF-8");
        return m;
    }

    private static String decodedRaw(String json) {
        Matcher raw = Pattern.compile("\"raw\":\"([^\"]+)\"").matcher(json);
        assertThat(raw.find()).isTrue();
        return new String(Base64.getUrlDecoder().decode(raw.group(1)), StandardCharsets.UTF_8);
    }

    @Test
    void sendsTheMimeMessageWithABearerToken() throws Exception {
        GmailApiSender sender = sender();
        sender.send(message());
        sender.send(message());

        assertThat(tokenCalls.get()).isEqualTo(1); // ההרשאה נשמרת בין שליחות
        assertThat(sentAuth).containsOnly("Bearer a-1");
        String mime = decodedRaw(sentBodies.get(0));
        assertThat(mime).contains("To: someone@example.com").contains("From: =?UTF-8?");
    }

    @Test
    void rejectedTokenIsRefreshedOnce() throws Exception {
        rejectSendsLeft = 1;
        sender().send(message());

        assertThat(tokenCalls.get()).isEqualTo(2);
        assertThat(sentAuth).containsExactly("Bearer a-1", "Bearer a-2");
    }

    @Test
    void revokedRefreshTokenFailsWithAClearError() {
        tokenStatus = 400;
        assertThatThrownBy(() -> sender().send(message()))
                .isInstanceOf(IOException.class).hasMessageContaining("invalid_grant");
    }

    @Test
    void disabledWithoutAllThreeSettings() {
        assertThat(new GmailApiSender("c", "s", "", URI.create("http://x"), URI.create("http://x")).enabled()).isFalse();
        assertThat(sender().enabled()).isTrue();
    }
}
