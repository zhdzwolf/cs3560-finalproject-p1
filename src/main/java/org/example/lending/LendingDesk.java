package org.example.lending;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.function.Consumer;

final class LendingDesk {
    private static final System.Logger LOG = System.getLogger(LendingDesk.class.getName());
    private static final CheckoutCheck CHECKOUT_RULES = new BorrowerCheck(new LoanLimitCheck());
    private final Inventory inventory;
    private final Clock clock;
    private final List<Consumer<Change>> observers;
    private Map<UUID, Equipment> items;

    LendingDesk(Inventory inventory, Clock clock, List<Consumer<Change>> observers) throws IOException {
        this.inventory = inventory;
        this.clock = clock;
        this.observers = List.copyOf(observers);
        items = inventory.load();
    }

    synchronized void run(DeskCommand command) throws IOException {
        Change change = command.execute(this);
        var updated = new LinkedHashMap<>(items);
        updated.put(change.item().id(), change.item());
        inventory.save(updated);
        items = updated;
        for (Consumer<Change> observer : observers) {
            try {
                observer.accept(change);
            } catch (RuntimeException failure) {
                LOG.log(System.Logger.Level.WARNING, "Activity observer failed after saving the change.", failure);
            }
        }
    }

    synchronized List<Equipment> items() {
        return items.values().stream()
                .sorted(Comparator.comparing(Equipment::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Equipment::id))
                .toList();
    }

    LocalDate today() {
        return LocalDate.now(clock);
    }

    Change register(String name, LoanPolicy policy) {
        return new Change("Registered", new Equipment(UUID.randomUUID(), name, policy, null));
    }

    Change checkout(UUID id, String borrower) {
        Equipment item = find(id);
        CHECKOUT_RULES.validate(borrower, items.values());
        return new Change("Checked out", item.checkout(borrower, today()));
    }

    Change checkIn(UUID id) {
        return new Change("Returned", find(id).checkIn());
    }

    private Equipment find(UUID id) {
        Equipment item = items.get(id);
        if (item == null) {
            throw new NoSuchElementException("Equipment was not found.");
        }
        return item;
    }

    record Change(String action, Equipment item) {}

    static final class RecentActivity implements Consumer<Change> {
        private final ArrayDeque<String> entries = new ArrayDeque<>();

        @Override
        public synchronized void accept(Change change) {
            entries.addFirst(change.action() + " " + change.item().name());
            if (entries.size() > 10) {
                entries.removeLast();
            }
        }

        synchronized List<String> entries() {
            return List.copyOf(entries);
        }
    }

    private interface CheckoutCheck {
        void validate(String borrower, Iterable<Equipment> items);
    }

    private record BorrowerCheck(CheckoutCheck next) implements CheckoutCheck {
        @Override
        public void validate(String borrower, Iterable<Equipment> items) {
            next.validate(Equipment.required(borrower, "Borrower"), items);
        }
    }

    private static final class LoanLimitCheck implements CheckoutCheck {
        @Override
        public void validate(String borrower, Iterable<Equipment> items) {
            int count = 0;
            for (Equipment item : items) {
                if (item.loan() != null && item.loan().borrower().equalsIgnoreCase(borrower)) {
                    count++;
                }
            }
            if (count >= 3) {
                throw new IllegalStateException("This borrower already has three active loans.");
            }
        }
    }
}

