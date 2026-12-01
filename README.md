# Hotel Reservation System

Java Programming II final project — Team 5.

A JavaFX desktop application for managing hotel rooms, customers, reservations,
payments, check-in/check-out, and extra services. Data is stored locally in
SQLite through JDBC, so no database server is required.

The approved technical plan is in [`plan.md`](plan.md). Shared contracts that
every feature must follow are in [`docs/contracts.md`](docs/contracts.md).

---

## Current status

The shared project foundation is complete:

- Maven project with JavaFX, SQLite JDBC, and JUnit 5 dependencies.
- Six-table SQLite schema with the default administrator and sample data.
- `DBConnection`, `Repository<T>`, shared validation/date utilities, custom
  exceptions, `AlertHelper`, shared CSS, and a placeholder `Main` window.
- Foundation tests for the database, schema, validation, and date helpers.
- ERD and UML diagrams in [`docs/`](docs/).
- VS Code workspace settings, tasks, Maven wrapper, and helper scripts.

All ten feature implementations are intentionally empty. Feature owners fill in
their own model, repository, service, and view classes. The build must keep
passing while features are added incrementally.

---

## Technology

| Item | Choice |
|---|---|
| Language | Java 17 |
| GUI | JavaFX 17 |
| Database | SQLite via `sqlite-jdbc` |
| Build | Maven 3.9.9 through the Maven Wrapper |
| Tests | JUnit 5 |
| Version control | Git and GitHub |

Maven coordinates: `hotel:hotel-reservation-system:1.0.0-SNAPSHOT`.

---

## Prerequisites

1. **JDK 17** (Temurin/OpenJDK is fine). A JRE is not enough; `javac` is needed.
2. **Git**.
3. **VS Code** with the recommended extensions (optional but recommended).

Set `JAVA_HOME` to the JDK root and make sure `java` and `javac` resolve from it.

PowerShell example for the toolchain installed on the original development
machine:

```powershell
$env:JAVA_HOME = "C:\Users\DELL\Tools\jdk-17"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

Verify:

```powershell
java -version
javac -version
.\mvnw.cmd -version
```

Maven itself does not need to be installed globally because the repository
contains the Maven Wrapper (`mvnw` / `mvnw.cmd`).

---

## Build, test, and run

From the project root:

```powershell
# Compile and run all tests
.\mvnw.cmd clean test

# Start the JavaFX application
.\mvnw.cmd javafx:run
```

On Linux/macOS use `./mvnw` instead of `.\mvnw.cmd`.

Helper scripts:

```powershell
.\scripts\verify-env.ps1   # check JDK, Maven Wrapper, Git, and schema
.\scripts\test.ps1         # clean test
.\scripts\run.ps1          # start the application
```

VS Code tasks are available from **Terminal → Run Task**:

- `Maven: test`
- `Maven: clean test`
- `JavaFX: run`

Do not run the application with a plain `java -jar` command. JavaFX needs its
native modules, which the `javafx-maven-plugin` configures correctly.

---

## Default login

The schema seeds one administrator:

```text
username: admin
password: admin123
```

Change this password before using the application outside the course demo. New
passwords are stored as SHA-256 over `salt + password`, with a random 16-byte
salt, never as plain text. See [`docs/contracts.md`](docs/contracts.md) for the
exact password contract.

---

## Database

The database is created automatically on first connection:

```text
data/hotel.db
```

The single source of truth for the schema is [`sql/schema.sql`](sql/schema.sql).
It is copied onto the classpath by Maven and executed by `DBConnection`.

- The schema is idempotent (`CREATE TABLE IF NOT EXISTS`, `INSERT OR IGNORE`).
- Demonstration data includes five rooms, two customers, two reservations, one
  payment, and one service order.
- The database file is gitignored. Commit schema changes, never the local file.
- There is no migration framework. During development, delete
  `data/hotel.db` and restart the application to regenerate it.
- Always stop the application before deleting the database file.

To use a different database file in a test or tool, set the system property
`hotel.db.path` before the first connection. Tests use JUnit temporary
directories.

See [`docs/erd.md`](docs/erd.md) for the ERD and relationship rules.

---

## Architecture

```text
JavaFX views  →  Services  →  Repositories (JDBC)  →  SQLite
                 rules and      data access only
                 permissions
```

Rules:

- Views call services. They never import `java.sql` or repository classes.
- Services hold business rules and permission checks. They never import JavaFX.
- Repositories only read and write data behind `Repository<T>`.
- Every mutating service method calls `AuthorizationService.check(...)`.
- SQL uses `PreparedStatement`; resources use try-with-resources.
- Passwords are never stored or logged in plain text.

The full class and package contracts are in
[`docs/contracts.md`](docs/contracts.md).

---

## Project structure

```text
Hotel-Reservation-System/
├── pom.xml
├── README.md
├── AGENTS.md                  working rules for the team and AI agents
├── plan.md                    approved technical plan and work split
├── mvnw, mvnw.cmd             Maven Wrapper
├── .mvn/wrapper/              wrapper configuration
├── .vscode/                   shared editor settings, tasks, extensions
├── .github/                   pull-request template
├── sql/schema.sql             database schema, admin, sample data
├── docs/                      contracts, ERD, UML
├── screenshots/               feature screenshots for the report
├── scripts/                   environment, test, and run helpers
├── data/                      local SQLite database (gitignored)
└── src/
    ├── main/java/hotel/
    │   ├── Main.java
    │   ├── model/             domain classes and enums/
    │   ├── auth/              login, session, authorization
    │   ├── repository/        Repository<T> and jdbc/
    │   ├── service/           business rules
    │   ├── exception/         custom runtime exceptions
    │   ├── gui/               JavaFX views and AlertHelper
    │   └── util/              Validator, DateUtil
    ├── main/resources/css/    shared JavaFX stylesheet
    └── test/java/hotel/       foundation and feature tests
```

---

## Feature ownership

Each team member owns one feature from model to view. Fill in the owner column
before submission.

| # | Feature | Main files | Owner |
|---|---|---|---|
| 1 | Authentication | `AuthService`, `PasswordUtil`, `Session`, `LoginView` | TBD |
| 2 | Authorization | `Role`, `Permission`, `AuthorizationService`, `MainView` | TBD |
| 3 | Users | `Person`, `User`, `Admin`, `Receptionist`, `UserService`, `JdbcUserRepository`, `UserView` | TBD |
| 4 | Customers | `Customer`, `CustomerService`, `JdbcCustomerRepository`, `CustomerView` | TBD |
| 5 | Rooms | room models and enums, `RoomService`, `JdbcRoomRepository`, `RoomView` | TBD |
| 6 | Reservations | `Reservation`, `ReservationStatus`, `ReservationService`, `JdbcReservationRepository`, `ReservationView` | TBD |
| 7 | Payments | payment models and enums, `PaymentService`, `JdbcPaymentRepository`, `PaymentView` | TBD |
| 8 | Check-in/out | `StayService`, `CheckInOutView` | TBD |
| 9 | Reports/dashboard | `ReportService`, `DashboardView` | TBD |
| 10 | Extra services | service models, `ServiceOrderService`, `JdbcServiceOrderRepository`, `ExtraServiceView` | TBD |

Dependency order for implementation:

```text
Feature 2 enums → Feature 3 users → Feature 1 authentication
→ Feature 2 authorization service → all remaining features
```

Features 4–10 may be developed in parallel once the shared contracts and the
authentication/authorization chain compile.

---

## Git workflow

The initial foundation is committed to `main` so the team has a working
starting point. After that:

1. Never commit or push feature work directly to `main`.
2. Create one branch per feature or fix:
   - `feature/01-authentication`
   - `feature/02-authorization`
   - `feature/05-rooms`
   - `fix/…`, `docs/…`, `chore/…`
3. Pull the latest `main` before starting.
4. Keep commits small and messages descriptive, for example:
   - `feat(auth): implement password hashing`
   - `test(reservations): cover overlap rejection`
   - `docs(readme): add run instructions`
5. Open a pull request. At least one teammate should review it.
6. Run `.\mvnw.cmd clean test` before requesting review and before merging.
7. Never force-push a shared branch and never rewrite another member's work.
8. Resolve conflicts by understanding both sides; do not delete someone else's
   feature to make the build pass. Ask the owner if unsure.

Remote:

```text
https://github.com/tokhy1/Java-Hotel-Reservation-System.git
```

---

## Testing expectations

Foundation tests currently cover:

- Database creation and all six tables.
- Foreign keys enabled on every connection.
- Schema columns and constraints.
- Default administrator hash.
- Demonstration seed data.
- `Validator` and `DateUtil`.

Every feature owner must add service-level tests for their business rules, using
a temporary database. Tests must not depend on the developer's `data/hotel.db`.
Minimum cases to cover:

- Duplicate usernames and national IDs are rejected.
- Room overlap logic accepts non-overlapping dates and rejects overlaps.
- Reservation totals use the correct polymorphic room price.
- Payment cannot exceed the outstanding balance.
- Check-in/check-out reject invalid status transitions.
- Service orders calculate charges correctly.
- Unauthorized roles are blocked at the service layer.

Run the full suite before calling a feature complete.

---

## Documentation

| Document | Purpose |
|---|---|
| [`plan.md`](plan.md) | Approved requirements, architecture, schema, and work split |
| [`docs/contracts.md`](docs/contracts.md) | Enum values, permissions, APIs, and shared rules |
| [`docs/erd.md`](docs/erd.md) | Entity relationship diagram and constraints |
| [`docs/uml.md`](docs/uml.md) | Domain, repository/service, GUI, and exception diagrams |
| [`AGENTS.md`](AGENTS.md) | Team and AI-agent working rules |

Screenshots for the final report go in `screenshots/`. Each member captures
their own feature.

---

## Troubleshooting

**`JAVA_HOME` is not set / wrong Java version**

Set `JAVA_HOME` to a JDK 17 directory, reopen the terminal, and run
`.\mvnw.cmd -version`. It must report Java 17.

**`mvnw.cmd` is not recognized**

Run it from the project root with `.\mvnw.cmd`, or use
`powershell -ExecutionPolicy Bypass -File .\scripts\test.ps1`.

**JavaFX window does not start**

Use `.\mvnw.cmd javafx:run`. A plain `java -cp ...` command does not configure
the JavaFX module path. On a headless machine, JavaFX cannot open a window.

**`database is locked`**

Close other application instances or SQLite browser sessions. The application
sets a five-second busy timeout, but two writers can still conflict.

**Schema changes do not appear**

Stop the application, delete `data/hotel.db`, and restart. There is no migration
framework by design.

**VS Code shows stale Java errors**

Run **Java: Clean Java Language Server Workspace**, then reload the window. Make
sure the project was opened at the folder containing `pom.xml`.

**Path contains spaces**

The project path contains spaces on the original machine. Always quote paths in
shell commands; the Maven Wrapper and VS Code tasks handle this correctly.

---

## Academic note

This repository is a course project. The default credentials and sample data are
for demonstration only and must not be used for a real hotel deployment.
