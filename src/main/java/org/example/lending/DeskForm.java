package org.example.lending;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class DeskForm {
    private DeskForm() {}

    static Map<String, String> decode(byte[] body) {
        var fields = new HashMap<String, String>();
        for (String pair : new String(body, StandardCharsets.UTF_8).split("&")) {
            String[] field = pair.split("=", 2);
            if (field.length == 2) {
                fields.put(URLDecoder.decode(field[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(field[1], StandardCharsets.UTF_8));
            }
        }
        return fields;
    }

    static DeskCommand toCommand(Map<String, String> fields) {
        return switch (fields.getOrDefault("action", "")) {
            case "register" -> new DeskCommand.Register(fields.get("name"), policy(fields.get("policy")));
            case "checkout" -> new DeskCommand.Checkout(id(fields), fields.get("borrower"));
            case "return" -> new DeskCommand.CheckIn(id(fields));
            default -> throw new IllegalArgumentException("Choose an equipment action.");
        };
    }

    private static LoanPolicy policy(String value) {
        if ("STANDARD".equals(value)) {
            return LoanPolicy.STANDARD;
        }
        if ("SHORT_TERM".equals(value)) {
            return LoanPolicy.SHORT_TERM;
        }
        throw new IllegalArgumentException("Choose a loan policy.");
    }

    private static UUID id(Map<String, String> fields) {
        try {
            return UUID.fromString(fields.getOrDefault("id", ""));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Invalid equipment ID.", invalid);
        }
    }
}

