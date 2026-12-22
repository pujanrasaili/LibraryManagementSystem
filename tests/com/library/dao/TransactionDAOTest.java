package com.library.dao;

import org.junit.jupiter.api.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class TransactionDAOTest {

    private Connection connection;
    private TransactionDAO dao;

    private static final LocalDate TODAY =
            LocalDate.of(2026, 1, 15);

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:h2:mem:library_"
                + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;LOCK_TIMEOUT=5000";

        connection = DriverManager.getConnection(url, "sa", "");

        String schema = Files.readString(
                Path.of("database/schema.sql"))
                .replace(
                    " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci",
                    "");

        try (Statement statement = connection.createStatement()) {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }

            statement.executeUpdate(
                    "INSERT INTO books "
                    + "(book_id, title, total_copies, available_copies) "
                    + "VALUES (1, 'Test Book', 2, 2)");

            statement.executeUpdate(
                    "INSERT INTO members "
                    + "(member_id, name, member_type) "
                    + "VALUES (1, 'Test Member', 'Student')");
        }

        Clock clock = Clock.fixed(
                TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(),
                ZoneOffset.UTC);

        dao = new TransactionDAO(
                connection,
                () -> DriverManager.getConnection(url, "sa", ""),
                clock);
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private int number(String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

    private String text(String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    private int stock() throws SQLException {
        return number(
                "SELECT available_copies FROM books WHERE book_id=1");
    }

    private int transactionCount() throws SQLException {
        return number("SELECT COUNT(*) FROM transactions");
    }

    private int fineCount() throws SQLException {
        return number("SELECT COUNT(*) FROM fines");
    }

    private void seedBorrowed(LocalDate dueDate) throws SQLException {
        execute("UPDATE books SET available_copies=1 WHERE book_id=1");

        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO transactions "
                + "(transaction_id, book_id, member_id, "
                + "borrow_date, due_date, status) "
                + "VALUES (10, 1, 1, ?, ?, 'BORROWED')")) {

            ps.setDate(1, Date.valueOf(dueDate.minusDays(14)));
            ps.setDate(2, Date.valueOf(dueDate));
            ps.executeUpdate();
        }
    }

    @Test
    void successfulBorrowingUpdatesStockAndRecord()
            throws SQLException {

        assertTrue(dao.issueBook(1, 1));
        assertEquals(1, stock());
        assertEquals(1, transactionCount());

        assertEquals("BORROWED",
                text("SELECT status FROM transactions"));

        assertEquals("2026-01-29",
                text("SELECT due_date FROM transactions"));
    }

    @Test
    void rejectsUnknownMember() throws SQLException {
        assertFalse(dao.issueBook(1, 999));
        assertEquals(2, stock());
        assertEquals(0, transactionCount());
    }

    @Test
    void rejectsUnavailableBook() throws SQLException {
        execute("UPDATE books SET available_copies=0");

        assertFalse(dao.issueBook(1, 1));
        assertEquals(0, stock());
        assertEquals(0, transactionCount());
    }

    @Test
    void rejectsUnknownBook() throws SQLException {
        assertFalse(dao.issueBook(999, 1));
        assertEquals(2, stock());
        assertEquals(0, transactionCount());
    }

    @Test
    void borrowingFailureRollsBackStock() throws SQLException {
        execute("ALTER TABLE transactions ADD CONSTRAINT "
                + "reject_borrowing CHECK (status <> 'BORROWED')");

        assertFalse(dao.issueBook(1, 1));
        assertEquals(2, stock());
        assertEquals(0, transactionCount());
    }

    @Test
    void earlyReturnRestoresStockWithoutFine()
            throws SQLException {

        seedBorrowed(TODAY.plusDays(3));

        assertEquals(0.0, dao.returnBook(10), 0.001);
        assertEquals(2, stock());
        assertEquals(0, fineCount());

        assertEquals("RETURNED",
                text("SELECT status FROM transactions"));
    }

    @Test
    void overdueReturnCreatesCorrectFine()
            throws SQLException {

        seedBorrowed(TODAY.minusDays(3));

        assertEquals(15.0, dao.returnBook(10), 0.001);
        assertEquals(2, stock());
        assertEquals(1, fineCount());
        assertEquals(15, number("SELECT amount FROM fines"));
    }

    @Test
    void duplicateReturnCannotIncreaseStockOrFines()
            throws SQLException {

        seedBorrowed(TODAY.minusDays(3));

        assertEquals(15.0, dao.returnBook(10), 0.001);
        assertEquals(-1.0, dao.returnBook(10), 0.001);
        assertEquals(2, stock());
        assertEquals(1, fineCount());
    }

    @Test
    void rejectsUnknownTransaction() throws SQLException {
        assertEquals(-1.0, dao.returnBook(999), 0.001);
        assertEquals(2, stock());
        assertEquals(0, fineCount());
    }

    @Test
    void invalidStockRollsBackReturn() throws SQLException {
        seedBorrowed(TODAY);
        execute("UPDATE books SET available_copies=2");

        assertEquals(-1.0, dao.returnBook(10), 0.001);
        assertEquals(2, stock());

        assertEquals("BORROWED",
                text("SELECT status FROM transactions"));
    }

    @Test
    void failedFineInsertRollsBackEntireReturn()
            throws SQLException {

        seedBorrowed(TODAY.minusDays(3));

        execute("ALTER TABLE fines ADD CONSTRAINT "
                + "reject_positive_fines CHECK (amount <= 0)");

        assertEquals(-1.0, dao.returnBook(10), 0.001);
        assertEquals(1, stock());
        assertEquals(0, fineCount());

        assertEquals("BORROWED",
                text("SELECT status FROM transactions"));

        assertNull(text("SELECT return_date FROM transactions"));
    }

    @Test
    void concurrentBorrowingCannotOversellLastCopy()
            throws Exception {

        execute("UPDATE books SET available_copies=1");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Callable<Boolean> borrow = () -> {
                start.await();
                return dao.issueBook(1, 1);
            };

            Future<Boolean> first = executor.submit(borrow);
            Future<Boolean> second = executor.submit(borrow);

            start.countDown();

            boolean a = first.get(10, TimeUnit.SECONDS);
            boolean b = second.get(10, TimeUnit.SECONDS);

            assertNotEquals(a, b);
            assertEquals(0, stock());
            assertEquals(1, transactionCount());

        } finally {
            executor.shutdownNow();
        }
    }
}
