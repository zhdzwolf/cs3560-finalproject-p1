package org.example.lending;

import java.util.UUID;

interface DeskCommand {
    LendingDesk.Change execute(LendingDesk desk);

    record Register(String name, LoanPolicy policy) implements DeskCommand {
        @Override
        public LendingDesk.Change execute(LendingDesk desk) {
            return desk.register(name, policy);
        }
    }

    record Checkout(UUID id, String borrower) implements DeskCommand {
        @Override
        public LendingDesk.Change execute(LendingDesk desk) {
            return desk.checkout(id, borrower);
        }
    }

    record CheckIn(UUID id) implements DeskCommand {
        @Override
        public LendingDesk.Change execute(LendingDesk desk) {
            return desk.checkIn(id);
        }
    }
}

