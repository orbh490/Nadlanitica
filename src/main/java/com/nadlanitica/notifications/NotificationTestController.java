package com.nadlanitica.notifications;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * בקר לבדיקה ידנית בלבד - לוודא שהגדרות המייל תקינות בלי לחכות להרצה המתוזמנת היומית.
 * מוגן במפתח הניהול כמו כל מה שמתחת ל-/api/admin/ (AdminKeyInterceptor) - בלי בדיקה כאן.
 */
@RestController
public class NotificationTestController {

    private final NotificationEmailService emailService;
    private final RegulatoryFreshnessWatchdog watchdog;

    public NotificationTestController(NotificationEmailService emailService, RegulatoryFreshnessWatchdog watchdog) {
        this.emailService = emailService;
        this.watchdog = watchdog;
    }

    @PostMapping("/api/admin/test-email")
    String testEmail() {
        emailService.sendAlert("בדיקת מייל", "אם קיבלת את המייל הזה, הגדרות המייל תקינות.");
        return "נשלח (בדוק את התיבה שלך תוך דקה, ואת הלוג אם לא הגיע)";
    }

    @PostMapping("/api/admin/run-freshness-check")
    String runFreshnessCheck() {
        watchdog.runNow();
        return "הבדיקה רצה - מייל יישלח רק אם נמצא משהו שדורש תשומת לב";
    }
}
