package org.example.lending;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        Path path = args.length > 1 ? Path.of(args[1]) : Path.of("data", "inventory.properties");
        var activity = new LendingDesk.RecentActivity();
        var desk = new LendingDesk(new Inventory(path), Clock.systemDefaultZone(), List.of(activity));
        var web = new DeskWeb(port, desk, activity);
        Runtime.getRuntime().addShutdownHook(new Thread(web::close));
        web.start();
        System.out.println("Equipment Lending Desk: http://127.0.0.1:" + web.port());
    }
}

