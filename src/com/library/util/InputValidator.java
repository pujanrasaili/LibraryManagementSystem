package com.library.util;

import com.library.model.Book;
import com.library.model.Member;

import java.util.Set;
import java.util.regex.Pattern;

public final class InputValidator {

    private static final Pattern EMAIL =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final Set<String> MEMBER_TYPES =
            Set.of("Student", "Faculty", "Public");

    private InputValidator() {
    }

    public static void validateBook(Book book) {
        if (book == null) {
            throw new IllegalArgumentException("Book is required.");
        }

        requireText(book.getIsbn(), "ISBN", 20);
        requireText(book.getTitle(), "Title", 100);
        requireText(book.getAuthor(), "Author", 100);
        requireText(book.getCategory(), "Category", 50);

        if (book.getTotalCopies() < 0) {
            throw new IllegalArgumentException(
                    "Total copies cannot be negative.");
        }
    }

    public static void validateMember(Member member) {
        if (member == null) {
            throw new IllegalArgumentException("Member is required.");
        }

        requireText(member.getName(), "Name", 100);
        requireText(member.getEmail(), "Email", 100);
        requireText(member.getPhone(), "Phone", 20);

        if (!EMAIL.matcher(member.getEmail()).matches()) {
            throw new IllegalArgumentException(
                    "Enter a valid email address.");
        }

        String phone = member.getPhone();
        String digits = phone.replaceAll("[^0-9]", "");

        if (!phone.matches("[+()0-9 .-]+")
                || digits.length() < 7
                || digits.length() > 15) {
            throw new IllegalArgumentException(
                    "Enter a valid phone number.");
        }

        if (member.getMemberType() == null
                || !MEMBER_TYPES.contains(member.getMemberType())) {
            throw new IllegalArgumentException(
                    "Select a valid member type.");
        }
    }

    public static void validateNewMember(Member member) {
        validateMember(member);

        if (member.getJoinDate() == null) {
            throw new IllegalArgumentException(
                    "Join date is required.");
        }
    }

    private static void requireText(
            String value, String field, int maxLength) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " is required.");
        }

        if (value.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " cannot exceed "
                    + maxLength + " characters.");
        }
    }
}
