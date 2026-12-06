# AGENTS.md

Working rules for everyone — human or AI — contributing to the Hotel Reservation
System.

Read these files before changing code:

1. [`PLAN.md`](PLAN.md) — approved requirements, architecture, schema, and work
   split. It is the single source of truth.
2. [`docs/contracts.md`](docs/contracts.md) — exact shared APIs, enum values,
   permissions, and cross-feature rules.
3. This file — workflow, ownership, and definition of done.

If a request conflicts with `PLAN.md` or `docs/contracts.md`, stop and ask the
project lead. Do not silently redesign the project.

---

## 0. Start here: member onboarding

Before editing, read `AGENTS.md`, `PLAN.md`, `docs/contracts.md`, and
`README.md`, and load the matching skill from `.agents/skills/` when the task
calls for one. Then ask the member these questions and wait for the answers:

1. Which feature number and name are you responsible for?
2. Which branch are you using or creating?
3. Are you starting new work, continuing existing work, fixing a bug, or
   reviewing someone else's work?
4. Have you pulled the latest `main`?
5. Do you know which files you own and which shared files you must not edit?

Do not guess the feature or branch. If the member does not know, show the
ownership map in section 3 and the branch table below.

| Feature | Branch |
|---|---|
| 1 Authentication | `feature/01-authentication` |
| 2 Authorization | `feature/02-authorization` |
| 3 Users | `feature/03-users` |
| 4 Customers | `feature/04-customers` |
| 5 Rooms | `feature/05-rooms` |
| 6 Reservations | `feature/06-reservations` |
| 7 Payments | `feature/07-payments` |
| 8 Check-in/out | `feature/08-check-in-out` |
| 9 Reports/dashboard | `feature/09-reports-dashboard` |
| 10 Extra services | `feature/10-extra-services` |

Fixes use `fix/<short-name>`, documentation uses `docs/<short-name>`, and
shared setup uses `chore/<short-name>`.

The table lists the **Phase A** branch for repository and service work. GUI work
is deferred to **Phase B**: use `feature/gui-integration` for `Main`,
`LoginView`, `MainView`, navigation, and shared CSS, and
`feature/<number>-view` for an individual view file.

After the answers:

1. Run `git status` and `git branch --show-current`.
2. If the member is on `main`, create or switch to the correct branch before
   editing. If the branch already exists, fetch it instead of creating a
   duplicate.
3. Run `.\mvnw.cmd clean test` to establish the baseline.
4. Confirm the owned files from section 3.
5. In Phase A, implement only that feature's repository, service, and tests.
   Leave every `hotel.gui` class empty until Phase B.
6. Stop and ask the lead if the work touches shared contracts, the schema,
   dependencies, or another member's feature.

The shared domain contracts are already on `main`. Do not change public model,
repository, or authentication signatures without lead approval.

### Shared agent skills

The team's reusable agent workflows are tracked in `.agents/skills/` and listed
in `skills-lock.json`. They are shared project tooling, not local state; never
gitignore or delete them.

- Use `brainstorming` before designing a new feature.
- Use `writing-plans` and `executing-plans` for multi-step work.
- Use `test-driven-development` before implementation and
  `systematic-debugging` before fixing a failure.
- Use `verification-before-completion` before claiming work is done.
- Use `requesting-code-review` before opening or reviewing a pull request.

Ask the agent to load a skill by name when the task matches. A skill never
overrides `AGENTS.md`, `PLAN.md`, or `docs/contracts.md`; if they conflict, the
project documents win.

---

## 1. Current phase

### Phase A — services and persistence

The shared foundation and the shared domain contracts are complete. Each feature
owner now implements only the repository, service, and service tests for their
feature. Every `hotel.gui` class stays empty.

Phase A order:

1. Feature 3: `JdbcUserRepository` and `UserService`.
2. Feature 1: `AuthService`.
3. Features 4–10 in parallel.
4. Feature 2 has no Phase A code because `AuthorizationService` is already done.
   That owner prepares the GUI integration or helps with cross-cutting tests.

### Phase B — GUI and integration

Phase B starts only after all Phase A branches are merged into `main`:

1. Create `feature/gui-integration`.
2. One integrator owns `Main`, `LoginView`, `MainView`, navigation, and shared
   CSS.
3. Each feature owner implements their own view file on a
   `feature/<number>-view` branch.
4. Merge views one at a time and run the full test suite after each merge.
5. Capture screenshots and finish the report and presentation.

Do not add business logic to another owner's feature files without explicit
coordination. Do not replace a feature skeleton with a different package or
class name.

The build must stay green after every change:

```powershell
.\mvnw.cmd clean test
```

---

## 2. Golden rules

1. **Never commit feature work directly to `main`.** The initial scaffold and
   the shared domain-contract phase are the only bootstrap exceptions. Use a
   branch and pull request for every feature afterwards.
2. **Never rewrite or force-push shared history.**
3. **Do not edit another member's feature without asking.** Shared foundation
   files may be changed only when the change is genuinely shared and reviewed.
4. **Do not change the approved architecture.** Views → services → repositories
   → SQLite. No shortcuts through the layers.
5. **Do not change the schema casually.** `sql/schema.sql` is the single source
   of truth. Schema changes require lead approval and updates to the ERD,
   contracts, repositories, and tests.
6. **Do not add dependencies without approval.** The approved stack is Java 17,
   JavaFX, SQLite JDBC, JUnit 5, and the Maven plugins in `pom.xml`.
7. **No plain-text passwords.** Never store, log, print, or return a password.
8. **No SQL string concatenation.** Use `PreparedStatement` for every query.
9. **No JavaFX imports in services or repositories. No `java.sql` imports in
   views.** Respect the layer boundaries.
10. **Do not swallow exceptions.** Convert SQL failures to `StorageException`,
    throw custom runtime exceptions from services, and show readable alerts in
    views.
11. **Do not commit generated files.** `target/`, `data/*.db`, logs, and local
    IDE state are ignored.
12. **Never invent requirements.** Ask instead of guessing when a business rule
    is unclear.

---

## 3. Ownership map

The shared domain-contract files (all enums and models, `PasswordUtil`,
`Session`, `AuthorizationService`, and all nine exceptions) are already
implemented on `main`. Phase A implements the repository and service; Phase B
implements the view.

| # | Feature | Owner | Phase A: repository + service | Phase B: view |
|---|---|---|---|---|
| 1 | Authentication | TBD | `AuthService` | `LoginView` |
| 2 | Authorization | TBD | none — `AuthorizationService` is done | `MainView` |
| 3 | Users | TBD | `UserService`, `JdbcUserRepository` | `UserView` |
| 4 | Customers | TBD | `CustomerService`, `JdbcCustomerRepository` | `CustomerView` |
| 5 | Rooms | TBD | `RoomService`, `JdbcRoomRepository` | `RoomView` |
| 6 | Reservations | TBD | `ReservationService`, `JdbcReservationRepository` | `ReservationView` |
| 7 | Payments | TBD | `PaymentService`, `JdbcPaymentRepository` | `PaymentView` |
| 8 | Check-in/out | TBD | `StayService` | `CheckInOutView` |
| 9 | Reports/dashboard | TBD | `ReportService` | `DashboardView` |
| 10 | Extra services | TBD | `ServiceOrderService`, `JdbcServiceOrderRepository` | `ExtraServiceView` |

Shared foundation files are owned by the project lead:

- `pom.xml`, `mvnw*`, `.mvn/`, `.gitignore`, `.gitattributes`, `.editorconfig`
- `.vscode/`, `.github/`, `scripts/`
- `.agents/skills/`, `skills-lock.json`
- `sql/schema.sql`
- `DBConnection`, `Repository<T>`
- `Validator`, `DateUtil`
- all nine exception classes
- `AlertHelper`, `style.css`, `Main`
- `README.md`, `AGENTS.md`, `docs/`

If a shared file needs a change, describe the reason in the pull request and ask
the lead to review it.

---

## 4. Implementation order

### Phase A — services and persistence

The shared enums, models, `PasswordUtil`, `Session`, and
`AuthorizationService` are done. Use this order:

1. Feature 3: `JdbcUserRepository` and `UserService`.
2. Feature 1: `AuthService`.
3. Features 4–10 in parallel, following `docs/contracts.md`.
4. Feature 2: no Phase A code. The owner prepares the GUI integration plan or
   helps with cross-cutting tests.

Reasons:

- Feature 1 needs a working user repository.
- Every mutating service needs `AuthorizationService`, which is already done.
- Features 8, 9, and 10 can start against repository interfaces and test with
  fakes before Features 5, 6, and 7 merge.
- Feature 10 needs a working `Reservation` and `JdbcReservationRepository` for
  final integration, but not for its first unit tests.

Do not introduce service-to-service cycles. If two services need the same rule,
move the rule to a shared helper or ask the lead to adjust the contract.

### Phase B — GUI and integration

After all Phase A branches are merged:

1. Create `feature/gui-integration` from `main`.
2. Build the shell: `Main`, `LoginView`, `MainView`, navigation, logout, and
   permission-based menu visibility.
3. Feature owners implement their view files on `feature/<number>-view`
   branches.
4. Merge views one at a time and run `.\mvnw.cmd clean test` after each merge.
5. Capture screenshots and finish the report and presentation.

---

## 5. Package and layer rules

| Package | May depend on | Must not depend on |
|---|---|---|
| `hotel.model` | `hotel.model.enums` | services, repositories, JavaFX, JDBC |
| `hotel.model.enums` | JDK | everything else |
| `hotel.auth` | models, `Repository<T>`, exceptions, util | JavaFX, `java.sql`, concrete JDBC repos |
| `hotel.repository` | models | services, JavaFX, JDBC |
| `hotel.repository.jdbc` | models, `Repository<T>`, `DBConnection`, exceptions | services, JavaFX |
| `hotel.service` | models, `Repository<T>`, `AuthorizationService`, exceptions, util | JavaFX, `java.sql`, concrete JDBC repos |
| `hotel.gui` | services, models, `AlertHelper`, JavaFX | `java.sql`, repositories, `DBConnection` |
| `hotel.util` | JDK, exceptions | services, repositories, JavaFX |
| `hotel.exception` | JDK | project code |

Services receive repository interfaces through constructors. Concrete JDBC
classes are wired only at the application entry point or in tests.

---

## 6. Coding standards

- Java 17 language level. Do not use preview features.
- Package names are lower-case; class names are PascalCase; methods and fields
  are camelCase.
- Four-space indentation, UTF-8, LF line endings, final newline.
- Keep fields private. Use getters and validated setters.
- Prefer `Optional<T>` for lookups that may be absent; never return `null` for
  collections or optionals.
- Use `LocalDate` for stay dates and `LocalDateTime` for payment timestamps.
- Money uses `double` and is rounded to two decimals at service boundaries.
- Every public class, method, and non-obvious block gets a short Javadoc or
  comment. Do not add noise comments that repeat the code.
- Override `toString()` on the main model classes for debugging.
- Use meaningful exception messages that a receptionist could read.
- No `System.out.println` in application code. Use alerts for users and tests
  for verification.
- No wildcard imports.
- No dead code or commented-out blocks in a pull request.

---

## 7. Database rules

- `sql/schema.sql` is the only schema definition.
- The schema is idempotent. Do not add a migration framework.
- To reset during development: stop the app, delete `data/hotel.db`, restart.
- Enable `PRAGMA foreign_keys = ON` on every connection. `DBConnection` already
  does this; do not create raw connections elsewhere.
- Use `DBConnection.getConnection()` in repositories.
- Use try-with-resources for every `Connection`, `PreparedStatement`, and
  `ResultSet`.
- Map SQL rows to model objects in the repository, not in services or views.
- Translate `SQLException` to `StorageException` with a useful message.
- `rooms.room_number` is the integer primary key. The `Repository<T>` id for a
  room is its room number.
- `add(...)` populates the generated id on the model object when the table uses
  `AUTOINCREMENT`.
- Do not store passwords, card numbers, or other secrets in logs or the
  database. Only the last four card digits may be stored.
- Do not add audit columns or new tables without lead approval.

Schema checklist for an approved change:

1. Update `sql/schema.sql`.
2. Update `docs/erd.md` and `docs/contracts.md`.
3. Update affected repository mappings.
4. Add or adjust schema tests.
5. Delete the local database and rerun `.\mvnw.cmd clean test`.

---

## 8. Authentication and authorization

- Password format: SHA-256 over `salt + password`, UTF-8, lower-case hex.
- Salt: 16 random bytes from `SecureRandom`, lower-case hex, 32 characters.
- Verify with `MessageDigest.isEqual`.
- Never implement a "remember password" or password logging feature.
- Lock a username for 30 seconds after three failed attempts. The counter is
  in memory and resets on successful login or application restart.
- `Session` stores the logged-in `User`. Logout must call `Session.clear()`.
- Every mutating service method calls `AuthorizationService.check(permission)`.
- GUI code may hide controls with `hasPermission(...)`, but hiding is not a
  security boundary.
- The default admin is `admin` / `admin123`. Do not create additional default
  accounts.

Permission matrix: see `docs/contracts.md` section 3. Do not invent permissions;
add one only with lead approval and update the matrix, enum, tests, and GUI.

---

## 9. Business rules that must not drift

- Overlap: `newCheckIn < existingCheckOut && newCheckOut > existingCheckIn` for
  the same room, ignoring `CANCELLED` reservations and the reservation being
  updated.
- A room in `MAINTENANCE` cannot be booked.
- Creating a reservation sets `CONFIRMED` and `totalPrice =
  room.calculatePrice(nights)`.
- Room price multipliers: Single ×1.00, Double ×1.20, Suite ×1.50.
- Cancellation is allowed only from `CONFIRMED`; it sets `CANCELLED`.
- Check-in is allowed only from `CONFIRMED`, requires the room not to be in
  `MAINTENANCE`, and rejects a room that another reservation is actively using.
  A stale `OCCUPIED` flag with no active checked-in stay is repaired; check-in
  sets `CHECKED_IN` and the room to `OCCUPIED`.
- Check-out is allowed only from `CHECKED_IN` and requires the final bill to be
  fully paid; it sets `CHECKED_OUT` and the room to `AVAILABLE`, except that a
  room in `MAINTENANCE` stays in `MAINTENANCE`.
- A checked-in reservation can change only its customer. Its room and stay
  dates are locked, and the stored room charge is preserved.
- A checked-in room cannot be changed to `AVAILABLE` or `MAINTENANCE` while the
  reservation is active.
- Extra-service orders can be added, updated, or removed only while the
  reservation is `CONFIRMED` or `CHECKED_IN`. Orders on inactive reservations
  are read-only.
- An administrator cannot change their own role. The last remaining
  administrator cannot be demoted or deleted.
- Payment amount must be positive and must not exceed the outstanding balance.
- Final bill = `reservation.totalPrice + sum(service_orders.charge)`.
- A reservation is paid when total payments cover the final bill.
- Deleting a customer or room is blocked when any reservation references it.
- Check-in/check-out status transitions are enforced; today's date is not a
  hard block. The GUI may warn.
- Service orders store `service_type`, `item_name`, `quantity`, and `charge`.
  The unit price is derived from the `ExtraService` pricing model; there is no
  `unit_price` column.

When in doubt, write the rule as a test first.

---

## 10. JavaFX rules

These rules apply in Phase B. Phase A must not add JavaFX code or edit view
classes.

- JavaFX only; no FXML requirement.
- `Main` owns the primary `Stage`.
- `LoginView` and `MainView` are wired by Features 1 and 2 in Phase B.
- Views receive services through constructors. No static service locators.
- Use `AlertHelper` for information, warning, error, and confirmation dialogs.
- Use style classes from `src/main/resources/css/style.css`; add reusable styles
  there instead of inline CSS.
- Keep database work on the JavaFX application thread unless a feature
  explicitly introduces background work.
- Catch custom runtime exceptions and show a readable alert; never let a stack
  trace reach the user.
- Do not block the UI with long loops. Foundation-scale data is small, but keep
  queries bounded.
- Do not hard-code colors or fonts in views when a shared style exists.
- Every view must be reachable from `MainView` and respect permissions.

---

## 11. Testing rules

- JUnit 5 only.
- Phase A verifies features through service and repository tests. Do not add
  JavaFX control tests in Phase A.
- Every feature adds tests for its service rules.
- Use a temporary database via `@TempDir` and the `hotel.db.path` system
  property. Never test against `data/hotel.db`.
- Tests must be deterministic: no dependency on today's date unless the rule is
  explicitly about today. Use fixed dates where possible.
- Prefer testing services with in-memory/fake repositories or temporary SQLite
  repositories. Do not test JavaFX controls unless UI testing is approved.
- Cover both the happy path and the rejection path.
- Run `.\mvnw.cmd clean test` before every commit and before requesting review.
- A feature is not complete while any test fails.
- Phase B adds manual GUI checks and screenshots after the views are wired.

Minimum test cases by feature:

| Feature | Required cases |
|---|---|
| 1 Authentication | correct login, wrong password, unknown user, lockout after three failures, successful login resets counter |
| 2 Authorization | each role's permission set, `check` throws for missing permission, no session throws |
| 3 Users | create, duplicate username rejected, update, reset password, cannot delete self |
| 4 Customers | create, duplicate national ID rejected, search, delete blocked by reservation |
| 5 Rooms | polymorphic prices, filters, sort, delete blocked when reserved |
| 6 Reservations | total price, overlap rejected, adjacent dates allowed, cancellation rules |
| 7 Payments | cash/card validation, overpayment rejected, paid status, void permission |
| 8 Check-in/out | valid transitions, invalid transitions, room status updates, final bill |
| 9 Reports | room counts, today's check-ins, revenue per day, occupancy |
| 10 Extra services | food/laundry charges, quantity update, remove order, service total |

---

## 12. Git workflow

### Bootstrap exception

The initial foundation commit and the shared domain-contract phase are on
`main` so everyone can clone a working project. After that, no direct feature
commits to `main`.

### Branches

```text
feature/<number>-<short-name>     Phase A repository/service work
feature/gui-integration           Phase B shell, navigation, and shared CSS
feature/<number>-view             Phase B individual view file
fix/<short-name>
docs/<short-name>
chore/<short-name>
```

Create from the latest `main`:

```powershell
git switch main
git pull
git switch -c feature/06-reservations
```

Merge Phase A branches one at a time into `main` and run
`.\mvnw.cmd clean test` after each merge. Do not merge all feature branches in
one operation. Phase B starts from the merged result.

### Commits

Use descriptive imperative messages:

```text
feat(rooms): add polymorphic price calculation
fix(auth): reset lockout counter after success
test(reservations): reject overlapping stays
docs(readme): document database reset
chore(build): pin Maven wrapper to 3.9.9
```

Keep each commit focused. Do not mix formatting-only changes with behavior
changes.

### Pull requests

Before opening a PR:

1. Rebase or merge the latest `main` into your branch.
2. Resolve conflicts carefully; preserve both features.
3. Run `.\mvnw.cmd clean test`.
4. Confirm no generated files or local databases are staged.
5. Describe what changed, how it was tested, and any contract impact.

Review checklist:

- [ ] Layer boundaries respected.
- [ ] Permissions checked in the service layer.
- [ ] Inputs validated with shared utilities.
- [ ] SQL parameterized and resources closed.
- [ ] Business rules match `docs/contracts.md`.
- [ ] Tests added and passing.
- [ ] No unrelated or generated files.
- [ ] No secrets, passwords, or card numbers.
- [ ] Documentation updated if a contract changed.

Never force-push `main` or a shared feature branch. Never delete another
member's branch or commits.

---

## 13. Definition of done

### Phase A — repository and service done

- The feature's repository and service classes exist and compile.
- Service-layer permission checks are present for every mutation.
- Validation and custom exceptions are used consistently.
- Tests cover the rules listed in section 11 and pass.
- No `hotel.gui` file or shared GUI file was changed.
- `.\mvnw.cmd clean test` passes on a clean checkout.
- The branch is pushed and reviewed.

### Phase B — feature done

- All Phase A criteria still pass.
- The view is implemented and reachable from `MainView`.
- GUI errors are handled with `AlertHelper`.
- The owner has captured screenshots for the report.
- The report and presentation are updated.
- `.\mvnw.cmd clean test` passes and the GUI has been checked manually.

---

## 14. Handoff report template

When finishing a feature or asking another member to continue, report:

```text
Feature:
Phase: A or B
Branch:
What is implemented:
Files added/changed:
Shared contracts touched:
How to test:
Test results:
Known limitations:
Screenshots: (Phase B)
Next step:
```

Do not claim a feature is complete without command output or a test result that
supports the claim.

---

## 15. Commands

```powershell
# Environment check
.\scripts\verify-env.ps1

# Build and test
.\mvnw.cmd clean test

# Run the JavaFX application
.\mvnw.cmd javafx:run

# Compile only
.\mvnw.cmd -q -DskipTests compile

# Check what will be committed
git status
git diff --stat
```

Maven Wrapper version: 3.9.9. Java: 17. JavaFX: 17.0.13. SQLite JDBC:
3.46.1.3. JUnit: 5.10.2.

---

## 16. Decision log

| Date | Decision | Status |
|---|---|---|
| Foundation | Six-table schema, SQLite, no server | Approved in `PLAN.md` |
| Foundation | Repository interface is `Repository<T>` with `add/getAll/getById/update/delete` | Approved |
| Foundation | Default admin uses fixed salt and documented SHA-256 contract | Approved |
| Foundation | Feature files start empty; feature owners implement them | Approved |
| Foundation | No migration framework; delete `data/hotel.db` to reset | Approved |
| Foundation | Customer/room deletion blocked by any reservation | Approved |
| Foundation | Check-in/out enforced by status only, not today's date | Approved |
| Foundation | Login lockout is in-memory, 3 failures, 30 seconds | Approved |
| Contract phase | Shared enums, models, `PasswordUtil`, `Session`, `AuthorizationService`, and contract tests live on `main` | Approved |
| Contract phase | Direct commits to `main` allowed for this phase only; future feature work uses branches | Approved |
| Onboarding | Agents ask for the member's feature and branch before editing | Approved |
| Delivery | GUI work deferred to Phase B after all repository/service branches merge | Approved |
| Delivery | Phase B uses `feature/gui-integration` and `feature/<number>-view` branches | Approved |
| 2026-12-07 | Check-out requires a fully paid bill; check-in repairs stale `OCCUPIED` status but rejects another active checked-in stay | Approved |

If a decision above is challenged, the project lead resolves it and updates
`docs/contracts.md` and this log. Do not change behavior silently.
