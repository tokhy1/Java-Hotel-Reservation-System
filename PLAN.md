# Hotel Reservation System

**Technical Plan and Team Work Split**
Java Programming II – Final Project | Team 5

---

## 1. Project overview

The Hotel Reservation System is a Java desktop application that manages rooms, customers, reservations, and payments. It covers every requirement in the project brief, and it is split into ten features so that every team member writes, and can explain, real code.

| Item | Choice |
|---|---|
| Language | Java 17 |
| GUI | JavaFX |
| Database | SQLite through JDBC (`sqlite-jdbc` driver), no server to install |
| Build | Maven, one shared `pom.xml` |
| Version control | Git and GitHub |

| Brief requirement | How the project covers it |
|---|---|
| CRUD operations | Every data feature has create, read and search, update, and delete (Section 6) |
| Authentication | Login and logout, salted password hash, lockout after 3 failed attempts (Section 4) |
| Authorization | Role-based permissions, checked in the service layer and in the GUI (Section 4) |
| GUI (bonus) | A JavaFX view for every feature |
| Four OOP pillars | Inheritance, abstraction, polymorphism, and encapsulation (Section 3) |
| Classes, constructors, packages | Sections 3 and 11 |
| Collections | Section 7 |
| Exception handling | Section 8 |
| Deliverables | Source code, documentation, screenshots, presentation (Section 13) |

## 2. Architecture

The application has four layers. Each layer talks only to the one below it.

```
JavaFX views   →   Services   →   Repositories (JDBC)   →   SQLite
                 (rules and        (read and write
                  permissions)      data only)
```

- **Views** show screens and call services. They never touch the database.
- **Services** hold business rules and check permissions. They never import JavaFX.
- **Repositories** only read and write data, behind the `Repository<T>` interface.

## 3. Class design and the four OOP pillars

```
Person (abstract)               Room (abstract)
 ├── Customer                    ├── SingleRoom
 └── User (abstract)             ├── DoubleRoom
      ├── Admin                  └── Suite
      └── Receptionist
                                ExtraService (abstract)
Payment (abstract)               ├── FoodService
 ├── CashPayment                 └── LaundryService
 └── CardPayment
                                Plain classes: Reservation, ServiceOrder
```

| Pillar | How it is applied |
|---|---|
| Inheritance | The four hierarchies above. Shared fields and methods are written once in the parent class. |
| Abstraction | Abstract classes `Person`, `User`, `Room`, `Payment`, `ExtraService`; the `Repository<T>` interface; abstract methods `User.getPermissions()`, `Room.calculatePrice(int nights)`, `Payment.processPayment()`, `ExtraService.calculateCharge(int quantity)`. |
| Polymorphism | Each child overrides those methods. Code uses parent references: `Room room = new Suite(...)`, `Payment payment = new CardPayment(...)`. Room prices: Single = base price, Double = base + 20%, Suite = base + 50%. |
| Encapsulation | All fields are private, with getters and setters that validate (price above 0, valid email, check-out after check-in). There is no setter for a plain-text password. |

Every class has constructors, and the main classes override `toString()`.

## 4. Authentication and authorization

### 4.1 Authentication

1. `LoginView` has a username field and a password field. Empty input is rejected first.
2. The password is hashed with a random salt (SHA-256 through `MessageDigest`) and compared with the stored hash. Plain-text passwords are never stored.
3. After 3 failed attempts the login is locked for 30 seconds.
4. `Session` holds the logged-in user. Logout clears it and returns to the login screen.
5. A default admin account (`admin` / `admin123`) is created on first run and documented in the README.

### 4.2 Authorization

| Feature | Admin | Receptionist |
|---|---|---|
| Manage staff accounts | Yes | No |
| Add, update, delete rooms | Yes | View only |
| Customers | Yes | Yes |
| Create, update, cancel reservations | Yes | Yes |
| Record payments | Yes | Yes |
| Check-in, check-out, extra service orders | Yes | Yes |
| Dashboard counts | Yes | Yes |
| Revenue report | Yes | No |

Permissions are checked in two places. The GUI hides what a role cannot use, and the **service layer** calls `AuthorizationService.check(...)`, which throws `UnauthorizedException`. The service check is the one that truly blocks unauthorized access, even if the GUI is bypassed.

## 5. Database

All tables are defined in one file, `sql/schema.sql`, which is the single source of truth for the database.

| Table | Main columns | Keys |
|---|---|---|
| `users` | id, name, phone, email, username, password_hash, salt, role | PK id; unique username |
| `customers` | id, name, phone, email, national_id, address | PK id; unique national_id |
| `rooms` | room_number, type, floor, price_per_night, status | PK room_number |
| `reservations` | id, customer_id, room_number, check_in, check_out, status, total_price | PK id; FK customer, room |
| `payments` | id, reservation_id, amount, method, payment_date, card_last4 | PK id; FK reservation |
| `service_orders` | id, reservation_id, service_type, item_name, quantity, charge | PK id; FK reservation |

Every repository implements the same interface:

```java
public interface Repository<T> {
    void add(T item);
    List<T> getAll();
    Optional<T> getById(int id);
    void update(T item);
    void delete(int id);
}
```

Repositories use `PreparedStatement` for every query (never string concatenation) and `try-with-resources` to close connections.

## 6. CRUD and business rules

| Feature | Create | Read | Update | Delete |
|---|---|---|---|---|
| Customers | Register customer | List, search by name, phone, national ID | Edit details | Blocked if an active reservation exists |
| Rooms | Add room | List, filter by type and status, find available rooms | Change price or status | Blocked if the room is booked |
| Reservations | Book room (overlap check) | List, search by customer or date | Change dates or room | Cancel reservation |
| Payments | Record payment | List by reservation | Correct amount (Admin) | Void (Admin) |
| Users | Add staff account | List | Edit, reset password | Delete (not yourself) |
| Extra services | Add food or laundry order | List by reservation | Change quantity | Remove order |

**Business rules**

- Two bookings of the same room overlap when `newCheckIn < existingCheckOut` and `newCheckOut > existingCheckIn`. Overlaps are rejected.
- Total price = `room.calculatePrice(nights)`, the polymorphic price of the room type.
- Check-in sets the room to OCCUPIED and is rejected while another guest is actively checked in. Check-out sets it to AVAILABLE and requires the final bill to be fully paid.
- Final bill = room price + extra service orders. A reservation is PAID when payments cover the final bill.

## 7. Java Collections

| Collection | Where | Why |
|---|---|---|
| `ArrayList<Customer / Room / Reservation>` | Lists loaded from the database | Ordered, easy to show in a table |
| `HashMap<Integer, Room>` | `RoomService` | Instant room lookup by number |
| `HashMap<String, User>` | `AuthService` | Find a user by username at login |
| `HashMap<String, Integer>` | `AuthService` | Count failed login attempts |
| `HashSet<String>` | `CustomerService`, `UserService` | Reject duplicate national IDs and usernames |
| `TreeMap<LocalDate, Double>` | `ReportService` | Revenue per day, sorted by date |
| `Optional<T>` | `Repository.getById` | A result that may be empty, no null |
| `Comparator` with `sort` | `RoomService` | Sort rooms by price |

## 8. Exception handling

All custom exceptions extend `RuntimeException`. Services throw them and views catch them and show an alert.

| Exception | Thrown when | Feature |
|---|---|---|
| `InvalidLoginException` | Wrong username or password, or login is locked | Authentication |
| `UnauthorizedException` | The role lacks the required permission | Authorization |
| `DuplicateRecordException` | National ID or username already exists | Customers |
| `RoomNotAvailableException` | The room is already booked for those dates | Reservations |
| `InvalidPaymentException` | Amount is invalid or exceeds the balance | Payments |
| `InvalidOperationException` | Check-in or check-out is not allowed in the current status | Check-in and check-out |
| `RecordNotFoundException`, `InvalidInputException`, `StorageException` | Missing record, invalid input, or a database error | Shared |

## 9. Work split

Each member owns one feature from top to bottom: its model classes, repository, service, and JavaFX view. Extra tasks are shared on top.

### 9.1 Features

| # | Feature | What it delivers | Main files |
|---|---|---|---|
| 1 | Authentication | Login, logout, input validation, salted hash, lockout after 3 failed attempts, user session | `AuthService`, `PasswordUtil`, `Session`, `InvalidLoginException`, `LoginView` |
| 2 | Authorization | Roles and permission table, one `check(...)` method every service calls, hiding menu items by role | `Permission`, `Role`, `AuthorizationService`, `UnauthorizedException` |
| 3 | Users | Staff accounts CRUD (Admin only), reset password | `Person`, `User`, `Admin`, `Receptionist`, `UserService`, `JdbcUserRepository`, `UserView` |
| 4 | Customers | Customer CRUD, search, no duplicate national ID | `Customer`, `CustomerService`, `JdbcCustomerRepository`, `DuplicateRecordException`, `CustomerView` |
| 5 | Rooms | Room CRUD, price per room type, filter and sort | `Room`, `SingleRoom`, `DoubleRoom`, `Suite`, `RoomType`, `RoomStatus`, `RoomService`, `JdbcRoomRepository`, `RoomView` |
| 6 | Reservations | Create, update, cancel, availability and overlap check, total price | `Reservation`, `ReservationStatus`, `ReservationService`, `JdbcReservationRepository`, `RoomNotAvailableException`, `ReservationView` |
| 7 | Payments | Record and view cash and card payments, paid or unpaid status | `Payment`, `CashPayment`, `CardPayment`, `PaymentMethod`, `PaymentService`, `JdbcPaymentRepository`, `InvalidPaymentException`, `PaymentView` |
| 8 | Check-in and check-out | Check in (room occupied), check out (room available), final bill | `StayService`, `InvalidOperationException`, `CheckInOutView` |
| 9 | Reports and dashboard | Room counts, today's check-ins, revenue per day, occupancy (read only) | `ReportService`, `DashboardView` |
| 10 | Extra services (food, laundry) | Food and laundry items and orders added to a reservation | `ExtraService`, `FoodService`, `LaundryService`, `ServiceOrder`, `ServiceOrderService`, `JdbcServiceOrderRepository`, `ExtraServiceView` |

### 9.2 Additional tasks

| Additional task | Output |
|---|---|
| Presentation | One slide per pillar, one slide for collections, and the demo order |
| Project documentation | Overview, features, roles table, UML, ERD, screenshots, test cases |
| ERD diagram | Tables and relationships that match `schema.sql` |
| UML class diagram | All classes, inheritance, and interfaces, matching the final code |
| SQL and schema | `sql/schema.sql` with tables, keys, the default admin, and sample data |
| GUI (JavaFX and other libraries) | JavaFX and `sqlite-jdbc` setup in the build, `MainView` with navigation and role-based menu, shared style file and alert helper |
| GitHub | Repository, branch rules, project skeleton, merging, and a run check after every merge |
| Screenshots (everyone) | Each member screenshots their own feature |

## 10. Project structure

```
HotelReservationSystem/
├── pom.xml
├── README.md                   how to run, default login
├── .gitignore
├── sql/schema.sql
├── docs/                       report, UML, ERD, presentation
├── screenshots/
└── src/main/java/hotel/
    ├── Main.java
    ├── model/
    │   ├── Person, Customer, User, Admin, Receptionist
    │   ├── Room, SingleRoom, DoubleRoom, Suite
    │   ├── Reservation
    │   ├── Payment, CashPayment, CardPayment
    │   ├── ExtraService, FoodService, LaundryService, ServiceOrder
    │   └── enums/  Role, Permission, RoomType, RoomStatus,
    │               ReservationStatus, PaymentMethod
    ├── auth/       AuthService, PasswordUtil, Session,
    │               AuthorizationService
    ├── repository/
    │   ├── Repository
    │   └── jdbc/   DBConnection, JdbcUserRepository,
    │               JdbcCustomerRepository, JdbcRoomRepository,
    │               JdbcReservationRepository, JdbcPaymentRepository,
    │               JdbcServiceOrderRepository
    ├── service/    UserService, CustomerService, RoomService,
    │               ReservationService, PaymentService, StayService,
    │               ReportService, ServiceOrderService
    ├── exception/  InvalidLoginException, UnauthorizedException,
    │               DuplicateRecordException, RoomNotAvailableException,
    │               InvalidPaymentException, InvalidOperationException,
    │               RecordNotFoundException, InvalidInputException,
    │               StorageException
    ├── gui/        MainView, LoginView, UserView, CustomerView,
    │               RoomView, ReservationView, PaymentView,
    │               CheckInOutView, DashboardView, ExtraServiceView
    └── util/       Validator, DateUtil
```

Every Java file starts with the package line that matches its folder, for example `package hotel.service;`.
