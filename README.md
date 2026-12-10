# Equipment Lending Desk

A local web application for a school or community equipment desk. Staff can register individual items, lend them to borrowers, process returns, and see which items are overdue. Inventory and active loans survive a restart.

Submission repository: [CS3560 Final Project Part 1](https://github.com/zhdzwolf/cs3560-finalproject-p1)

YouTube Video: [CS3560 Final Project - Parts 1 and 2](https://youtu.be/MoCNdRc_Cg0)

## Setup and demo

- Open this folder as a Maven project in IntelliJ IDEA and select JDK 26 as the project SDK and Maven runner JDK.
- Run `org.example.lending.Main` in IntelliJ with the project root as the working directory. Open <http://127.0.0.1:8080>.
- From a terminal with Maven on PATH, run `mvn clean package`, then `java -jar target/Final_Project_P1-1.0-SNAPSHOT.jar`. IntelliJ's Maven tool window can also run `clean` and `package`.
- The optional program arguments are the port and inventory path, in that order. For example, `java -jar target/Final_Project_P1-1.0-SNAPSHOT.jar 8090 data/demo.properties`. The default inventory is `data/inventory.properties`.

Register a camera with the short-term policy and check it out to a borrower. Confirm that the inventory shows the borrower and due date. Restart the app and verify the loan is still there. Return the camera and confirm it becomes available. Recent activity shows the last ten successful changes during the current run.

## Requirements and use cases

| Use case | Actor and expected behavior |
| --- | --- |
| UC1 Register equipment | A desk worker enters the item name and selects a loan policy. The app assigns a unique ID and lists the item as available. Names may repeat because two physical items can have the same model. |
| UC2 Check out an item | A worker selects an available item and enters a borrower name. The app records the loan and displays the due date. A borrower may have at most three active loans. A second checkout on the same item is rejected. |
| UC3 Return an item | A worker returns a checked-out item. The app clears the active loan and makes the item available again. A second return is rejected. |
| UC4 Review inventory | A worker views items by name and sees availability, loan policy, borrower, and due date. A loan becomes overdue the day after its due date. |
| UC5 Review recent activity | A worker sees the most recent successful registrations, checkouts, and returns from the current app run. |

Standard loans are due in seven calendar days. Short-term loans are due on the next weekday, using Monday through Friday. Borrower names are trimmed and compared case-insensitively for the three-loan limit. The desk uses local dates in the app's time zone. This is a single-desk deployment with one app instance per inventory file.

## Architecture and UML

The browser sends HTTP requests to one Java process. That process handles HTTP, renders HTML, applies lending rules, and owns a local properties file. Synchronized writes serialize competing checkouts. The app writes a complete snapshot to a temporary file and replaces the existing snapshot before updating in-memory state. A write failure leaves the existing inventory and activity unchanged.

### UML class diagram

```mermaid
classDiagram
    class DeskWeb
    class DeskPage
    class DeskForm
    class DeskCommand {
        <<interface>>
    }
    class LendingDesk
    class Inventory
    class RecentActivity
    class Equipment
    class LoanPolicy
    DeskWeb --> DeskForm
    DeskWeb --> DeskPage
    DeskWeb --> LendingDesk
    DeskForm ..> DeskCommand : creates
    DeskCommand ..> LendingDesk : executes against
    DeskPage --> LendingDesk : reads
    DeskPage --> RecentActivity : reads
    LendingDesk --> Inventory : saves snapshot
    LendingDesk --> RecentActivity : publishes change
    LendingDesk o-- Equipment
    Equipment --> LoanPolicy : calculates due date
```

### UML sequence diagram for checkout

```mermaid
sequenceDiagram
    actor Worker
    participant Web as DeskWeb
    participant Form as DeskForm
    participant Desk as LendingDesk
    participant Item as Equipment
    participant File as Inventory
    participant Activity as RecentActivity
    Worker->>Web: POST /actions with checkout form
    Web->>Form: Decode and create Checkout command
    Web->>Desk: Run command
    Desk->>Desk: Validate borrower and loan limit
    Desk->>Item: Check out and calculate due date
    Desk->>File: Save updated inventory
    File-->>Desk: Save completed
    Desk->>Activity: Record successful checkout
    Desk-->>Web: Checkout completed
    Web-->>Worker: 303 redirect to /
    Worker->>Web: GET /
    Web-->>Worker: Updated inventory page
```

## Design patterns

| Pattern | Where to look | Why it fits |
| --- | --- | --- |
| State | [Equipment.State](src/main/java/org/example/lending/Equipment.java) | Available and on-loan items allow different commands. State behavior enforces the permitted transitions. |
| Strategy | [LoanPolicy](src/main/java/org/example/lending/LoanPolicy.java) | Each policy supplies a due-date calculation through the same operation. |
| Command | [DeskCommand](src/main/java/org/example/lending/DeskCommand.java) | Register, checkout, and return are request objects that share the desk's save and notification flow. |
| Chain of Responsibility | [LendingDesk.BorrowerCheck and LoanLimitCheck](src/main/java/org/example/lending/LendingDesk.java) | The first rule validates the borrower name and passes the valid name to the loan-limit rule. |
| Observer | [LendingDesk.run and RecentActivity](src/main/java/org/example/lending/LendingDesk.java) | The activity view receives committed changes through a listener, so it stays separate from persistence. |
| Adapter | [DeskForm](src/main/java/org/example/lending/DeskForm.java) | Converts browser form fields into typed lending commands and keeps HTML field names out of the domain. |
| Facade | [LendingDesk](src/main/java/org/example/lending/LendingDesk.java) | Gives the web layer one entry point to run lending operations and query the inventory. |
| Repository | [Inventory](src/main/java/org/example/lending/Inventory.java) | Encapsulates loading and saving equipment snapshots in the local file format. |

## Refactoring summary

| Before | After | Benefit |
| --- | --- | --- |
| The generated `DeskWeb` handler decoded forms, constructed commands, and rendered the entire page. | `DeskForm` adapts input, `DeskPage` renders HTML, and `DeskWeb` routes requests and returns HTTP responses. | HTML changes and input mapping have independent locations. The desk owns loan rules, and the browser workflow exercises the complete request path. |

The final `POST /actions` handler checks the form token, adapts fields into a command, and calls the desk. The desk checks the domain rules, saves the new snapshot, updates its state, and notifies its activity listener. The server returns a redirect after success and renders a message with the relevant HTTP status for rejected requests.

## Tests

Run `mvn clean test` or run the classes under `src/test/java` from IntelliJ. `LendingDeskTest` checks due dates, state transitions, borrower validation, loan limits, and save failure. `LendingDeskAcceptanceTest` drives the HTTP workflow from registration through concurrent checkout, restart, and return.

## LLM-assisted development

Codex generated the Java implementation and tests and carried out the refactor. These are the project instructions used during the build, summarized without machine-specific paths.

1. Build the selected Equipment Lending Desk as a complete monolith with Maven and IntelliJ. Put application code in `src/main/java` and JUnit Jupiter tests in `src/test/java`.
2. Implement registration, checkout, returns, overdue status, and restart-safe local inventory in one deployable process. Document use cases, architecture, and the design patterns used in the code.
3. After generating the app, extract form adaptation and page rendering from the HTTP handler. Explain the revised request flow and run unit and acceptance tests.

