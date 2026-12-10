package org.example.lending;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

final class Inventory {
    private final Path file;

    Inventory(Path file) {
        this.file = file.toAbsolutePath();
    }

    Map<UUID, Equipment> load() throws IOException {
        Map<UUID, Equipment> items = new LinkedHashMap<>();
        if (Files.notExists(file)) {
            return items;
        }
        Properties data = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            data.load(reader);
        }
        try {
            for (String key : data.stringPropertyNames()) {
                if (key.endsWith(".name")) {
                    String prefix = key.substring(0, key.length() - "name".length());
                    UUID id = UUID.fromString(prefix.substring(0, prefix.length() - 1));
                    String borrower = data.getProperty(prefix + "borrower");
                    Equipment.Loan loan = borrower == null ? null : new Equipment.Loan(
                            borrower, LocalDate.parse(data.getProperty(prefix + "due")));
                    items.put(id, new Equipment(id, data.getProperty(key),
                            LoanPolicy.valueOf(data.getProperty(prefix + "policy")), loan));
                }
            }
        } catch (RuntimeException error) {
            throw new IOException("The inventory file could not be read: " + file, error);
        }
        return items;
    }

    void save(Map<UUID, Equipment> items) throws IOException {
        Properties data = new Properties();
        for (Equipment item : items.values()) {
            String prefix = item.id() + ".";
            data.setProperty(prefix + "name", item.name());
            data.setProperty(prefix + "policy", item.policy().name());
            if (item.loan() != null) {
                data.setProperty(prefix + "borrower", item.loan().borrower());
                data.setProperty(prefix + "due", item.loan().due().toString());
            }
        }
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "inventory-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                data.store(writer, "Equipment Lending Desk");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}

