package com.library.dao;

import com.library.model.Transaction;
import com.library.model.Fine;
import com.library.db.DatabaseConnection;

import java.sql.*;
import java.time.Clock;
import java.time.LocalDate;
import com.library.db.DatabaseException;
import com.library.model.LoanPolicy;
import java.util.ArrayList;
import java.util.List;

public class TransactionDAO {
    private final Connection conn;
    private final ConnectionFactory transactionConnections;
    private final Clock clock;

    @FunctionalInterface
    interface ConnectionFactory {
        Connection open() throws SQLException;
    }

    @FunctionalInterface
    private interface TransactionWork<T> {
        T run(Connection connection) throws SQLException;
    }

    public TransactionDAO() {
        this(
                DatabaseConnection.getInstance().getConnection(),
                DatabaseConnection::openConnection,
                Clock.systemDefaultZone()
        );
    }

    TransactionDAO(
            Connection connection,
            ConnectionFactory transactionConnections,
            Clock clock) {

        this.conn = connection;
        this.transactionConnections = transactionConnections;
        this.clock = clock;
    }

    private <T> T executeTransaction(
            T failure, TransactionWork<T> work) {

        try (Connection tx = transactionConnections.open()) {
            tx.setAutoCommit(false);

            try {
                T result = work.run(tx);
                tx.commit();
                return result;

            } catch (SQLException | RuntimeException e) {
                try {
                    tx.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }

        } catch (SQLException | DatabaseException e) {
            System.err.println(
                    "Library transaction failed: " + e.getMessage());
            return failure;
        }
    }

    public boolean issueBook(int bookId, int memberId) {
        return executeTransaction(false, tx -> {
            String memberType;

            try (PreparedStatement ps = tx.prepareStatement(
                    "SELECT member_type FROM members WHERE member_id=?")) {

                ps.setInt(1, memberId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return false;
                    memberType = rs.getString("member_type");
                    if (memberType == null) return false;
                }
            }

            try (PreparedStatement ps = tx.prepareStatement(
                    "UPDATE books SET available_copies=available_copies-1 "
                    + "WHERE book_id=? AND available_copies>0 "
                    + "AND available_copies<=total_copies")) {

                ps.setInt(1, bookId);

                if (ps.executeUpdate() != 1) return false;
            }

            LocalDate borrowDate = LocalDate.now(clock);
            LocalDate dueDate = borrowDate.plusDays(
                    LoanPolicy.loanDays(memberType));

            try (PreparedStatement ps = tx.prepareStatement(
                    "INSERT INTO transactions "
                    + "(book_id, member_id, borrow_date, due_date, status) "
                    + "VALUES (?, ?, ?, ?, ?)")) {

                ps.setInt(1, bookId);
                ps.setInt(2, memberId);
                ps.setDate(3, Date.valueOf(borrowDate));
                ps.setDate(4, Date.valueOf(dueDate));
                ps.setString(5, "BORROWED");

                if (ps.executeUpdate() != 1) {
                    throw new SQLException(
                            "Borrowing record could not be created.");
                }
            }

            return true;
        });
    }

    public double returnBook(int transactionId) {
        return executeTransaction(-1.0, tx -> {
            LocalDate returnDate = LocalDate.now(clock);

            try (PreparedStatement ps = tx.prepareStatement(
                    "UPDATE transactions "
                    + "SET return_date=?, status='RETURNED' "
                    + "WHERE transaction_id=? AND status='BORROWED'")) {

                ps.setDate(1, Date.valueOf(returnDate));
                ps.setInt(2, transactionId);

                if (ps.executeUpdate() != 1) return -1.0;
            }

            int bookId;
            LocalDate dueDate;
            String memberType;

            try (PreparedStatement ps = tx.prepareStatement(
                    "SELECT t.book_id, t.due_date, m.member_type "
                    + "FROM transactions t JOIN members m "
                    + "ON t.member_id=m.member_id "
                    + "WHERE t.transaction_id=?")) {

                ps.setInt(1, transactionId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException(
                                "Missing borrowing details.");
                    }

                    bookId = rs.getInt("book_id");
                    Date date = rs.getDate("due_date");
                    memberType = rs.getString("member_type");

                    if (date == null || memberType == null) {
                        throw new SQLException(
                                "Invalid borrowing details.");
                    }

                    dueDate = date.toLocalDate();
                }
            }

            try (PreparedStatement ps = tx.prepareStatement(
                    "UPDATE books SET available_copies=available_copies+1 "
                    + "WHERE book_id=? AND available_copies>=0 "
                    + "AND available_copies<total_copies")) {

                ps.setInt(1, bookId);

                if (ps.executeUpdate() != 1) {
                    throw new SQLException(
                            "Unable to restore available stock.");
                }
            }

            double fine = LoanPolicy.calculateFine(
                    memberType, dueDate, returnDate);

            if (fine > 0) {
                try (PreparedStatement ps = tx.prepareStatement(
                        "INSERT INTO fines "
                        + "(transaction_id, amount, paid) "
                        + "VALUES (?, ?, ?)")) {

                    ps.setInt(1, transactionId);
                    ps.setDouble(2, fine);
                    ps.setString(3, "false");

                    if (ps.executeUpdate() != 1) {
                        throw new SQLException(
                                "Unable to create overdue fine.");
                    }
                }
            }

            return fine;
        });
    }

    public List<Transaction> getActiveTransactions() {
        List<Transaction> list = new ArrayList<>();
        try {
            String sql =
                    "SELECT t.*, b.title, m.name FROM transactions t " +
                            "JOIN books b ON t.book_id = b.book_id " +
                            "JOIN members m ON t.member_id = m.member_id " +
                            "WHERE t.status = 'BORROWED' " +
                            "ORDER BY t.due_date ASC";
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(new Transaction(
                            rs.getInt("transaction_id"),
                            rs.getInt("book_id"),
                            rs.getInt("member_id"),
                            rs.getString("title"),
                            rs.getString("name"),
                            rs.getDate("borrow_date").toLocalDate(),
                            rs.getDate("due_date").toLocalDate(),
                            null,
                            rs.getString("status")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to load borrowings.", e);
        }
        return list;
    }

    public List<Transaction> getOverdueTransactions() {
        List<Transaction> list = new ArrayList<>();
        try {
            String sql =
                    "SELECT t.*, b.title, m.name FROM transactions t " +
                            "JOIN books b ON t.book_id = b.book_id " +
                            "JOIN members m ON t.member_id = m.member_id " +
                            "WHERE t.status = 'BORROWED' AND t.due_date < CURDATE() " +
                            "ORDER BY t.due_date ASC";
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(new Transaction(
                            rs.getInt("transaction_id"),
                            rs.getInt("book_id"),
                            rs.getInt("member_id"),
                            rs.getString("title"),
                            rs.getString("name"),
                            rs.getDate("borrow_date").toLocalDate(),
                            rs.getDate("due_date").toLocalDate(),
                            null,
                            rs.getString("status")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to load overdue books.", e);
        }
        return list;
    }

    public List<Transaction> getMemberHistory(int memberId) {
        List<Transaction> list = new ArrayList<>();
        try {
            String sql =
                    "SELECT t.*, b.title, m.name FROM transactions t " +
                            "JOIN books b ON t.book_id = b.book_id " +
                            "JOIN members m ON t.member_id = m.member_id " +
                            "WHERE t.member_id=? ORDER BY t.borrow_date DESC";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, memberId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Transaction(
                                rs.getInt("transaction_id"),
                                rs.getInt("book_id"),
                                rs.getInt("member_id"),
                                rs.getString("title"),
                                rs.getString("name"),
                                rs.getDate("borrow_date").toLocalDate(),
                                rs.getDate("due_date").toLocalDate(),
                                rs.getDate("return_date") != null ?
                                        rs.getDate("return_date").toLocalDate() : null,
                                rs.getString("status")
                        ));
                    }
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to load member history.", e);
        }
        return list;
    }

    public List<Fine> getUnpaidFines() {
        List<Fine> list = new ArrayList<>();
        try {
            String sql =
                    "SELECT f.*, m.name, b.title FROM fines f " +
                            "JOIN transactions t ON f.transaction_id = t.transaction_id " +
                            "JOIN members m ON t.member_id = m.member_id " +
                            "JOIN books b ON t.book_id = b.book_id " +
                            "WHERE f.paid = 'false'";
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(new Fine(
                            rs.getInt("fine_id"),
                            rs.getInt("transaction_id"),
                            rs.getString("name"),
                            rs.getString("title"),
                            rs.getDouble("amount"),
                            rs.getString("paid")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to load fines.", e);
        }
        return list;
    }

    public void markFinePaid(int fineId) {
        try {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE fines SET paid='true' WHERE fine_id=? AND paid='false'")) {
                ps.setInt(1, fineId);
                if (ps.executeUpdate() != 1) {
                    throw new DatabaseException("Fine not found or already paid.");
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to mark fine as paid.", e);
        }
    }

    public int getActiveBorrowingsCount() {
        try {
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery(
                    "SELECT COUNT(*) FROM transactions WHERE status='BORROWED'")) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to load borrowing statistics.", e);
        }
        return 0;
    }

    public int getOverdueCount() {
        try {
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery(
                    "SELECT COUNT(*) FROM transactions WHERE status='BORROWED' AND due_date < CURDATE()")) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to load borrowing statistics.", e);
        }
        return 0;
    }
}