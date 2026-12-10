package org.example.lending;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class DeskWeb implements AutoCloseable {
    private static final System.Logger LOG = System.getLogger(DeskWeb.class.getName());
    private final HttpServer server;
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final LendingDesk desk;
    private final DeskPage page;
    private final String token = UUID.randomUUID().toString();

    DeskWeb(int port, LendingDesk desk, LendingDesk.RecentActivity activity) throws IOException {
        this.desk = desk;
        page = new DeskPage(desk, activity, token);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", this::handle);
        server.setExecutor(workers);
    }

    void start() {
        server.start();
    }

    int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        workers.close();
    }

    private void handle(HttpExchange request) throws IOException {
        try (request) {
            String path = request.getRequestURI().getPath();
            String method = request.getRequestMethod();
            if (path.equals("/") && method.equals("GET")) {
                send(request, 200, page.render(""));
            } else if (path.equals("/actions") && method.equals("POST")) {
                handleAction(request);
            } else {
                send(request, 404, page.render("Page not found."));
            }
        }
    }

    private void handleAction(HttpExchange request) throws IOException {
        try {
            byte[] body = request.getRequestBody().readNBytes(8193);
            if (body.length > 8192) {
                send(request, 413, page.render("The form is too large."));
                return;
            }
            var fields = DeskForm.decode(body);
            if (!token.equals(fields.get("token"))) {
                send(request, 403, page.render("Reload the page and submit the form again."));
                return;
            }
            desk.run(DeskForm.toCommand(fields));
        } catch (IllegalArgumentException invalid) {
            send(request, 400, page.render(invalid.getMessage()));
            return;
        } catch (NoSuchElementException missing) {
            send(request, 404, page.render(missing.getMessage()));
            return;
        } catch (IllegalStateException conflict) {
            send(request, 409, page.render(conflict.getMessage()));
            return;
        } catch (IOException failure) {
            LOG.log(System.Logger.Level.ERROR, "Could not process form.", failure);
            send(request, 500, page.render("The request could not be saved. Try again."));
            return;
        }
        request.getResponseHeaders().set("Location", "/");
        request.sendResponseHeaders(303, -1);
    }

    private static void send(HttpExchange request, int status, String page) throws IOException {
        byte[] bytes = page.getBytes(StandardCharsets.UTF_8);
        request.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        request.getResponseHeaders().set("Cache-Control", "no-store");
        request.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        request.sendResponseHeaders(status, bytes.length);
        request.getResponseBody().write(bytes);
    }
}
