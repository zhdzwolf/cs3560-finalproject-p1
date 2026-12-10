package org.example.lending;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LendingDeskAcceptanceTest {
    private static final Pattern TOKEN = Pattern.compile("name='token' value='([^']+)'");
    private static final Pattern ID = Pattern.compile("name='id' value='([^']+)'");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
    @TempDir Path directory;

    @Test
    void browserWorkflowRegistersChecksOutRestartsAndReturnsEquipment() throws Exception {
        Path storage = directory.resolve("items.properties");
        try (HttpClient client = HttpClient.newHttpClient(); DeskWeb web = start(storage)) {
            var home = get(client, web);
            assertTrue(home.body().contains("No equipment registered."));
            String token = field(TOKEN, home.body());
            assertEquals(403, post(client, web, "action=register&name=Camera&policy=STANDARD").statusCode());
            assertEquals(303, post(client, web,
                    "token=" + token + "&action=register&name=Camera+%3Ckit%3E&policy=SHORT_TERM").statusCode());
            String available = get(client, web).body();
            assertTrue(available.contains("Camera &lt;kit&gt;"));
            assertTrue(available.contains("Available"));
            String id = field(ID, available);
            String checkout = "token=" + token + "&action=checkout&id=" + id + "&borrower=Robin";
            var first = client.sendAsync(action(web, checkout), HttpResponse.BodyHandlers.ofString());
            var second = client.sendAsync(action(web, checkout), HttpResponse.BodyHandlers.ofString());
            assertEquals(List.of(303, 409), List.of(first.get().statusCode(), second.get().statusCode())
                    .stream().sorted().toList());
            String checkedOut = get(client, web).body();
            assertTrue(checkedOut.contains("Checked out Camera &lt;kit&gt;"));
            assertTrue(checkedOut.contains("Due 2026-12-07"));
        }
        try (HttpClient client = HttpClient.newHttpClient(); DeskWeb web = start(storage)) {
            String checkedOut = get(client, web).body();
            assertTrue(checkedOut.contains("Robin"));
            assertTrue(checkedOut.contains("On loan"));
            String response = "token=" + field(TOKEN, checkedOut) + "&action=return&id=" + field(ID, checkedOut);
            assertEquals(303, post(client, web, response).statusCode());
            assertTrue(get(client, web).body().contains("Available"));
            assertEquals(409, post(client, web, response).statusCode());
        }
    }

    private static DeskWeb start(Path storage) throws Exception {
        var activity = new LendingDesk.RecentActivity();
        var web = new DeskWeb(0, new LendingDesk(new Inventory(storage), CLOCK, List.of(activity)), activity);
        web.start();
        return web;
    }

    private static HttpResponse<String> get(HttpClient client, DeskWeb web) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(web, "/")).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(HttpClient client, DeskWeb web, String fields) throws Exception {
        return client.send(action(web, fields), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpRequest action(DeskWeb web, String fields) {
        return HttpRequest.newBuilder(uri(web, "/actions"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(fields)).build();
    }

    private static URI uri(DeskWeb web, String route) {
        return URI.create("http://127.0.0.1:" + web.port() + route);
    }

    private static String field(Pattern pattern, String html) {
        var match = pattern.matcher(html);
        assertTrue(match.find(), () -> "Missing HTML field: " + pattern);
        return match.group(1);
    }
}

