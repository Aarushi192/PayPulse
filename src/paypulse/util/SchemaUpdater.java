package paypulse.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Adds the columns for "freeze account" and "review flag" to databases that were created before
 * these features existed. A fresh schema.sql already has them, so then nothing happens.
 * Called once per run from DBConnection (the same idea as ensureSavingsTable).
 */
public final class SchemaUpdater {

    private SchemaUpdater() { }

    // { table, column, definition }
    private static final String[][] COLUMNS = {
            {"users", "frozen", "BOOLEAN NOT NULL DEFAULT FALSE"},
            {"users", "frozen_reason", "VARCHAR(255) NOT NULL DEFAULT ''"},
            {"fraud_flags", "review_status", "VARCHAR(20) NOT NULL DEFAULT 'PENDING'"},
            {"fraud_flags", "review_note", "VARCHAR(255) NOT NULL DEFAULT ''"},
            {"fraud_flags", "reviewed_at", "DATETIME NULL"}
    };

    /** Adds every missing column on the given connection. Throws SQLException if a table is missing. */
    public static void ensureColumns(Connection con) throws SQLException {
        for (String[] c : COLUMNS) {
            if (!columnExists(con, c[0], c[1])) {
                try (Statement st = con.createStatement()) {
                    st.execute("ALTER TABLE " + c[0] + " ADD COLUMN " + c[1] + " " + c[2]);
                }
            }
        }
    }

    private static boolean columnExists(Connection con, String table, String column) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}
