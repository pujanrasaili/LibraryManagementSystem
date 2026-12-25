package com.library.util;

import com.library.model.Book;
import com.library.model.Member;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class InputValidatorTest {

    private Book book() {
        return new Book(
                0, "9781234567890", "Java Programming",
                "Test Author", "Technology", 5, 5);
    }

    private Member member() {
        return new Member(
                0, "Test Member", "member@example.com",
                "9801234567", "Student", LocalDate.now());
    }

    @Test
    void acceptsValidBook() {
        assertDoesNotThrow(() ->
                InputValidator.validateBook(book()));
    }

    @Test
    void acceptsZeroStock() {
        Book b = book();
        b.setTotalCopies(0);
        b.setAvailableCopies(0);
        assertDoesNotThrow(() ->
                InputValidator.validateBook(b));
    }

    @Test
    void rejectsNegativeStock() {
        Book b = book();
        b.setTotalCopies(-1);
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsNullBook() {
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(null));
    }

    @Test
    void rejectsMissingIsbn() {
        Book b = book();
        b.setIsbn("");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsMissingTitle() {
        Book b = book();
        b.setTitle(" ");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsMissingAuthor() {
        Book b = book();
        b.setAuthor(null);
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsMissingCategory() {
        Book b = book();
        b.setCategory("");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsLongIsbn() {
        Book b = book();
        b.setIsbn("1".repeat(21));
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsLongTitle() {
        Book b = book();
        b.setTitle("a".repeat(101));
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsLongAuthor() {
        Book b = book();
        b.setAuthor("a".repeat(101));
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void rejectsLongCategory() {
        Book b = book();
        b.setCategory("a".repeat(51));
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateBook(b));
    }

    @Test
    void acceptsValidMember() {
        assertDoesNotThrow(() ->
                InputValidator.validateNewMember(member()));
    }

    @Test
    void rejectsNullMember() {
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(null));
    }

    @Test
    void rejectsBlankName() {
        Member m = member();
        m.setName("");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsLongName() {
        Member m = member();
        m.setName("a".repeat(101));
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsMissingEmail() {
        Member m = member();
        m.setEmail("");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsMalformedEmail() {
        Member m = member();
        m.setEmail("invalid-email");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsEmailWithSpaces() {
        Member m = member();
        m.setEmail("invalid email@example.com");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsLongEmail() {
        Member m = member();
        m.setEmail("a".repeat(100) + "@example.com");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsMissingPhone() {
        Member m = member();
        m.setPhone("");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsAlphabeticPhone() {
        Member m = member();
        m.setPhone("abcdefghij");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsShortPhone() {
        Member m = member();
        m.setPhone("123");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsUnknownMemberType() {
        Member m = member();
        m.setMemberType("Unknown");
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsMissingJoinDate() {
        Member m = member();
        m.setJoinDate(null);
        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateNewMember(m));
    }

    @Test
    void acceptsBookAtFieldLengthLimits() {
        Book b = book();
        b.setIsbn("1".repeat(20));
        b.setTitle("a".repeat(100));
        b.setAuthor("a".repeat(100));
        b.setCategory("a".repeat(50));

        assertDoesNotThrow(() ->
                InputValidator.validateBook(b));
    }

    @Test
    void acceptsMemberAtNameAndEmailLengthLimits() {
        Member m = member();
        m.setName("a".repeat(100));
        m.setEmail("a".repeat(40) + "@" +
                "b".repeat(55) + ".com");

        assertDoesNotThrow(() ->
                InputValidator.validateMember(m));
    }

    @Test
    void acceptsSevenDigitPhone() {
        Member m = member();
        m.setPhone("1234567");

        assertDoesNotThrow(() ->
                InputValidator.validateMember(m));
    }

    @Test
    void acceptsFifteenDigitPhone() {
        Member m = member();
        m.setPhone("+123456789012345");

        assertDoesNotThrow(() ->
                InputValidator.validateMember(m));
    }

    @Test
    void rejectsSixteenDigitPhone() {
        Member m = member();
        m.setPhone("1234567890123456");

        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void acceptsPhoneAtMaximumFieldLength() {
        Member m = member();
        m.setPhone("+123 (456) 789-01234");

        assertDoesNotThrow(() ->
                InputValidator.validateMember(m));
    }

    @Test
    void rejectsPhoneOverMaximumFieldLength() {
        Member m = member();
        m.setPhone("+123 (456) 789-012345");

        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }

    @Test
    void rejectsNullMemberType() {
        Member m = member();
        m.setMemberType(null);

        assertThrows(IllegalArgumentException.class,
                () -> InputValidator.validateMember(m));
    }
}
