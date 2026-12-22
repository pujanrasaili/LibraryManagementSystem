package com.library.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {

    private static DatabaseConnection instance;
    private final Connection connection;

    @FunctionalInterface
    interface ConnectionFactory {
        Connection open() throws SQLException;
    }

    private DatabaseConnection(Connection connection) {
        this.connection = connection;
    }

    public static Connection openConnection() throws SQLException {
        String url = requireEnvironmentVariable("LIBRARY_DB_URL");
        String user = requireEnvironmentVariable("LIBRARY_DB_USER");
        String password = requireEnvironmentVariable("LIBRARY_DB_PASSWORD");

        return DriverManager.getConnection(url, user, password);
    }

    public static DatabaseConnection getInstance() {
        return getInstance(DatabaseConnection::openConnection);
    }

    static synchronized DatabaseConnection getInstance(
            ConnectionFactory factory) {

        if (instance == null) {
            try {
                instance = new DatabaseConnection(factory.open());
            } catch (SQLException e) {
                throw new DatabaseException(
                        "Unable to connect to the library database.", e);
            }
        }

        return instance;
    }

    public Connection getConnection() {
        return connection;
    }

    public static synchronized void closeSharedConnection() {
        if (instance == null) {
            return;
        }

        try {
            instance.connection.close();
            instance = null;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Unable to close the library database connection.", e);
        }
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
