# Shared Contracts

This document fixes the contracts that all ten feature owners must follow. It
supports `PLAN.md` and does not replace it. If a contract must change, stop and
ask the project lead first.

---

## 1. Package map

| Package | Responsibility |
|---|---|
| `hotel` | Application entry point |
| `hotel.model` | Domain classes |
| `hotel.model.enums` | Shared enumerations |
| `hotel.auth` | Login, sessions, authorization |
| `hotel.repository` | `Repository<T>` contract |
| `hotel.repository.jdbc` | JDBC repositories and `DBConnection` |
| `hotel.service` | Business rules and permissions |
| `hotel.exception` | Custom runtime exceptions |
| `hotel.gui` | JavaFX views and shared alert helper |
| `hotel.util` | Validation and date utilities |

Allowed dependency direction:

```text
gui -> service -> repository -> jdbc -> SQLite
gui -> model
service -> model
repository -> model
```

Views must not import `java.sql`, `hotel.repository`, or
`hotel.repository.jdbc`. Services must not import `javafx.*`.

---

## 2. Enum values

These values are used by Java code, the GUI, and SQL `CHECK` constraints.

```java
Role:              ADMIN, RECEPTIONIST
Permission:        MANAGE_STAFF, MANAGE_ROOMS, MANAGE_CUSTOMERS,
                   MANAGE_RESERVATIONS, RECORD_PAYMENTS, MANAGE_PAYMENTS,
                   CHECK_IN_OUT, MANAGE_SERVICE_ORDERS, VIEW_DASHBOARD,
                   VIEW_REPORTS
RoomType:          SINGLE, DOUBLE, SUITE
RoomStatus:        AVAILABLE, OCCUPIED, MAINTENANCE
ReservationStatus: CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED
PaymentMethod:     CASH, CARD
```

Do not add, rename, or reorder values without approval. SQLite stores enum
values as their exact uppercase names.

---

## 3. Permission matrix

| Operation | Permission | Admin | Receptionist |
|---|---|:---:|:---:|
| Staff account CRUD | `MANAGE_STAFF` | Yes | No |
| Add/update/delete rooms | `MANAGE_ROOMS` | Yes | No |
| View rooms | authenticated session | Yes | Yes |
| Customer CRUD | `MANAGE_CUSTOMERS` | Yes | Yes |
| Reservation CRUD/cancel | `MANAGE_RESERVATIONS` | Yes | Yes |
| Record payment | `RECORD_PAYMENTS` | Yes | Yes |
| Correct/void payment | `MANAGE_PAYMENTS` | Yes | No |
| Check-in/check-out | `CHECK_IN_OUT` | Yes | Yes |
| Extra-service orders | `MANAGE_SERVICE_ORDERS` | Yes | Yes |
| Dashboard | `VIEW_DASHBOARD` | Yes | Yes |
| Revenue report | `VIEW_REPORTS` | Yes | No |

Read-only operations are allowed for any authenticated user unless a more
specific permission is listed. Every mutating service method must call
`AuthorizationService.check(...)` before changing data.

---

## 4. `Repository<T>`

```java
public interface Repository<T> {
    void add(T item);
    List<T> getAll();
    Optional<T> getById(int id);
    void update(T item);
    void delete(int id);
}
```

Rules:

- `getAll()` never returns `null`.
- `getById(...)` returns `Optional.empty()` when the record is absent.
- For `rooms`, the integer identifier is the room number.
- `add(...)` may populate the generated id on the passed model object after an
  `AUTOINCREMENT` insert.
- Repositories translate `SQLException` into `StorageException`.
- Repositories contain no permission checks and no business rules.
- All SQL uses `PreparedStatement`; all resources use try-with-resources.

Concrete repositories have a public no-argument constructor and use
`DBConnection.getConnection()`.

---

## 5. `DBConnection`

```java
public final class DBConnection {
    public static Connection getConnection() throws SQLException;
    public static void initialize() throws SQLException;
    public static String getDatabasePath();
}
```

- Default database: `data/hotel.db`.
- Test/tool override: `-Dhotel.db.path=<path>` or
  `System.setProperty("hotel.db.path", path)` before the first connection.
- The schema is loaded from the classpath at `/sql/schema.sql`; the Maven build
  copies the root `sql/` directory into the classpath.
- Every connection enables `PRAGMA foreign_keys = ON` and a 5000 ms busy
  timeout.
- There is no connection pool and no migration framework. Delete the database
  file during development when the schema changes.

---

## 6. Password contract

```java
public final class PasswordUtil {
    public static String generateSalt();
    public static String hashPassword(String password, String salt);
    public static boolean verifyPassword(String password, String salt, String storedHash);
}
```

- Salt: 16 bytes from `SecureRandom`, lower-case hexadecimal, 32 characters.
- Hash: SHA-256 over `salt + password` encoded as UTF-8, lower-case
  hexadecimal, 64 characters.
- Verification uses `MessageDigest.isEqual` for constant-time comparison.
- The default admin row in `schema.sql` uses the same format with a fixed salt.
- Plain-text passwords are never stored in a field, database column, log, or
  exception message.

Default account:

```text
username: admin
password: admin123
```

---

## 7. Session and authorization

```java
public final class Session {
    public static User getCurrentUser();
    public static void setCurrentUser(User user);
    public static void clear();
    public static User requireCurrentUser();
}
```

- `getCurrentUser()` may return `null` before login.
- `requireCurrentUser()` throws `UnauthorizedException` when no user is logged in.
- Logout calls `Session.clear()`.

```java
public final class AuthorizationService {
    public static void check(Permission permission);
    public static boolean hasPermission(Permission permission);
}
```

- `check(...)` throws `UnauthorizedException` when there is no session or the
  current role lacks the permission.
- GUI code may use `hasPermission(...)` to hide controls, but services must
  still call `check(...)`.

---

## 8. Validation and dates

```java
Validator.requireNotNull(value, fieldName)
Validator.requireNonBlank(value, fieldName)          // returns trimmed text
Validator.requireValidEmail(value, fieldName)
Validator.requireValidPhone(value, fieldName)
Validator.requireValidNationalId(value, fieldName)
Validator.requireValidUsername(value)
Validator.requireValidPassword(value)
Validator.requireValidCardLast4(value)
Validator.requirePositive(double, fieldName)
Validator.requireNonNegative(double, fieldName)
Validator.requirePositive(int, fieldName)
Validator.requireNonNegative(int, fieldName)
Validator.requireDateOrder(LocalDate checkIn, LocalDate checkOut)
```

All validation failures throw `InvalidInputException` with a user-readable
message.

```java
DateUtil.parseDate(String)             // ISO yyyy-MM-dd
DateUtil.formatDate(LocalDate)
DateUtil.parseDateTime(String)         // ISO, accepts a space separator
DateUtil.formatDateTime(LocalDateTime)
DateUtil.nightsBetween(LocalDate, LocalDate)
DateUtil.today()
DateUtil.isSameDay(LocalDateTime, LocalDate)
```

Reservation dates are `LocalDate`; payment dates are `LocalDateTime`. SQLite
columns store ISO-8601 text.

---

## 9. Model contracts

### 9.1 Shared rules

- All fields are private.
- Constructors accept all persisted fields; a new record may use id `0`.
- Getters and validated setters follow JavaBean naming.
- There is no setter for a plain-text password.
- Money uses `double`, rounded to two decimals by the model or service.
- `toString()` is overridden on the main model classes.
- `Person` and `User` are abstract.
- Validation failures throw `InvalidInputException`; invalid payment data
  throws `InvalidPaymentException` from `processPayment()`.

### 9.2 People and staff

```java
Customer(int id, String name, String phone, String email,
         String nationalId, String address)

Admin(int id, String name, String phone, String email,
      String username, String passwordHash, String salt)
Admin(int id, String name, String phone, String email, String username)

Receptionist(int id, String name, String phone, String email,
             String username, String passwordHash, String salt)
Receptionist(int id, String name, String phone, String email, String username)
```

- `User` exposes `getUsername()`, `setUsername(...)`, `getPasswordHash()`,
  `getSalt()`, `setCredentials(hash, salt)`, and `getRole()`.
- `User.setCredentials(hash, salt)` is the only way to store credentials.
- The constructors without a hash and salt create a new staff account whose
  credentials are set later by `UserService.addUser(...)`.
- `User.getPermissions()` returns `Set<Permission>`.
- `Admin` holds every permission. `Receptionist` holds only the permissions in
  section 3.

### 9.3 Rooms

```java
SingleRoom(int roomNumber, int floor, double pricePerNight, RoomStatus status)
DoubleRoom(int roomNumber, int floor, double pricePerNight, RoomStatus status)
Suite(int roomNumber, int floor, double pricePerNight, RoomStatus status)
```

- `Room` exposes `getRoomNumber()`, `setRoomNumber(...)`, `getFloor()`,
  `setFloor(...)`, `getPricePerNight()`, `setPricePerNight(...)`,
  `getStatus()`, `setStatus(...)`, and `getType()`.
- `Room.calculatePrice(int nights)` returns `double`:
  - `SingleRoom`: base price × nights.
  - `DoubleRoom`: base price × 1.20 × nights.
  - `Suite`: base price × 1.50 × nights.

### 9.4 Reservations

```java
Reservation(int id, Customer customer, Room room,
            LocalDate checkIn, LocalDate checkOut,
            ReservationStatus status, double totalPrice)

Reservation(Customer customer, Room room,
            LocalDate checkIn, LocalDate checkOut)
```

- The second constructor creates a `CONFIRMED` reservation and stores
  `room.calculatePrice(nights)` in `totalPrice`.
- `Reservation` stores the full `Customer` and `Room` objects. Repository code
  loads them by joining `customers` and `rooms`.
- Convenience getters `getCustomerId()` and `getRoomNumber()` return the stored
  identifiers.
- `getNights()` returns the positive night count.
- `setStayDates(checkIn, checkOut)` validates both dates together. Use it when
  both dates change; `setCheckIn(...)` and `setCheckOut(...)` also validate.
- `Reservation` stores the room charge only in `totalPrice`. The final bill is
  room charge plus service-order charges.

### 9.5 Payments

```java
CashPayment(int id, int reservationId, double amount,
            LocalDateTime paymentDate)
CashPayment(int reservationId, double amount, LocalDateTime paymentDate)

CardPayment(int id, int reservationId, double amount,
            LocalDateTime paymentDate, String cardLast4)
CardPayment(int reservationId, double amount,
            LocalDateTime paymentDate, String cardLast4)
```

- `Payment` exposes `getId()`, `setId(...)`, `getReservationId()`,
  `setReservationId(...)`, `getAmount()`, `setAmount(...)`, `getMethod()`,
  `getPaymentDate()`, and `setPaymentDate(...)`.
- The amount must be positive, the reservation id must be positive, and the
  payment date is required.
- `CardPayment` stores only `cardLast4`, which must be exactly four digits.
  `CashPayment` has no card field.
- `Payment.processPayment()` returns `void` and throws
  `InvalidPaymentException` when the payment data is invalid.

### 9.6 Extra services

```java
FoodService(double unitPrice)
LaundryService(double unitPrice)

ServiceOrder(int id, int reservationId, String serviceType,
             String itemName, int quantity, double charge)
ServiceOrder(int reservationId, String serviceType,
             String itemName, int quantity, double charge)
```

- `FoodService.TYPE` is `FOOD`; `LaundryService.TYPE` is `LAUNDRY`.
- `ExtraService` exposes `getServiceType()`, `getUnitPrice()`,
  `setUnitPrice(...)`, and `calculateCharge(int quantity)`.
- `calculateCharge(...)` uses the unit price held by the service object and
  rounds to two decimals.
- `ServiceOrder` exposes `getId()`, `setId(...)`, `getReservationId()`,
  `setReservationId(...)`, `getServiceType()`, `setServiceType(...)`,
  `getItemName()`, `setItemName(...)`, `getQuantity()`, `setQuantity(...)`,
  `getCharge()`, and `setCharge(...)`.
- A service order accepts only `FOOD` or `LAUNDRY`, a non-blank item name, a
  positive quantity, and a non-negative charge.

---

## 10. Service constructors and public methods

Services depend on `Repository<T>` interfaces, not concrete JDBC classes.

```java
AuthService(Repository<User> userRepository)
    User login(String username, String password)

UserService(Repository<User> userRepository)
    void addUser(User user, String plainPassword)
    void updateUser(User user)
    void resetPassword(int userId, String newPassword)
    List<User> getAllUsers()
    Optional<User> getUser(int userId)
    void deleteUser(int userId)

CustomerService(Repository<Customer> customerRepository,
                Repository<Reservation> reservationRepository)
    void addCustomer(Customer customer)
    void updateCustomer(Customer customer)
    void deleteCustomer(int customerId)
    List<Customer> getAllCustomers()
    Optional<Customer> getCustomer(int customerId)
    List<Customer> search(String text)

RoomService(Repository<Room> roomRepository,
            Repository<Reservation> reservationRepository)
    void addRoom(Room room)
    void updateRoom(Room room)
    void deleteRoom(int roomNumber)
    List<Room> getAllRooms()
    Optional<Room> getRoom(int roomNumber)
    List<Room> getAvailableRooms(LocalDate checkIn, LocalDate checkOut)
    List<Room> getRoomsByType(RoomType type)
    List<Room> getRoomsByStatus(RoomStatus status)
    List<Room> getRoomsSortedByPrice()
    Map<Integer, Room> getRoomMap()

ReservationService(Repository<Reservation> reservationRepository,
                    Repository<Room> roomRepository,
                    Repository<Customer> customerRepository)
    void addReservation(Reservation reservation)
    void updateReservation(Reservation reservation)
    void cancelReservation(int reservationId)
    List<Reservation> getAllReservations()
    Optional<Reservation> getReservation(int reservationId)
    boolean isRoomAvailable(int roomNumber, LocalDate checkIn, LocalDate checkOut)
    double calculateTotal(Room room, LocalDate checkIn, LocalDate checkOut)

PaymentService(Repository<Payment> paymentRepository,
               Repository<Reservation> reservationRepository,
               Repository<ServiceOrder> serviceOrderRepository)
    void recordPayment(Payment payment)
    void updatePayment(Payment payment)
    void voidPayment(int paymentId)
    List<Payment> getPaymentsByReservation(int reservationId)
    boolean isPaid(int reservationId)
    double getBalance(int reservationId)

StayService(Repository<Reservation> reservationRepository,
            Repository<Room> roomRepository,
            Repository<Payment> paymentRepository,
            Repository<ServiceOrder> serviceOrderRepository)
    void checkIn(int reservationId)
    void checkOut(int reservationId)
    double calculateFinalBill(int reservationId)

ReportService(Repository<Room> roomRepository,
              Repository<Reservation> reservationRepository,
              Repository<Payment> paymentRepository)
    Map<String, Long> getRoomCounts()
    List<Reservation> getTodayCheckIns()
    TreeMap<LocalDate, Double> getRevenuePerDay()
    double getOccupancyRate()

ServiceOrderService(Repository<ServiceOrder> serviceOrderRepository,
                    Repository<Reservation> reservationRepository)
    void addOrder(int reservationId, ExtraService service,
                  String itemName, int quantity)
    void updateQuantity(int orderId, int quantity)
    void removeOrder(int orderId)
    List<ServiceOrder> getOrdersByReservation(int reservationId)
    double calculateServiceTotal(int reservationId)
```

Feature owners may add private helpers. Any change to a public signature or
constructor above requires approval because other features compile against it.

---

## 11. Business-rule contracts

- Overlap: `newCheckIn < existingCheckOut && newCheckOut > existingCheckIn` for
  the same room, excluding `CANCELLED` reservations and excluding the
  reservation being updated.
- A room in `MAINTENANCE` cannot be booked. Physical room status does not
  replace the date-overlap check.
- Creating a reservation sets status `CONFIRMED` and stores
  `room.calculatePrice(nights)` in `totalPrice`.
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
- A reservation is paid when total payments are at least the final bill.
- Final bill = `reservation.totalPrice + sum(service_orders.charge)`.
- Customer and room deletion are blocked when any reservation references them.
- Dashboard occupancy rate = rooms with status `OCCUPIED` ÷ all rooms, returned
  as a value from `0.0` to `1.0`; return `0.0` when no rooms exist.
- Revenue per day groups successful payments by the date part of
  `payment_date` (a `LocalDateTime`). Voided payments are deleted and therefore
  excluded.

---

## 12. GUI conventions

GUI implementation is Phase B. Phase A services and repositories must not import
JavaFX or depend on view classes.

- JavaFX only; no FXML is required.
- `Main` starts the application and owns the primary `Stage`.
- `LoginView` is owned by Feature 1; `MainView` is owned by Feature 2.
- `MainView` provides navigation and hides menu items based on
  `Session.getCurrentUser().getPermissions()`.
- Feature views receive services through constructors. No static service
  locators and no direct repository access.
- Use `AlertHelper` for information, warning, error, and confirmation dialogs.
- Use style classes from `src/main/resources/css/style.css`.
- Keep database work on the JavaFX application thread unless a feature
  explicitly introduces background work.
- Every view catches custom runtime exceptions and shows a readable alert.

---

## 13. Error-handling contract

- Custom exceptions extend `RuntimeException`.
- Services throw them; views catch them; repositories wrap SQL failures in
  `StorageException`.
- Never return `null` for a collection or an optional lookup.
- Never swallow an exception silently. If a failure cannot be handled, report
  it with enough context to diagnose the problem.
