package com.library.dao;

import com.library.db.DatabaseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.*;

class DaoReadFailureTest {

    private BookDAO books;
    private MemberDAO members;
    private TransactionDAO transactions;

    @BeforeEach
    void setup() throws SQLException {
        Connection connection =
                DriverManager.getConnection("jdbc:h2:mem:read_failure");

        connection.close();

        books = new BookDAO(connection);
        members = new MemberDAO(connection);
        transactions = new TransactionDAO(
                connection, () -> connection, Clock.systemUTC());
    }

    @Test
    void bookListingFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> books.getAllBooks());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void bookSearchFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> books.searchBooks("Java", "All"));
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void bookLookupFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> books.getBookById(1));
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void bookCountFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> books.getTotalBooks());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void memberListingFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> members.getAllMembers());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void memberSearchFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> members.searchMembers("Test"));
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void memberLookupFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> members.getMemberById(1));
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void memberCountFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> members.getTotalMembers());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void activeTransactionsFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> transactions.getActiveTransactions());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void overdueTransactionsFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> transactions.getOverdueTransactions());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void memberHistoryFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> transactions.getMemberHistory(1));
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void unpaidFinesFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> transactions.getUnpaidFines());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void activeCountFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> transactions.getActiveBorrowingsCount());
        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void overdueCountFailsExplicitly() {
        DatabaseException error = assertThrows(
                DatabaseException.class, () -> transactions.getOverdueCount());
        assertInstanceOf(SQLException.class, error.getCause());
    }

}
