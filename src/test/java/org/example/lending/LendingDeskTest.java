package org.example.lending;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LendingDeskTest {
    private static final Clock FRIDAY =
            Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
    @TempDir Path directory;

    @Test
    void policiesCalculateTheDueDateAndOverdueStartsTheDayAfter() {
        LocalDate friday = LocalDate.now(FRIDAY);
        var item = new Equipment(UUID.randomUUID(), "Tripod", LoanPolicy.SHORT_TERM, null);
        assertEquals(LocalDate.of(2026, 12, 11), LoanPolicy.STANDARD.dueDate(friday));
        Equipment loaned = item.checkout("  Riley  ", friday);
        assertEquals("Riley", loaned.loan().borrower());
        assertEquals(LocalDate.of(2026, 12, 7), loaned.loan().due());
        assertFalse(loaned.isOverdue(loaned.loan().due()));
        assertTrue(loaned.isOverdue(loaned.loan().due().plusDays(1)));
    }

    @Test
    void statesRejectInvalidTransitions() {
        var item = new Equipment(UUID.randomUUID(), "Tripod", LoanPolicy.STANDARD, null);
        assertThrows(IllegalStateException.class, item::checkIn);
        Equipment loaned = item.checkout("Riley", LocalDate.now(FRIDAY));
        assertThrows(IllegalStateException.class, () -> loaned.checkout("Sam", LocalDate.now(FRIDAY)));
        assertNull(loaned.checkIn().loan());
    }

    @Test
    void validatesBorrowerAndEnforcesTheThreeLoanLimit() throws IOException {
        var desk = new LendingDesk(new Inventory(directory.resolve("inventory.properties")), FRIDAY, List.of());
        for (String name : List.of("Tripod", "Microphone", "Camera", "Laptop")) {
            desk.run(new DeskCommand.Register(name, LoanPolicy.STANDARD));
        }
        List<Equipment> items = desk.items();
        assertThrows(IllegalArgumentException.class,
                () -> desk.run(new DeskCommand.Checkout(items.getFirst().id(), " ")));
        for (Equipment item : items.subList(0, 3)) {
            desk.run(new DeskCommand.Checkout(item.id(), "Riley"));
        }
        assertThrows(IllegalStateException.class,
                () -> desk.run(new DeskCommand.Checkout(items.getLast().id(), " RILEY ")));
        desk.run(new DeskCommand.CheckIn(items.getFirst().id()));
        desk.run(new DeskCommand.Checkout(items.getLast().id(), "Riley"));
    }

    @Test
    void failedPersistenceKeepsInventoryAndActivityUnchanged() throws IOException {
        Path parent = directory.resolve("future-folder");
        List<LendingDesk.Change> changes = new ArrayList<>();
        var desk = new LendingDesk(new Inventory(parent.resolve("inventory.properties")),
                FRIDAY, List.of(changes::add));
        Files.writeString(parent, "This path is now a file.");
        assertThrows(IOException.class, () -> desk.run(new DeskCommand.Register("Camera", LoanPolicy.STANDARD)));
        assertTrue(desk.items().isEmpty());
        assertTrue(changes.isEmpty());
    }
}

