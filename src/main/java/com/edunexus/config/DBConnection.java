package com.edunexus.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Creates JDBC connections. Always use it inside try-with-resources. */
public final class DBConnection {
    private DBConnection() { }

    public static Connection getConnection() throws SQLException {
        String url = AppConfig.get("db.url",
                "jdbc:sqlite:./data/edunexus.db");
        Connection connection = DriverManager.getConnection(url);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            return connection;
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    /** Returns null when the connection works, otherwise the error message. */
    public static String testConnection() {
        try (Connection c = getConnection()) {
            return null;
        } catch (SQLException e) {
            return e.getMessage();
        }
    }
}
