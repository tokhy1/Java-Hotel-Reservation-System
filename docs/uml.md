# UML Class Diagrams

These diagrams describe the approved class design in `PLAN.md`. The project is
split into several views of the same model so the diagrams remain readable.

---

## 1. Domain model

```mermaid
classDiagram
    direction LR

    class Person {
        <<abstract>>
        -id: int
        -name: String
        -phone: String
        -email: String
        +getId() int
        +getName() String
        +getPhone() String
        +getEmail() String
        +setName(name: String) void
        +setPhone(phone: String) void
        +setEmail(email: String) void
        +toString() String
    }

    class Customer {
        -nationalId: String
        -address: String
        +getNationalId() String
        +getAddress() String
        +setNationalId(nationalId: String) void
        +setAddress(address: String) void
    }

    class User {
        <<abstract>>
        -username: String
        -passwordHash: String
        -salt: String
        -role: Role
        +getUsername() String
        +setUsername(username: String) void
        +getPasswordHash() String
        +getSalt() String
        +setCredentials(hash: String, salt: String) void
        +getRole() Role
        +getPermissions() Set~Permission~
    }

    class Admin {
        +getPermissions() Set~Permission~
    }

    class Receptionist {
        +getPermissions() Set~Permission~
    }

    class Room {
        <<abstract>>
        -roomNumber: int
        -floor: int
        -pricePerNight: double
        -status: RoomStatus
        +calculatePrice(nights: int) double
        +getRoomNumber() int
        +getFloor() int
        +getPricePerNight() double
        +getStatus() RoomStatus
        +getType() RoomType
        +setPricePerNight(price: double) void
        +setStatus(status: RoomStatus) void
    }

    class SingleRoom {
        +calculatePrice(nights: int) double
    }

    class DoubleRoom {
        +calculatePrice(nights: int) double
    }

    class Suite {
        +calculatePrice(nights: int) double
    }

    class Reservation {
        -id: int
        -customer: Customer
        -room: Room
        -checkIn: LocalDate
        -checkOut: LocalDate
        -status: ReservationStatus
        -totalPrice: double
        +getCustomer() Customer
        +getRoom() Room
        +getCustomerId() int
        +getRoomNumber() int
        +getCheckIn() LocalDate
        +getCheckOut() LocalDate
        +getNights() int
        +getStatus() ReservationStatus
        +setStayDates(checkIn: LocalDate, checkOut: LocalDate) void
        +setStatus(status: ReservationStatus) void
        +setTotalPrice(totalPrice: double) void
    }

    class Payment {
        <<abstract>>
        -id: int
        -reservationId: int
        -amount: double
        -method: PaymentMethod
        -paymentDate: LocalDateTime
        +getAmount() double
        +getMethod() PaymentMethod
        +getPaymentDate() LocalDateTime
        +setAmount(amount: double) void
        +setPaymentDate(paymentDate: LocalDateTime) void
        +processPayment() void
    }

    class CashPayment {
        +processPayment() void
    }

    class CardPayment {
        -cardLast4: String
        +getCardLast4() String
        +setCardLast4(cardLast4: String) void
        +processPayment() void
    }

    class ExtraService {
        <<abstract>>
        -serviceType: String
        -unitPrice: double
        +calculateCharge(quantity: int) double
        +getServiceType() String
        +getUnitPrice() double
        +setUnitPrice(unitPrice: double) void
    }

    class FoodService {
        +calculateCharge(quantity: int) double
    }

    class LaundryService {
        +calculateCharge(quantity: int) double
    }

    class ServiceOrder {
        -id: int
        -reservationId: int
        -serviceType: String
        -itemName: String
        -quantity: int
        -charge: double
        +getReservationId() int
        +getServiceType() String
        +getItemName() String
        +getQuantity() int
        +getCharge() double
        +setQuantity(quantity: int) void
        +setCharge(charge: double) void
    }

    class Role {
        <<enumeration>>
        ADMIN
        RECEPTIONIST
    }

    class Permission {
        <<enumeration>>
        MANAGE_STAFF
        MANAGE_ROOMS
        MANAGE_CUSTOMERS
        MANAGE_RESERVATIONS
        RECORD_PAYMENTS
        MANAGE_PAYMENTS
        CHECK_IN_OUT
        MANAGE_SERVICE_ORDERS
        VIEW_DASHBOARD
        VIEW_REPORTS
    }

    class RoomType {
        <<enumeration>>
        SINGLE
        DOUBLE
        SUITE
    }

    class RoomStatus {
        <<enumeration>>
        AVAILABLE
        OCCUPIED
        MAINTENANCE
    }

    class ReservationStatus {
        <<enumeration>>
        CONFIRMED
        CHECKED_IN
        CHECKED_OUT
        CANCELLED
    }

    class PaymentMethod {
        <<enumeration>>
        CASH
        CARD
    }

    Person <|-- Customer
    Person <|-- User
    User <|-- Admin
    User <|-- Receptionist
    Room <|-- SingleRoom
    Room <|-- DoubleRoom
    Room <|-- Suite
    Payment <|-- CashPayment
    Payment <|-- CardPayment
    ExtraService <|-- FoodService
    ExtraService <|-- LaundryService

    Customer "1" --> "*" Reservation : places
    Room "1" --> "*" Reservation : hosts
    Reservation "1" --> "*" Payment : receives
    Reservation "1" --> "*" ServiceOrder : includes
    ServiceOrder "*" --> "1" ExtraService : uses
    User --> Role
    User --> Permission : grants
    Room --> RoomType
    Room --> RoomStatus
    Reservation --> ReservationStatus
    Payment --> PaymentMethod
```

`ServiceOrder` stores the service type and final charge in the database; the
`ExtraService` association is the pricing model used by the service layer.

---

## 2. Repositories and services

```mermaid
classDiagram
    direction LR

    class Repository~T~ {
        <<interface>>
        +add(item: T) void
        +getAll() List~T~
        +getById(id: int) Optional~T~
        +update(item: T) void
        +delete(id: int) void
    }

    class DBConnection {
        +getConnection() Connection
        +initialize() void
        +getDatabasePath() String
    }

    class JdbcUserRepository
    class JdbcCustomerRepository
    class JdbcRoomRepository
    class JdbcReservationRepository
    class JdbcPaymentRepository
    class JdbcServiceOrderRepository

    class AuthService {
        +login(username: String, password: String) User
    }

    class PasswordUtil {
        +generateSalt() String
        +hashPassword(password: String, salt: String) String
        +verifyPassword(password: String, salt: String, hash: String) boolean
    }

    class Session {
        +getCurrentUser() User
        +setCurrentUser(user: User) void
        +clear() void
        +requireCurrentUser() User
    }

    class AuthorizationService {
        +check(permission: Permission) void
        +hasPermission(permission: Permission) boolean
    }

    class UserService
    class CustomerService
    class RoomService
    class ReservationService
    class PaymentService
    class StayService
    class ReportService
    class ServiceOrderService

    Repository <|.. JdbcUserRepository
    Repository <|.. JdbcCustomerRepository
    Repository <|.. JdbcRoomRepository
    Repository <|.. JdbcReservationRepository
    Repository <|.. JdbcPaymentRepository
    Repository <|.. JdbcServiceOrderRepository

    JdbcUserRepository ..> DBConnection : uses
    JdbcCustomerRepository ..> DBConnection : uses
    JdbcRoomRepository ..> DBConnection : uses
    JdbcReservationRepository ..> DBConnection : uses
    JdbcPaymentRepository ..> DBConnection : uses
    JdbcServiceOrderRepository ..> DBConnection : uses

    AuthService --> Repository : user data
    AuthService --> PasswordUtil
    AuthService --> Session
    AuthorizationService --> Session
    AuthorizationService --> Permission

    UserService --> Repository : users
    CustomerService --> Repository : customers and reservations
    RoomService --> Repository : rooms and reservations
    ReservationService --> Repository : reservations, rooms, customers
    PaymentService --> Repository : payments, reservations, services
    StayService --> Repository : reservations, rooms, payments, services
    ReportService --> Repository : rooms, reservations, payments
    ServiceOrderService --> Repository : service orders and reservations

    UserService ..> AuthorizationService : checks
    CustomerService ..> AuthorizationService : checks
    RoomService ..> AuthorizationService : checks
    ReservationService ..> AuthorizationService : checks
    PaymentService ..> AuthorizationService : checks
    StayService ..> AuthorizationService : checks
    ReportService ..> AuthorizationService : checks
    ServiceOrderService ..> AuthorizationService : checks
```

Every concrete repository implements `Repository<T>`. Services depend on the
repository contract, not on the JDBC classes, and enforce permissions through
`AuthorizationService`.

---

## 3. GUI layer

```mermaid
classDiagram
    direction LR

    class Main {
        <<JavaFX Application>>
        +start(stage: Stage) void
        +main(args: String[]) void
    }

    class MainView
    class LoginView
    class UserView
    class CustomerView
    class RoomView
    class ReservationView
    class PaymentView
    class CheckInOutView
    class DashboardView
    class ExtraServiceView
    class AlertHelper

    class AuthService
    class UserService
    class CustomerService
    class RoomService
    class ReservationService
    class PaymentService
    class StayService
    class ReportService
    class ServiceOrderService
    class Session
    class AuthorizationService

    Main --> LoginView
    Main --> MainView
    MainView --> UserView
    MainView --> CustomerView
    MainView --> RoomView
    MainView --> ReservationView
    MainView --> PaymentView
    MainView --> CheckInOutView
    MainView --> DashboardView
    MainView --> ExtraServiceView

    LoginView --> AuthService
    UserView --> UserService
    CustomerView --> CustomerService
    RoomView --> RoomService
    ReservationView --> ReservationService
    PaymentView --> PaymentService
    CheckInOutView --> StayService
    DashboardView --> ReportService
    ExtraServiceView --> ServiceOrderService

    MainView --> Session
    MainView --> AuthorizationService
    LoginView ..> AlertHelper
    UserView ..> AlertHelper
    CustomerView ..> AlertHelper
    RoomView ..> AlertHelper
    ReservationView ..> AlertHelper
    PaymentView ..> AlertHelper
    CheckInOutView ..> AlertHelper
    DashboardView ..> AlertHelper
    ExtraServiceView ..> AlertHelper
```

The GUI hides controls with `AuthorizationService.hasPermission(...)`, but
services still call `AuthorizationService.check(...)`.

---

## 4. Exception hierarchy

```mermaid
classDiagram
    RuntimeException <|-- InvalidLoginException
    RuntimeException <|-- UnauthorizedException
    RuntimeException <|-- DuplicateRecordException
    RuntimeException <|-- RoomNotAvailableException
    RuntimeException <|-- InvalidPaymentException
    RuntimeException <|-- InvalidOperationException
    RuntimeException <|-- RecordNotFoundException
    RuntimeException <|-- InvalidInputException
    RuntimeException <|-- StorageException
```

All custom exceptions are unchecked. Services throw them; views catch them and
show an alert through `AlertHelper`.

---

## 5. Class inventory

Shared contract classes (all enums and models, `PasswordUtil`, `Session`,
`AuthorizationService`, and all nine exceptions) are already implemented on
`main`. The owner column records the feature that owns the behavior. Phase A
implements the repository and service; Phase B implements the view and GUI
integration.

| Package | Planned classes / interfaces | Owner |
|---|---|---|
| `hotel` | `Main` | Shared foundation |
| `hotel.model` | `Person`, `Customer`, `User`, `Admin`, `Receptionist` | Feature 3 |
| `hotel.model` | `Room`, `SingleRoom`, `DoubleRoom`, `Suite` | Feature 5 |
| `hotel.model` | `Reservation` | Feature 6 |
| `hotel.model` | `Payment`, `CashPayment`, `CardPayment` | Feature 7 |
| `hotel.model` | `ExtraService`, `FoodService`, `LaundryService`, `ServiceOrder` | Feature 10 |
| `hotel.model.enums` | `Role`, `Permission` | Feature 2 |
| `hotel.model.enums` | `RoomType`, `RoomStatus` | Feature 5 |
| `hotel.model.enums` | `ReservationStatus` | Feature 6 |
| `hotel.model.enums` | `PaymentMethod` | Feature 7 |
| `hotel.auth` | `AuthService`, `PasswordUtil`, `Session` | Feature 1 |
| `hotel.auth` | `AuthorizationService` | Feature 2 |
| `hotel.repository` | `Repository` | Shared foundation |
| `hotel.repository.jdbc` | `DBConnection` | Shared foundation |
| `hotel.repository.jdbc` | `JdbcUserRepository` | Feature 3 |
| `hotel.repository.jdbc` | `JdbcCustomerRepository` | Feature 4 |
| `hotel.repository.jdbc` | `JdbcRoomRepository` | Feature 5 |
| `hotel.repository.jdbc` | `JdbcReservationRepository` | Feature 6 |
| `hotel.repository.jdbc` | `JdbcPaymentRepository` | Feature 7 |
| `hotel.repository.jdbc` | `JdbcServiceOrderRepository` | Feature 10 |
| `hotel.service` | `UserService` | Feature 3 |
| `hotel.service` | `CustomerService` | Feature 4 |
| `hotel.service` | `RoomService` | Feature 5 |
| `hotel.service` | `ReservationService` | Feature 6 |
| `hotel.service` | `PaymentService` | Feature 7 |
| `hotel.service` | `StayService` | Feature 8 |
| `hotel.service` | `ReportService` | Feature 9 |
| `hotel.service` | `ServiceOrderService` | Feature 10 |
| `hotel.gui` | `MainView` | Feature 2 / shared GUI |
| `hotel.gui` | `LoginView` | Feature 1 |
| `hotel.gui` | `UserView` | Feature 3 |
| `hotel.gui` | `CustomerView` | Feature 4 |
| `hotel.gui` | `RoomView` | Feature 5 |
| `hotel.gui` | `ReservationView` | Feature 6 |
| `hotel.gui` | `PaymentView` | Feature 7 |
| `hotel.gui` | `CheckInOutView` | Feature 8 |
| `hotel.gui` | `DashboardView` | Feature 9 |
| `hotel.gui` | `ExtraServiceView` | Feature 10 |
| `hotel.gui` | `AlertHelper` | Shared foundation |
| `hotel.util` | `Validator`, `DateUtil` | Shared foundation |
| `hotel.exception` | Nine custom exceptions | Shared foundation |
