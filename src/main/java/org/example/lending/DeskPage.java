package org.example.lending;

import java.time.format.DateTimeFormatter;
import java.util.UUID;

final class DeskPage {
    private final LendingDesk desk;
    private final LendingDesk.RecentActivity activity;
    private final String token;

    DeskPage(LendingDesk desk, LendingDesk.RecentActivity activity, String token) {
        this.desk = desk;
        this.activity = activity;
        this.token = token;
    }

    String render(String error) {
        StringBuilder content = new StringBuilder("""
                <!doctype html><html lang="en"><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Equipment Lending Desk</title>
                <style>
                :root{font-family:system-ui;color:#18312d;background:#edf6f2}
                body{max-width:64rem;margin:3rem auto;padding:0 1.25rem}
                h1{font-size:clamp(2rem,6vw,3.3rem);margin:0 0 1.2rem}
                section{background:white;border:1px solid #c7dbd2;border-radius:1rem;padding:1.25rem;margin:1rem 0}
                h2{margin-top:0} form{display:flex;flex-wrap:wrap;align-items:end;gap:.65rem}
                label{display:grid;gap:.25rem} button,select,input{font:inherit;padding:.4rem .6rem;border-radius:.35rem}
                select,input{border:1px solid #80978d} button{background:#1c594b;color:white;border:1px solid #1c594b;cursor:pointer}
                table{border-collapse:collapse;width:100%} td,th{text-align:left;padding:.65rem;border-bottom:1px solid #d9e6e0}
                .scroll{overflow-x:auto} .overdue,.error{color:#942b1d;font-weight:600}
                </style><body><main><h1>Equipment Lending Desk</h1>
                """);
        if (!error.isEmpty()) {
            content.append("<p class='error' role='alert'>").append(html(error)).append("</p>");
        }
        content.append("<section><h2>Register equipment</h2>").append(form("register", null)).append("""
                <label>Equipment name<input name="name" maxlength="100" required></label>
                <label>Loan policy<select name="policy">
                  <option value="STANDARD">Standard · 7 days</option>
                  <option value="SHORT_TERM">Short term · next weekday</option>
                </select></label><button>Register</button></form></section>
                <section><h2>Inventory</h2>
                """);
        var items = desk.items();
        if (items.isEmpty()) {
            content.append("<p>No equipment registered.</p>");
        } else {
            content.append("<div class='scroll'><table><thead><tr><th>Equipment</th><th>Policy</th>"
                    + "<th>Status</th><th>Action</th></tr></thead><tbody>");
            var today = desk.today();
            for (Equipment item : items) {
                content.append("<tr><th scope='row'>").append(html(item.name())).append("</th><td>")
                        .append(item.policy() == LoanPolicy.STANDARD ? "Standard" : "Short term").append("</td>");
                if (item.loan() == null) {
                    content.append("<td>Available</td><td>").append(form("checkout", item.id())).append("""
                            <label>Borrower<input name="borrower" maxlength="100" required></label>
                            <button>Check out</button></form>
                            """);
                } else {
                    content.append("<td>").append(item.isOverdue(today) ? "<span class='overdue'>Overdue</span>" : "On loan")
                            .append("<br>").append(html(item.loan().borrower())).append("<br>Due ")
                            .append(item.loan().due().format(DateTimeFormatter.ISO_LOCAL_DATE))
                            .append("</td><td>").append(form("return", item.id()))
                            .append("<button>Return</button></form>");
                }
                content.append("</td></tr>");
            }
            content.append("</tbody></table></div>");
        }
        content.append("</section><section><h2>Recent activity</h2>");
        var entries = activity.entries();
        if (entries.isEmpty()) {
            content.append("<p>No activity this session.</p>");
        } else {
            content.append("<ul>");
            for (String entry : entries) {
                content.append("<li>").append(html(entry)).append("</li>");
            }
            content.append("</ul>");
        }
        return content.append("</section></main></body></html>").toString();
    }

    private String form(String action, UUID id) {
        String fields = "<form method='post' action='/actions'>"
                + "<input type='hidden' name='token' value='" + token + "'>"
                + "<input type='hidden' name='action' value='" + action + "'>";
        if (id != null) {
            fields += "<input type='hidden' name='id' value='" + id + "'>";
        }
        return fields;
    }

    private static String html(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}

