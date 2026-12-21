package com.library.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {

    private static DatabaseConnection instance;
    private final Connection connection;

    private DatabaseConnection() {
        try {
            connection = openConnection();
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Unable to connect to the library database.", e);
        }
    }

    public static Connection openConnection() throws SQLException {
        String url = requireEnvironmentVariable("LIBRARY_DB_URL");
        String user = requireEnvironmentVariable("LIBRARY_DB_USER");
        String password = requireEnvironmentVariable("LIBRARY_DB_PASSWORD");

        return DriverManager.getConnection(url, user, password);
    }

    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    public Connection getConnection() {
        return connection;
    }

    private static String requireEnvironmentVariable(String name) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new DatabaseException(
                    "Missing required environment variable: " + name);
        }

        return value;
    }
}
