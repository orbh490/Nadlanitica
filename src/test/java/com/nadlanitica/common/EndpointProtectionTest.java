package com.nadlanitica.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * בדיקה מלאה של כל נקודת גישה (Complete Mediation): כל נקודה חייבת להיות מסווגת במפורש -
 * ניהול (מתחת ל-/api/admin/, נבדקת ב-AdminKeyInterceptor), של משתמש מחובר (מקבלת את כותרת Authorization ובודקת
 * אותה), או ציבורית ורשומה כאן ברשימה. נקודה חדשה שלא סווגה מפילה את הבדיקה - כך אי אפשר להוסיף בטעות נקודה
 * פתוחה בלי שמישהו יחליט שהיא צריכה להיות פתוחה.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EndpointProtectionTest {

    /** נקודות ציבוריות במכוון: מחשבונים, נתונים ציבוריים, וזרימות ההרשמה/התחברות עצמן. */
    private static final Set<String> PUBLIC = Set.of(
            "GET /api/health", "GET /robots.txt", "GET /sitemap.xml",
            "POST /api/auth/register", "POST /api/auth/login", "GET /api/auth/verify", "POST /api/auth/verify-confirm",
            "POST /api/auth/resend-verification", "POST /api/auth/forgot-password", "POST /api/auth/reset-password",
            "POST /api/leads",
            "GET /api/land-tenders/self-build", "GET /api/land-tenders/city-results", "GET /api/land-tenders/{id}",
            "GET /api/land-tenders/{id}/booklet", "GET /api/land-tenders/{id}/discounts",
            "GET /api/land-tenders/{id}/discount-suggestion", "POST /api/self-build/calculate",
            "POST /api/lottery/eligibility-score", "GET /api/lottery/live-status", "GET /api/lottery/projects",
            "GET /api/lottery/odds", "GET /api/lottery/city-comparison",
            "POST /api/equity/calculate", "POST /api/mortgage/monthly-payment", "POST /api/mortgage/rate-stress-test",
            "GET /api/mortgage/amortization-schedule", "POST /api/mortgage/track-mix",
            "POST /api/costs/waiting-period-projection");

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    private static boolean readsAuthorization(HandlerMethod handler) {
        for (MethodParameter p : handler.getMethodParameters()) {
            RequestHeader h = p.getParameterAnnotation(RequestHeader.class);
            if (h != null && ("Authorization".equalsIgnoreCase(h.value()) || "Authorization".equalsIgnoreCase(h.name()))) {
                return true;
            }
        }
        return false;
    }

    @Test
    void everyEndpointIsAdminUserOrDeliberatelyPublic() {
        List<String> unclassified = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mappings.getHandlerMethods().entrySet()) {
            for (String path : e.getKey().getPatternValues()) {
                if (path.startsWith("/error")) {
                    continue; // דף השגיאה של Spring
                }
                for (var method : e.getKey().getMethodsCondition().getMethods()) {
                    String key = method + " " + path;
                    boolean classified = path.startsWith("/api/admin/") || readsAuthorization(e.getValue())
                            || PUBLIC.contains(key);
                    if (!classified) {
                        unclassified.add(key + " (" + e.getValue().getShortLogMessage() + ")");
                    }
                }
            }
        }
        assertThat(unclassified)
                .as("נקודת גישה חדשה חייבת להיות מתחת ל-/api/admin/, לבדוק התחברות, או להירשם כציבורית ב-PUBLIC")
                .isEmpty();
    }

    @Test
    void everyAdminEndpointRejectsRequestsWithoutTheKey() throws Exception {
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mappings.getHandlerMethods().entrySet()) {
            for (String path : e.getKey().getPatternValues()) {
                if (!path.startsWith("/api/admin/")) {
                    continue;
                }
                for (var method : e.getKey().getMethodsCondition().getMethods()) {
                    HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                            .method(method.name(), HttpRequest.BodyPublishers.noBody()).build();
                    int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    assertThat(status).as(method + " " + path).isIn(403, 429);
                }
            }
        }
    }
}
