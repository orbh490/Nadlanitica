package com.nadlanitica.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * מונה פשוט "עד max פעולות לכל מפתח בחלון זמן" - בסיס להגבלות קצב (לפי IP, לפי תיבת מייל וכו').
 * בזיכרון של השרת (מופע יחיד, כמו שאר המגבלות באתר). חלונות שפג תוקפם נמחקים מדי פעם כדי שהמפה לא תגדל בלי סוף.
 */
public final class WindowCounter {

    private record Window(Instant start, int count) {
    }

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int max;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public WindowCounter(int max, Duration window) {
        this(max, window, Clock.systemUTC());
    }

    WindowCounter(int max, Duration window, Clock clock) {
        this.max = max;
        this.window = window;
        this.clock = clock;
    }

    /** סופר פעולה אחת למפתח; false אם המפתח כבר עבר את המכסה בחלון הנוכחי. */
    public boolean tryAcquire(String key) {
        Instant now = clock.instant();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(w -> expired(w, now));
        }
        Window w = windows.compute(key == null ? "" : key, (k, old) ->
                old == null || expired(old, now) ? new Window(now, 1) : new Window(old.start(), old.count() + 1));
        return w.count() <= max;
    }

    private boolean expired(Window w, Instant now) {
        return !now.isBefore(w.start().plus(window));
    }
}
