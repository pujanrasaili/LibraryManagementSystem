package com.library.db;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {

    private Connection openTestConnection() throws SQLException {
        return DriverManager.getConnection(
                "jdbc:h2:mem:" + UUID.randomUUID());
    }

    @AfterEach
    void cleanUp() {
        DatabaseConnection.closeSharedConnection();
    }

    @Test
    void closesSafelyBeforeInitialization() {
        assertDoesNotThrow(
                DatabaseConnection::closeSharedConnection);
    }

    @Test
    void reusesSingletonConnection() {
        DatabaseConnection first = DatabaseConnection.getInstance(
                this::openTestConnection);

        DatabaseConnection second = DatabaseConnection.getInstance(
                this::openTestConnection);

        assertSame(first, second);
        assertSame(first.getConnection(), second.getConnection());
    }

    @Test
    void closesUnderlyingJdbcConnection() throws SQLException {
        Connection connection = DatabaseConnection.getInstance(
                this::openTestConnection).getConnection();

        assertFalse(connection.isClosed());

        DatabaseConnection.closeSharedConnection();

        assertTrue(connection.isClosed());
    }

    @Test
    void repeatedShutdownIsSafe() {
        DatabaseConnection.getInstance(this::openTestConnection);

        DatabaseConnection.closeSharedConnection();

        assertDoesNotThrow(
                DatabaseConnection::closeSharedConnection);
    }

    @Test
    void createsNewConnectionAfterShutdown() throws SQLException {
        Connection first = DatabaseConnection.getInstance(
                this::openTestConnection).getConnection();

        DatabaseConnection.closeSharedConnection();

        Connection second = DatabaseConnection.getInstance(
                this::openTestConnection).getConnection();

        assertNotSame(first, second);
        assertTrue(first.isClosed());
        assertFalse(second.isClosed());
    }

    @Test
    void failedInitializationAllowsRetry() {
        assertThrows(DatabaseException.class, () ->
                DatabaseConnection.getInstance(() -> {
                    throw new SQLException("Simulated failure");
                }));

        assertDoesNotThrow(() ->
                DatabaseConnection.getInstance(
                        this::openTestConnection));
    }
}
