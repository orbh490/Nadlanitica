package com.nadlanitica.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * טוקנים (התחברות, אימות מייל, איפוס סיסמה) נשמרים במסד רק כגיבוב SHA-256, כמו סיסמאות: מי שמשיג העתק של המסד
 * לא יכול להשתמש בהם כדי להיכנס לחשבון. הטוקן עצמו קיים רק אצל המשתמש (בדפדפן או בקישור במייל).
 * SHA-256 ולא BCrypt: הטוקן הוא 256 ביט אקראיים, אין מה לנחש, וצריך חיפוש מהיר לפי מפתח בכל בקשה.
 */
public final class TokenHash {

    private TokenHash() {
    }

    public static String of(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest); // 64 תווים - בדיוק רוחב העמודה
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 חייב להיות זמין בכל JVM", e);
        }
    }
}
