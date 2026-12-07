package com.nadlanitica.auth;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** הגבלה על פעולות ששולחות מייל: לפי IP (שגיאה ברורה) ולפי תיבה (דילוג שקט, כולל כינויים של אותה תיבה). */
class EmailActionLimitTest {

    private final EmailActionLimiter limiter = new EmailActionLimiter(3, 2);

    @Test
    void tooManyRequestsFromOneAddressAreRejected() {
        for (int i = 0; i < 3; i++) {
            limiter.checkIp("1.2.3.4");
        }
        assertThatThrownBy(() -> limiter.checkIp("1.2.3.4")).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("יותר מדי בקשות");
        limiter.checkIp("5.6.7.8"); // כתובת אחרת לא מושפעת
    }

    @Test
    void aMailboxGetsAFewMailsAnHourEvenThroughAliases() {
        assertThat(limiter.allowMailbox("dana.levi@gmail.com")).isTrue();
        assertThat(limiter.allowMailbox("danalevi+x@gmail.com")).isTrue();
        assertThat(limiter.allowMailbox("DanaLevi@googlemail.com")).isFalse();
        assertThat(limiter.allowMailbox("someone.else@gmail.com")).isTrue();
    }
}
