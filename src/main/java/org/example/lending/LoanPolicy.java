package org.example.lending;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.function.UnaryOperator;

enum LoanPolicy {
    STANDARD(date -> date.plusDays(7)),
    SHORT_TERM(date -> {
        LocalDate due = date.plusDays(1);
        while (due.getDayOfWeek() == DayOfWeek.SATURDAY || due.getDayOfWeek() == DayOfWeek.SUNDAY) {
            due = due.plusDays(1);
        }
        return due;
    });

    private final UnaryOperator<LocalDate> calculateDueDate;

    LoanPolicy(UnaryOperator<LocalDate> calculateDueDate) {
        this.calculateDueDate = calculateDueDate;
    }

    LocalDate dueDate(LocalDate from) {
        return calculateDueDate.apply(from);
    }
}

