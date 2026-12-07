package com.nadlanitica.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * בדיקה אחת לכל מה שמתחת ל-/api/admin/ (רשום ב-WebViewConfig), במקום שכל פעולת ניהול תזכור לבדוק בעצמה:
 * נקודת ניהול חדשה מוגנת אוטומטית, גם אם מי שכתב אותה שכח. המפתח מגיע בכותרת X-Admin-Key, אף פעם לא בכתובת.
 * EndpointProtectionTest מוודא שאין נקודת גישה שלא סווגה (ציבורית / משתמש מחובר / ניהול).
 */
@Component
class AdminKeyInterceptor implements HandlerInterceptor {

    static final String HEADER = "X-Admin-Key";

    private final AdminGuard adminGuard;

    AdminKeyInterceptor(AdminGuard adminGuard) {
        this.adminGuard = adminGuard;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        adminGuard.check(request.getHeader(HEADER)); // זורק 403/429 - ובלי מפתח בכלל זה נכשל כמו מפתח שגוי
        return true;
    }
}
