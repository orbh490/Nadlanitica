package com.nadlanitica.auth;

import com.nadlanitica.common.WindowCounter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

/**
 * הגבלה על כל פעולה ששולחת מייל: הרשמה, "שכחתי סיסמה" ו"שלחו שוב מייל אימות". בלי זה אפשר להפציץ תיבה של מישהו
 * אחר במיילים, ולמצות את מכסת השליחה היומית של הג'ימייל - משאב אחד שכל המשתמשים חולקים - כך שמשתמשים אמיתיים
 * לא יקבלו מייל אימות.
 * לפי IP: חריגה מחזירה 429 (התוקף מקבל תשובה ברורה, ומשתמש רגיל לא מגיע לזה).
 * לפי תיבת מייל: חריגה מדלגת על השליחה בשקט, עם אותה תשובה כרגיל - כדי שההגבלה לא תגלה אם הכתובת רשומה.
 */
@Component
public class EmailActionLimiter {

    private static final Duration WINDOW = Duration.ofHours(1);

    private final WindowCounter perIp;
    private final WindowCounter perMailbox;

    public EmailActionLimiter(@Value("${app.limits.email-actions.per-ip-per-hour:10}") int perIpPerHour,
            @Value("${app.limits.email-actions.per-mailbox-per-hour:3}") int perMailboxPerHour) {
        this.perIp = new WindowCounter(perIpPerHour, WINDOW);
        this.perMailbox = new WindowCounter(perMailboxPerHour, WINDOW);
    }

    public void checkIp(String ip) {
        if (!perIp.tryAcquire(ip)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "יותר מדי בקשות - נסו שוב בעוד שעה");
        }
    }

    /** true אם מותר לשלוח עכשיו עוד מייל לתיבה הזו (וסופר אותו). */
    public boolean allowMailbox(String email) {
        return perMailbox.tryAcquire(MailboxKey.of(email));
    }
}
