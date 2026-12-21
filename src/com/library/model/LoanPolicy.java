package com.library.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class LoanPolicy {

    private LoanPolicy() {}

    public static int loanDays(String memberType) {
        return switch (memberType) {
            case "Faculty" -> 30;
            case "Public" -> 7;
            default -> 14;
        };
    }

    public static double finePerDay(String memberType) {
        return switch (memberType) {
            case "Faculty" -> 3.0;
            case "Public" -> 10.0;
            default -> 5.0;
        };
    }

    public static double calculateFine(
            String memberType,
            LocalDate dueDate,
            LocalDate returnDate) {

        long daysLate = Math.max(
                0, ChronoUnit.DAYS.between(dueDate, returnDate));

        return daysLate * finePerDay(memberType);
    }
}
