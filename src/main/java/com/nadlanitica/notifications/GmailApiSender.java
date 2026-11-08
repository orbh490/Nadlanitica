package com.nadlanitica.notifications;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * שליחת מייל דרך Gmail API (HTTPS, פורט 443) במקום SMTP. השרת החינמי של Render חוסם יציאה בפורטים של SMTP
 * (25, 465, 587), אז שם זו הדרך היחידה לשלוח מתיבת הג'ימייל של הפרויקט. אותה הודעת MIME בדיוק נבנית כמו קודם,
 * ורק המסירה עוברת ל-Google.
 * ההרשאה: refresh token של החשבון עם ההרשאה gmail.send בלבד (לא קריאת דואר). ממנו מקבלים access token קצר מועד,
 * ששמור בזיכרון עד שעומד לפוג. ההגדרה ב-docs/DEPLOY.md, והערכים רק במשתני הסביבה (GMAIL_*).
 */
@Component
public class GmailApiSender {

    private static final Pattern ACCESS_TOKEN = Pattern.compile("\"access_token\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern EXPIRES_IN = Pattern.compile("\"expires_in\"\\s*:\\s*(\\d+)");
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    private final String clientId;
    private final String clientSecret;
    private final String refreshToken;
    private final URI tokenUri;
    private final URI sendUri;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    private String accessToken;
    private Instant accessTokenExpiresAt = Instant.EPOCH;

    @Autowired
    public GmailApiSender(@Value("${app.mail.gmail.client-id:}") String clientId,
            @Value("${app.mail.gmail.client-secret:}") String clientSecret,
            @Value("${app.mail.gmail.refresh-token:}") String refreshToken) {
        this(clientId, clientSecret, refreshToken, URI.create("https://oauth2.googleapis.com/token"),
                URI.create("https://gmail.googleapis.com/gmail/v1/users/me/messages/send"));
    }

    GmailApiSender(String clientId, String clientSecret, String refreshToken, URI tokenUri, URI sendUri) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.refreshToken = refreshToken;
        this.tokenUri = tokenUri;
        this.sendUri = sendUri;
    }

    /** פעיל רק כשכל שלושת הערכים הוגדרו; אחרת השליחה נשארת ב-SMTP (פיתוח מקומי, בדיקות). */
    public boolean enabled() {
        return !clientId.isBlank() && !clientSecret.isBlank() && !refreshToken.isBlank();
    }

    public void send(MimeMessage message) throws IOException, MessagingException {
        message.saveChanges();
        ByteArrayOutputStream mime = new ByteArrayOutputStream();
        message.writeTo(mime);
        String body = "{\"raw\":\"" + Base64.getUrlEncoder().encodeToString(mime.toByteArray()) + "\"}";

        HttpResponse<String> res = post(body, token(false));
        if (res.statusCode() == 401) {
            res = post(body, token(true)); // הטוקן בוטל או פג מוקדם מהצפוי - מבקשים חדש פעם אחת
        }
        if (res.statusCode() / 100 != 2) {
            throw new IOException("Gmail API החזיר " + res.statusCode() + ": " + shorten(res.body()));
        }
    }

    private HttpResponse<String> post(String json, String bearer) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(sendUri).timeout(TIMEOUT)
                .header("Authorization", "Bearer " + bearer)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return call(request);
    }

    private synchronized String token(boolean forceRefresh) throws IOException {
        if (!forceRefresh && accessToken != null && Instant.now().isBefore(accessTokenExpiresAt)) {
            return accessToken;
        }
        String form = "client_id=" + enc(clientId) + "&client_secret=" + enc(clientSecret)
                + "&refresh_token=" + enc(refreshToken) + "&grant_type=refresh_token";
        HttpRequest request = HttpRequest.newBuilder(tokenUri).timeout(TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        HttpResponse<String> res = call(request);
        Matcher token = ACCESS_TOKEN.matcher(res.body());
        if (res.statusCode() != 200 || !token.find()) {
            // בדרך כלל: refresh token שבוטל, או אפליקציה שנשארה במצב "Testing" (שם הוא פג אחרי 7 ימים)
            throw new IOException("קבלת הרשאה מ-Google נכשלה (" + res.statusCode() + "): " + shorten(res.body()));
        }
        Matcher expires = EXPIRES_IN.matcher(res.body());
        long seconds = expires.find() ? Long.parseLong(expires.group(1)) : 3600;
        accessToken = token.group(1);
        accessTokenExpiresAt = Instant.now().plusSeconds(Math.max(60, seconds - 60));
        return accessToken;
    }

    private HttpResponse<String> call(HttpRequest request) throws IOException {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("השליחה הופסקה", e);
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String shorten(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}
