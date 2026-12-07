package db.migration;

import com.nadlanitica.auth.TokenHash;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * מעכשיו טוקנים נשמרים רק כגיבוב (ראו TokenHash). מגבבים גם את הטוקנים הקיימים, באותו חישוב בדיוק, כך שמי שכבר
 * מחובר נשאר מחובר וקישורי אימות/איפוס שכבר נשלחו ממשיכים לעבוד. מיגרציה ב-Java כדי שהחישוב יהיה זהה לקוד.
 */
public class V4__Hash_tokens extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        for (String table : List.of("user_session", "account_token")) {
            List<String> tokens = new ArrayList<>();
            try (Statement select = c.createStatement(); ResultSet rows = select.executeQuery("SELECT token FROM " + table)) {
                while (rows.next()) {
                    tokens.add(rows.getString(1));
                }
            }
            try (PreparedStatement update = c.prepareStatement("UPDATE " + table + " SET token = ? WHERE token = ?")) {
                for (String token : tokens) {
                    update.setString(1, TokenHash.of(token));
                    update.setString(2, token);
                    update.executeUpdate();
                }
            }
        }
    }
}
