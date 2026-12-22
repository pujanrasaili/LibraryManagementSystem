package com.library.dao;

import com.library.util.InputValidator;

import com.library.model.Book;
import com.library.db.DatabaseConnection;
import com.library.db.DatabaseException;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class BookDAO {
    private final Connection conn;

    public BookDAO() {
        this(DatabaseConnection.getInstance().getConnection());
    }

    BookDAO(Connection connection) {
        this.conn = connection;
    }

    public void addBook(Book book) {
        InputValidator.validateBook(book);
        if (book.getTotalCopies() < 0) {
            throw new IllegalArgumentException(
                    "Total copies cannot be negative.");
        }

        if (book.getAvailableCopies() != book.getTotalCopies()) {
            throw new IllegalArgumentException(
                    "All copies of a new book must be available.");
        }

        try {
            String sql = "INSERT INTO books (isbn, title, author, category, total_copies, available_copies) VALUES (?,?,?,?,?,?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, book.getIsbn());
                ps.setString(2, book.getTitle());
                ps.setString(3, book.getAuthor());
                ps.setString(4, book.getCategory());
                ps.setInt(5, book.getTotalCopies());
                ps.setInt(6, book.getAvailableCopies());
                if (ps.executeUpdate() != 1) {
                    throw new DatabaseException("No book was added.");
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to add book.", e);
        }
    }

    public void updateBook(Book book) {
        InputValidator.validateBook(book);
        if (book.getTotalCopies() < 0) {
            throw new IllegalArgumentException(
                    "Total copies cannot be negative.");
        }

        try {
            String sql = "UPDATE books SET isbn=?, title=?, author=?, category=?, "
                    + "available_copies=available_copies+(?-total_copies), "
                    + "total_copies=? WHERE book_id=? "
                    + "AND available_copies>=0 "
                    + "AND available_copies<=total_copies "
                    + "AND ?>=total_copies-available_copies";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, book.getIsbn());
                ps.setString(2, book.getTitle());
                ps.setString(3, book.getAuthor());
                ps.setString(4, book.getCategory());
                ps.setInt(5, book.getTotalCopies());
                ps.setInt(6, book.getTotalCopies());
                ps.setInt(7, book.getBookId());
                ps.setInt(8, book.getTotalCopies());
                if (ps.executeUpdate() != 1) {
                    throw new DatabaseException(
                            "Book cannot be updated. Check stock and borrowed copies.");
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to update book.", e);
        }
    }

    public void deleteBook(int bookId) {
        try {
            String sql = "DELETE FROM books WHERE book_id=?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, bookId);
                if (ps.executeUpdate() != 1) {
                    throw new DatabaseException("Book no longer exists.");
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Unable to delete book. Related borrowing records may exist.", e);
        }
    }

    public List<Book> getAllBooks() {
        List<Book> books = new ArrayList<>();
        try {
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT * FROM books")) {
                while (rs.next()) {
                    books.add(new Book(
                            rs.getInt("book_id"),
                            rs.getString("isbn"),
                            rs.getString("title"),
                            rs.getString("author"),
                            rs.getString("category"),
                            rs.getInt("total_copies"),
                            rs.getInt("available_copies")
                    ));
                }
            }
        } catch (SQLException e) {
            System.out.println("Error fetching books: " + e.getMessage());
        }
        return books;
    }

    public List<Book> searchBooks(String keyword, String filter) {
        List<Book> books = new ArrayList<>();
        try {
            String col = switch (filter) {
                case "Title"    -> "title";
                case "Author"   -> "author";
                case "ISBN"     -> "isbn";
                case "Category" -> "category";
                default         -> "title";
            };
            String sql = "SELECT * FROM books WHERE " + col + " LIKE ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, "%" + keyword + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        books.add(new Book(
                                rs.getInt("book_id"),
                                rs.getString("isbn"),
                                rs.getString("title"),
                                rs.getString("author"),
                                rs.getString("category"),
                                rs.getInt("total_copies"),
                                rs.getInt("available_copies")
                        ));
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Error searching books: " + e.getMessage());
        }
        return books;
    }

    public Book getBookById(int bookId) {
        try {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM books WHERE book_id=?")) {
                ps.setInt(1, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new Book(
                                rs.getInt("book_id"),
                                rs.getString("isbn"),
                                rs.getString("title"),
                                rs.getString("author"),
                                rs.getString("category"),
                                rs.getInt("total_copies"),
                                rs.getInt("available_copies")
                        );
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Error fetching book: " + e.getMessage());
        }
        return null;
    }

    public int getTotalBooks() {
        try {
            try (Statement statement = conn.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM books")) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            System.out.println("Error: " + e.getMessage());
        }
        return 0;
    }
}