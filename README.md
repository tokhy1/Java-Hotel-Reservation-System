# Hotel Reservation System

A JavaFX desktop application for managing hotel rooms, customers, reservations,
payments, check-in/check-out, and extra services. Data is stored locally in
SQLite through JDBC, so no database server is required.

The approved technical plan is in [`PLAN.md`](PLAN.md). Shared contracts that
every feature must follow are in [`docs/contracts.md`](docs/contracts.md).

---

## Current status

The shared project foundation and domain contracts are complete:

- Maven project with JavaFX, SQLite JDBC, and JUnit 5 dependencies.
- Six-table SQLite schema with the default administrator and sample data.
- `DBConnection`, `Repository<T>`, shared validation/date utilities, custom
  exceptions, `AlertHelper`, shared CSS, and a placeholder `Main` window.
- All six shared enums and all seventeen domain models, including room price
  multipliers, payment validation, reservation dates, and service charges.
- `PasswordUtil`, `Session`, and `AuthorizationService`.
- 76 passing tests covering the database, schema, utilities, models, passwords,
  sessions, permissions, and payments.
- ERD and UML diagrams in [`docs/`](docs/).
- VS Code workspace settings, tasks, Maven wrapper, and helper scripts.

The ten feature repositories, services, and views are still intentionally empty.
Delivery is split into two phases:

- **Phase A (now):** each owner implements their repository, service, and tests.
  Every `hotel.gui` class stays empty.
- **Phase B (after all Phase A branches merge):** the team builds the GUI shell
  and views together, then captures screenshots and finishes the report.

The build must keep passing while features are added incrementally.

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

## New member quick start

If you have just cloned the repository, follow these steps before writing code.

### 1. Confirm the baseline

```powershell
git switch main
git pull --ff-only
.\scripts\verify-env.ps1
.\mvnw.cmd clean test
```

If the build or any test fails, stop and report it before changing files.

### 2. Read the project rules

Read these in order:

1. [`AGENTS.md`](AGENTS.md) — workflow, ownership, and definition of done.
2. [`PLAN.md`](PLAN.md) — approved requirements and architecture.
3. [`docs/contracts.md`](docs/contracts.md) — exact shared APIs and rules.
4. This README — setup and commands.
5. [`.agents/skills/`](.agents/skills) — shared AI-agent workflows, loaded when a
   task matches. Optional reading for humans.

### 3. Ask for your assignment

Tell the project lead which feature number and name you own and which branch you
will use. Do not guess your feature or branch. The full branch table is in
[`AGENTS.md`](AGENTS.md#0-start-here-member-onboarding).

### 4. Switch to your branch

All ten Phase A branches already exist on `origin`. Fetch and switch to yours:

```powershell
git fetch origin
git switch feature/06-reservations
git pull --ff-only
```

Only create the branch if it does not exist yet:

```powershell
git switch -c feature/06-reservations
```

### 5. Implement your Phase A work

Fill in only your feature's repository, service, and service tests. Leave every
`hotel.gui` class empty until Phase B. Run the suite often:

```powershell
.\mvnw.cmd clean test
```

Do not edit another member's feature files, the shared contracts, or any GUI
file without lead approval.

### 6. Commit, push, and open a pull request

```powershell
git status
git add <your-files>
git commit -m "feat(reservations): implement reservation workflow"
git push -u origin feature/06-reservations
```

Open a pull request into `main` with the repository template. At least one
teammate should review it before merging.

### Rules for every member

- Never work directly on `main` after the shared contract phase.
- Never force-push or rewrite another member's commits.
- Never commit `target/`, `data/*.db`, logs, screenshots of secrets, or
  plain-text passwords.
- If a shared contract must change, stop and ask the lead first.
- If you are blocked by another feature, coordinate with its owner instead of
  editing their files.

---

## Shared agent skills

The team's reusable AI-agent instructions are committed in
[`.agents/skills/`](.agents/skills). They are shared project tooling, not local
IDE state, so every member gets the same workflows after cloning.

| Skill | Use it when |
|---|---|
| `brainstorming` | Starting a new feature or design discussion. |
| `writing-plans` | Turning requirements into a multi-step plan. |
| `executing-plans` | Implementing an approved plan step by step. |
| `test-driven-development` | Writing a feature or bug fix test first. |
| `systematic-debugging` | Investigating a failing test or unexpected behavior. |
| `requesting-code-review` | Preparing work for review or reviewing a pull request. |
| `verification-before-completion` | Checking that work is really complete before claiming success. |
| `using-git-worktrees` | Isolating feature work in a separate worktree. |
| `find-skills` | Looking for an additional skill that may already exist. |
| `skill-creator` | Creating or improving a team skill. |

How to use them:

- In OpenCode, ask the agent to use a skill by name, for example
  `use test-driven-development before writing the service`. The agent can also
  load a skill automatically when the task matches its description.
- Humans can read any `SKILL.md` directly. Each skill is a short workflow with
  optional scripts and references.
- `.agents/skills/` is tracked. Do not add it to `.gitignore` and do not edit an
  installed skill by hand. Improve it with `skill-creator`, then commit the
  change with `chore(skills): ...`.
- `skills-lock.json` records where each skill came from and the installer's
  source hash. It is provenance metadata, not a local file checksum; leave it
  alone unless you intentionally add or update a skill.
- If a skill conflicts with `AGENTS.md`, `PLAN.md`, or `docs/contracts.md`, the
  project documents win.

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
- Only the default administrator (`admin` / `admin123`) is seeded; all
  operational tables (`rooms`, `customers`, `reservations`, `payments`,
  `service_orders`) start empty.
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
├── PLAN.md                    approved technical plan and work split
├── mvnw, mvnw.cmd             Maven Wrapper
├── .mvn/wrapper/              wrapper configuration
├── .vscode/                   shared editor settings, tasks, extensions
├── .github/                   pull-request template
├── .agents/skills/            shared OpenCode skills
├── skills-lock.json           skill sources and hashes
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

Each team member owns one feature end to end, but the work is delivered in two
phases. The shared models, enums, `PasswordUtil`, `Session`, and
`AuthorizationService` are already implemented on `main`.

| # | Feature | Phase A: repository + service | Phase B: view | Owner |
|---|---|---|---|---|
| 1 | Authentication | `AuthService` | `LoginView` | TBD |
| 2 | Authorization | none — `AuthorizationService` is done | `MainView` | TBD |
| 3 | Users | `UserService`, `JdbcUserRepository` | `UserView` | TBD |
| 4 | Customers | `CustomerService`, `JdbcCustomerRepository` | `CustomerView` | TBD |
| 5 | Rooms | `RoomService`, `JdbcRoomRepository` | `RoomView` | TBD |
| 6 | Reservations | `ReservationService`, `JdbcReservationRepository` | `ReservationView` | TBD |
| 7 | Payments | `PaymentService`, `JdbcPaymentRepository` | `PaymentView` | TBD |
| 8 | Check-in/out | `StayService` | `CheckInOutView` | TBD |
| 9 | Reports/dashboard | `ReportService` | `DashboardView` | TBD |
| 10 | Extra services | `ServiceOrderService`, `JdbcServiceOrderRepository` | `ExtraServiceView` | TBD |

Phase A order:

```text
Shared contracts (done) → Feature 3 user repository/service
→ Feature 1 AuthService → Features 4–10 in parallel
```

Feature 2 has no Phase A code. Its owner prepares the GUI integration plan or
helps with cross-cutting tests.

Phase B starts only after every Phase A branch is merged:

```text
feature/gui-integration → shell, login, navigation, shared CSS
→ feature/<number>-view branches → merge views one at a time
→ screenshots, report, presentation
```

One integrator should own `Main`, `LoginView`, `MainView`, navigation, and
`style.css`. Feature owners implement their own view files. Merge views one at a
time and run the full test suite after each merge.

---

## Git workflow

The initial foundation and the shared domain-contract phase are committed to
`main` so the team has a working starting point. After that:

1. Never commit or push feature work directly to `main`.
2. Create one branch per feature or fix:
   - Phase A: `feature/01-authentication` … `feature/10-extra-services`
   - Phase B shell: `feature/gui-integration`
   - Phase B views: `feature/01-view` … `feature/10-view`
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
9. Merge Phase A branches one at a time into `main` and run
   `.\mvnw.cmd clean test` after each merge. Do not merge all feature branches in
   one operation. Phase B starts from the merged result.

Remote:

```text
https://github.com/tokhy1/Java-Hotel-Reservation-System.git
```

---

## Testing expectations

The current suite has 76 passing tests. It covers:

- Database creation and all six tables.
- Foreign keys enabled on every connection.
- Schema columns and constraints.
- Default administrator hash.
- Default administrator hash and empty operational tables on fresh initialization.
- `Validator` and `DateUtil`.
- Shared enums and model validation.
- Room price multipliers for single, double, and suite rooms.
- Reservation nights and date validation.
- Cash/card payment validation and money rounding.
- Food/laundry charges and service-order validation.
- Password hashing and verification.
- Session and role-permission checks.

In Phase A, every feature owner must add service-level tests for their business
rules, using a temporary database. Tests must not depend on the developer's
`data/hotel.db`. Minimum cases to cover:

- Duplicate usernames and national IDs are rejected.
- Room overlap logic accepts non-overlapping dates and rejects overlaps.
- Reservation totals use the correct polymorphic room price.
- Payment cannot exceed the outstanding balance.
- Check-in/check-out reject invalid status transitions.
- Service orders calculate charges correctly.
- Unauthorized roles are blocked at the service layer.

Do not add JavaFX control tests in Phase A. Phase B adds manual GUI checks and
screenshots after the views are wired. Run the full suite before calling either
phase complete.

---

## Documentation

| Document | Purpose |
|---|---|
| [`PLAN.md`](PLAN.md) | Approved requirements, architecture, schema, and work split |
| [`docs/contracts.md`](docs/contracts.md) | Enum values, permissions, APIs, and shared rules |
| [`docs/erd.md`](docs/erd.md) | Entity relationship diagram and constraints |
| [`docs/uml.md`](docs/uml.md) | Domain, repository/service, GUI, and exception diagrams |
| [`AGENTS.md`](AGENTS.md) | Team and AI-agent working rules |

Screenshots for the final report go in `screenshots/`. They are captured in
Phase B after the GUI is wired. Each member captures their own feature.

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
