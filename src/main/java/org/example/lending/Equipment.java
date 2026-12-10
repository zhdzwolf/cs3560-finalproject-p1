package org.example.lending;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

record Equipment(UUID id, String name, LoanPolicy policy, Loan loan) {
    Equipment {
        Objects.requireNonNull(id);
        name = required(name, "Equipment name");
        Objects.requireNonNull(policy);
    }

    Equipment checkout(String borrower, LocalDate today) {
        return state().checkout(this, borrower, today);
    }

    Equipment checkIn() {
        return state().checkIn(this);
    }

    boolean isOverdue(LocalDate today) {
        return loan != null && loan.due().isBefore(today);
    }

    private State state() {
        return loan == null ? State.AVAILABLE : State.ON_LOAN;
    }

    static String required(String value, String label) {
        if (value == null || value.isBlank() || value.strip().length() > 100) {
            throw new IllegalArgumentException(label + " must contain 1 to 100 characters.");
        }
        return value.strip();
    }

    record Loan(String borrower, LocalDate due) {
        Loan {
            borrower = required(borrower, "Borrower");
            Objects.requireNonNull(due);
        }
    }

    private enum State {
        AVAILABLE {
            @Override
            Equipment checkout(Equipment item, String borrower, LocalDate today) {
                return new Equipment(item.id, item.name, item.policy,
                        new Loan(borrower, item.policy.dueDate(today)));
            }
        },
        ON_LOAN {
            @Override
            Equipment checkIn(Equipment item) {
                return new Equipment(item.id, item.name, item.policy, null);
            }
        };

        Equipment checkout(Equipment item, String borrower, LocalDate today) {
            throw new IllegalStateException("This item is already on loan.");
        }

        Equipment checkIn(Equipment item) {
            throw new IllegalStateException("This item is already available.");
        }
    }
}

