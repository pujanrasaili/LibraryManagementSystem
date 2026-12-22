package com.library.dao;

import com.library.db.DatabaseException;
import com.library.model.Book;
import com.library.model.Member;
import com.library.model.Fine;

import org.junit.jupiter.api.*;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DaoQueriesTest {

    private Connection connection;
    private BookDAO books;
    private MemberDAO members;
    private TransactionDAO transactions;

    private static final LocalDate TODAY =
            LocalDate.of(2000, 1, 1);

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:h2:mem:queries_"
                + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE";

        connection = DriverManager.getConnection(url, "sa", "");

        String schema = Files.readString(Path.of("database/schema.sql"))
                .replace(
                    " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci",
                    "");

        try (Statement statement = connection.createStatement()) {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }
        }

        books = new BookDAO(connection);
        members = new MemberDAO(connection);

        transactions = new TransactionDAO(
                connection,
                () -> DriverManager.getConnection(url, "sa", ""),
                Clock.fixed(
                    TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(),
                    ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    private Book createBook() {
        books.addBook(new Book(
                0, "9781234567890", "Java Basics",
                "Test Author", "Reference", 2, 2));

        return books.getAllBooks().get(0);
    }

    private Member createMember() {
        members.addMember(new Member(
                0, "Test Student", "student@example.com",
                "1234567890", "Student", TODAY));

        return members.getAllMembers().get(0);
    }

    @Test
    void bookCrudAndSearch() {
        Book book = createBook();

        assertEquals(1, books.getTotalBooks());

        assertEquals("Java Basics",
                books.getBookById(book.getBookId()).getTitle());

        assertEquals(1, books.searchBooks("Java", "Title").size());
        assertEquals(1, books.searchBooks("Test Author", "Author").size());
        assertEquals(1, books.searchBooks("9781234567890", "ISBN").size());
        assertEquals(1, books.searchBooks("Reference", "Category").size());

        book.setTitle("Advanced Java");
        books.updateBook(book);

        assertEquals("Advanced Java",
                books.getBookById(book.getBookId()).getTitle());

        book.setTotalCopies(1);
        books.updateBook(book);

        assertEquals(1,
                books.getBookById(book.getBookId()).getAvailableCopies());

        books.deleteBook(book.getBookId());

        assertEquals(0, books.getTotalBooks());
        assertNull(books.getBookById(book.getBookId()));
    }

    @Test
    void memberCrudAndSearch() {
        Member member = createMember();

        assertEquals(1, members.getTotalMembers());

        assertEquals("Student",
                members.getMemberById(member.getMemberId()).getMemberType());

        assertEquals(1, members.searchMembers("Test Student").size());
        assertEquals(1, members.searchMembers("student@example.com").size());
        assertEquals(1, members.searchMembers("Student").size());

        member.setName("Updated Student");
        members.updateMember(member);

        assertEquals("Updated Student",
                members.getMemberById(member.getMemberId()).getName());

        members.deleteMember(member.getMemberId());

        assertEquals(0, members.getTotalMembers());
        assertNull(members.getMemberById(member.getMemberId()));
    }

    @Test
    void emptyDatabaseQueriesReturnEmptyResults() {
        assertTrue(books.getAllBooks().isEmpty());
        assertTrue(members.getAllMembers().isEmpty());
        assertTrue(transactions.getActiveTransactions().isEmpty());
        assertTrue(transactions.getUnpaidFines().isEmpty());

        assertEquals(0, books.getTotalBooks());
        assertEquals(0, members.getTotalMembers());
        assertEquals(0, transactions.getActiveBorrowingsCount());
        assertEquals(0, transactions.getOverdueCount());

        assertNull(books.getBookById(999));
        assertNull(members.getMemberById(999));
    }

    @Test
    void transactionReportsReturnExpectedRecords() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        assertEquals(1, transactions.getActiveBorrowingsCount());
        assertEquals(1, transactions.getActiveTransactions().size());

        assertEquals(1,
                transactions.getMemberHistory(member.getMemberId()).size());

        assertEquals(1, transactions.getOverdueCount());
        assertEquals(1, transactions.getOverdueTransactions().size());
    }

    @Test
    void finePaymentUpdatesUnpaidFineList() throws SQLException {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        int transactionId = transactions.getActiveTransactions()
                .get(0).getTransactionId();

        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE transactions SET borrow_date=?, due_date=? "
                + "WHERE transaction_id=?")) {

            ps.setDate(1, Date.valueOf(TODAY.minusDays(17)));
            ps.setDate(2, Date.valueOf(TODAY.minusDays(3)));
            ps.setInt(3, transactionId);
            ps.executeUpdate();
        }

        assertEquals(15.0,
                transactions.returnBook(transactionId), 0.001);

        List<Fine> fines = transactions.getUnpaidFines();

        assertEquals(1, fines.size());

        transactions.markFinePaid(fines.get(0).getFineId());

        assertThrows(DatabaseException.class,
                () -> transactions.markFinePaid(fines.get(0).getFineId()));

        assertTrue(transactions.getUnpaidFines().isEmpty());
    }

    @Test
    void queriesCloseStatementsAndPreserveSharedConnection()
            throws SQLException {

        List<Statement> openedStatements = new ArrayList<>();

        Connection tracked = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    try {
                        Object result = method.invoke(connection, args);

                        if (result instanceof Statement statement) {
                            openedStatements.add(statement);
                        }

                        return result;

                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });

        BookDAO trackedBooks = new BookDAO(tracked);
        MemberDAO trackedMembers = new MemberDAO(tracked);

        trackedBooks.getAllBooks();
        trackedBooks.searchBooks("Java", "Title");
        trackedBooks.getTotalBooks();

        trackedMembers.getAllMembers();
        trackedMembers.searchMembers("Student");

        assertEquals(5, openedStatements.size());

        for (Statement statement : openedStatements) {
            assertTrue(statement.isClosed());
        }

        assertFalse(connection.isClosed());
    }


    @Test
    void failedBookInsertPropagatesDatabaseException()
            throws SQLException {

        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "ALTER TABLE books ADD CONSTRAINT reject_title "
                    + "CHECK (title <> 'Java Basics')");
        }

        assertThrows(DatabaseException.class, this::createBook);
        assertEquals(0, books.getTotalBooks());
    }

    @Test
    void failedMemberInsertPropagatesDatabaseException()
            throws SQLException {

        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "ALTER TABLE members ADD CONSTRAINT reject_name "
                    + "CHECK (name <> 'Test Student')");
        }

        assertThrows(DatabaseException.class, this::createMember);
        assertEquals(0, members.getTotalMembers());
    }

    @Test
    void missingBookMutationsAreRejected() {
        Book missing = new Book(
                999, "123", "Missing", "Author",
                "Reference", 1, 1);

        assertThrows(DatabaseException.class,
                () -> books.updateBook(missing));

        assertThrows(DatabaseException.class,
                () -> books.deleteBook(999));

    }

    @Test
    void missingMemberMutationsAreRejected() {
        Member missing = new Member(
                999, "Missing", "missing@example.com",
                "1234567890", "Student", TODAY);

        assertThrows(DatabaseException.class,
                () -> members.updateMember(missing));

        assertThrows(DatabaseException.class,
                () -> members.deleteMember(999));
    }

    @Test
    void cannotDeleteBookWithBorrowingRecords() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        assertThrows(DatabaseException.class,
                () -> books.deleteBook(book.getBookId()));

        assertNotNull(books.getBookById(book.getBookId()));
        assertEquals(1, transactions.getActiveBorrowingsCount());
    }

    @Test
    void cannotDeleteMemberWithBorrowingRecords() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        assertThrows(DatabaseException.class,
                () -> members.deleteMember(member.getMemberId()));

        assertNotNull(members.getMemberById(member.getMemberId()));
        assertEquals(1, transactions.getActiveBorrowingsCount());
    }

    @Test
    void nonexistentFineCannotBeMarkedPaid() {
        assertThrows(DatabaseException.class,
                () -> transactions.markFinePaid(999));
    }



    @Test
    void rejectsNegativeInitialStock() {
        Book invalid = new Book(
                0, "123", "Invalid", "Author",
                "Reference", -1, -1);

        assertThrows(IllegalArgumentException.class,
                () -> books.addBook(invalid));
        assertEquals(0, books.getTotalBooks());
    }

    @Test
    void rejectsUnavailableCopiesForNewBook() {
        Book invalid = new Book(
                0, "123", "Invalid", "Author",
                "Reference", 3, 2);

        assertThrows(IllegalArgumentException.class,
                () -> books.addBook(invalid));
        assertEquals(0, books.getTotalBooks());
    }

    @Test
    void allowsZeroStockWithoutAllowingBorrowing() {
        books.addBook(new Book(
                0, "123", "Out of Stock", "Author",
                "Reference", 0, 0));

        Book book = books.getAllBooks().get(0);
        Member member = createMember();

        assertEquals(0, book.getAvailableCopies());
        assertFalse(transactions.issueBook(
                book.getBookId(), member.getMemberId()));
    }

    @Test
    void rejectsNegativeStockUpdate() {
        Book book = createBook();
        book.setTotalCopies(-1);

        assertThrows(IllegalArgumentException.class,
                () -> books.updateBook(book));

        assertEquals(2,
                books.getBookById(book.getBookId()).getTotalCopies());
    }

    @Test
    void increasingCapacityPreservesBorrowedCopies() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        book.setTotalCopies(4);
        books.updateBook(book);

        Book result = books.getBookById(book.getBookId());

        assertEquals(4, result.getTotalCopies());
        assertEquals(3, result.getAvailableCopies());
    }

    @Test
    void reducingCapacityToBorrowedCountIsAllowed() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        book.setTotalCopies(1);
        books.updateBook(book);

        Book result = books.getBookById(book.getBookId());

        assertEquals(1, result.getTotalCopies());
        assertEquals(0, result.getAvailableCopies());
    }

    @Test
    void reducingCapacityBelowBorrowedCountIsRejected() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        book.setTotalCopies(0);

        assertThrows(DatabaseException.class,
                () -> books.updateBook(book));

        Book result = books.getBookById(book.getBookId());

        assertEquals(2, result.getTotalCopies());
        assertEquals(1, result.getAvailableCopies());
    }

    @Test
    void editingStaleBookCannotOverwriteAvailableStock() {
        Book staleBook = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                staleBook.getBookId(), member.getMemberId()));

        staleBook.setTitle("Updated Title");
        books.updateBook(staleBook);

        Book result = books.getBookById(staleBook.getBookId());

        assertEquals("Updated Title", result.getTitle());
        assertEquals(1, result.getAvailableCopies());
    }

    @Test
    void returningBookAfterCapacityChangeRestoresCorrectStock() {
        Book book = createBook();
        Member member = createMember();

        assertTrue(transactions.issueBook(
                book.getBookId(), member.getMemberId()));

        book.setTotalCopies(5);
        books.updateBook(book);

        int transactionId = transactions.getActiveTransactions()
                .get(0).getTransactionId();

        assertEquals(0.0,
                transactions.returnBook(transactionId), 0.001);

        Book result = books.getBookById(book.getBookId());

        assertEquals(5, result.getTotalCopies());
        assertEquals(5, result.getAvailableCopies());
    }

}
