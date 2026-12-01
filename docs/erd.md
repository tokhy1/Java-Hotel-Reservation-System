# Entity Relationship Diagram

This diagram matches `sql/schema.sql`. It is the approved six-table schema for
the Hotel Reservation System.

```mermaid
erDiagram
    USERS {
        INTEGER id PK
        TEXT name
        TEXT phone
        TEXT email
        TEXT username
        TEXT password_hash
        TEXT salt
        TEXT role
    }

    CUSTOMERS {
        INTEGER id PK
        TEXT name
        TEXT phone
        TEXT email
        TEXT national_id
        TEXT address
    }

    ROOMS {
        INTEGER room_number PK
        TEXT type
        INTEGER floor
        REAL price_per_night
        TEXT status
    }

    RESERVATIONS {
        INTEGER id PK
        INTEGER customer_id FK
        INTEGER room_number FK
        TEXT check_in
        TEXT check_out
        TEXT status
        REAL total_price
    }

    PAYMENTS {
        INTEGER id PK
        INTEGER reservation_id FK
        REAL amount
        TEXT method
        TEXT payment_date
        TEXT card_last4
    }

    SERVICE_ORDERS {
        INTEGER id PK
        INTEGER reservation_id FK
        TEXT service_type
        TEXT item_name
        INTEGER quantity
        REAL charge
    }

    CUSTOMERS ||--o{ RESERVATIONS : places
    ROOMS ||--o{ RESERVATIONS : hosts
    RESERVATIONS ||--o{ PAYMENTS : receives
    RESERVATIONS ||--o{ SERVICE_ORDERS : includes
```

## Relationship rules

| Relationship | Cardinality | Foreign key | Delete behaviour |
|---|---|---|---|
| Customer → Reservation | One customer has many reservations; each reservation has one customer | `reservations.customer_id` | `ON DELETE RESTRICT` |
| Room → Reservation | One room has many reservations over time; each reservation has one room | `reservations.room_number` | `ON DELETE RESTRICT` |
| Reservation → Payment | One reservation has many payments; each payment has one reservation | `payments.reservation_id` | `ON DELETE CASCADE` |
| Reservation → Service order | One reservation has many service orders; each order has one reservation | `service_orders.reservation_id` | `ON DELETE CASCADE` |

`users` is deliberately independent of the reservation graph; the schema has no
“created by” audit columns.

## Constraints

- `users.username` is unique.
- `customers.national_id` is unique.
- `rooms.room_number` is the primary key.
- `users.role` is one of `ADMIN`, `RECEPTIONIST`.
- `rooms.type` is one of `SINGLE`, `DOUBLE`, `SUITE`.
- `rooms.status` is one of `AVAILABLE`, `OCCUPIED`, `MAINTENANCE`.
- `reservations.status` is one of `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`,
  `CANCELLED`.
- `payments.method` is one of `CASH`, `CARD`.
- `service_orders.service_type` is one of `FOOD`, `LAUNDRY`.
- `reservations.check_out > reservations.check_in`.
- `rooms.price_per_night > 0`, `payments.amount > 0`,
  `service_orders.quantity > 0`, and `service_orders.charge >= 0`.
- Card payments require exactly four digit characters in `card_last4`; cash
  payments require `card_last4` to be `NULL`.
- Foreign keys are enabled on every connection with
  `PRAGMA foreign_keys = ON`.

## Seed data

`schema.sql` seeds:

- The default administrator `admin` / `admin123` with the fixed password
  contract documented in `docs/contracts.md`.
- Five demonstration rooms.
- Two demonstration customers.
- One confirmed reservation and one checked-in reservation.
- One cash payment and one food service order.

The database file itself (`data/hotel.db`) is local and gitignored. The schema
is the committed source of truth.
