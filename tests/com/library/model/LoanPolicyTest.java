package com.library.model;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoanPolicyTest {

    private static final LocalDate DUE =
            LocalDate.of(2026, 1, 15);

    @ParameterizedTest
    @CsvSource({
        "Student, 14, 5.0",
        "Faculty, 30, 3.0",
        "Public, 7, 10.0",
        "Unknown, 14, 5.0"
    })
    void memberLoanRules(
            String type, int days, double rate) {

        Member member = new Member();
        member.setMemberType(type);

        assertEquals(days, member.getLoanDays());
        assertEquals(rate, member.getFinePerDay(), 0.001);
    }

    @ParameterizedTest
    @CsvSource({
        "Student, 1, 5.0",
        "Faculty, 3, 9.0",
        "Public, 5, 50.0",
        "Unknown, 2, 10.0"
    })
    void calculatesOverdueFine(
            String type, int days, double expected) {

        assertEquals(expected,
                LoanPolicy.calculateFine(
                        type, DUE, DUE.plusDays(days)),
                0.001);
    }

    @Test
    void noFineWhenReturnedOnDueDate() {
        assertEquals(0.0,
                LoanPolicy.calculateFine("Student", DUE, DUE),
                0.001);
    }

    @Test
    void noFineWhenReturnedEarly() {
        assertEquals(0.0,
                LoanPolicy.calculateFine(
                        "Public", DUE, DUE.minusDays(4)),
                0.001);
    }

    @Test
    void fineAcrossMonthBoundary() {
        assertEquals(10.0,
                LoanPolicy.calculateFine(
                        "Student",
                        LocalDate.of(2026, 1, 31),
                        LocalDate.of(2026, 2, 2)),
                0.001);
    }

    @Test
    void fineAcrossLeapDay() {
        assertEquals(6.0,
                LoanPolicy.calculateFine(
                        "Faculty",
                        LocalDate.of(2024, 2, 28),
                        LocalDate.of(2024, 3, 1)),
                0.001);
    }
}
