package com.nadlanitica;

import com.nadlanitica.auth.AppUser;
import com.nadlanitica.auth.AppUserRepository;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * הרשאה מינימלית למסד, כמו באתר החי: Flyway רץ עם הבעלים, והאפליקציה עם משתמש שיכול רק לקרוא ולכתוב שורות.
 * בודק שהאפליקציה עולה ועובדת כך (כולל אימות המבנה של Hibernate), ושהמשתמש שלה לא יכול למחוק טבלה.
 * ההרשאות כאן הן בדיוק פקודות ה-SQL שב-docs/DEPLOY.md.
 */
@SpringBootTest
class RestrictedDbRoleTest {

    private static final EmbeddedPostgres POSTGRES = start();

    private static EmbeddedPostgres start() {
        try {
            EmbeddedPostgres pg = EmbeddedPostgres.start();
            try (Connection c = pg.getPostgresDatabase().getConnection(); Statement st = c.createStatement()) {
                st.execute("CREATE ROLE nadlanitica_app LOGIN");
                // בגרסאות לפני 15 כל משתמש יכול ליצור טבלאות ב-public; ב-Neon (18) זה כבר חסום, וכאן חוסמים במפורש
                st.execute("REVOKE CREATE ON SCHEMA public FROM PUBLIC");
                st.execute("GRANT USAGE ON SCHEMA public TO nadlanitica_app");
                st.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO nadlanitica_app");
                st.execute("ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public "
                        + "GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO nadlanitica_app");
            }
            return pg;
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("לא הצלחנו להפעיל PostgreSQL מקומי לטסט", e);
        }
    }

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        // בלי user בתוך הכתובת (getJdbcUrl מוסיף אותו) - אחרת הוא גובר על המשתמש שמוגדר כאן
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://localhost:" + POSTGRES.getPort() + "/postgres");
        registry.add("spring.datasource.username", () -> "nadlanitica_app");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.flyway.user", () -> "postgres");
        registry.add("spring.flyway.password", () -> "");
    }

    @AfterAll
    static void stop() throws IOException {
        POSTGRES.close();
    }

    @Autowired
    AppUserRepository users;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void appRunsWithReadWriteOnlyAndCannotDropTables() {
        assertThat(jdbc.queryForObject("SELECT current_user", String.class)).isEqualTo("nadlanitica_app");
        users.save(new AppUser("role-user", "role.user@example.com", "hash"));
        assertThat(users.findById("role-user")).isPresent();

        assertThatThrownBy(() -> jdbc.execute("DROP TABLE mortgage_lead")).rootCause().hasMessageContaining("must be owner");
        assertThatThrownBy(() -> jdbc.execute("CREATE TABLE intruder (id int)")).rootCause().hasMessageContaining("permission denied");
    }
}
