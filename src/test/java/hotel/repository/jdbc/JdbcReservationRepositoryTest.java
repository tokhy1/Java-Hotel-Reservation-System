package hotel.repository.jdbc;

import hotel.exception.InvalidInputException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.Customer;
import hotel.model.DoubleRoom;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcReservationRepositoryTest {

    @TempDir
    Path tempDirectory;

    private String previousDbPath;
    private JdbcReservationRepository repository;

    @BeforeEach
    void setUp() {
        previousDbPath = System.getProperty("hotel.db.path");
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("reservations-test.db").toString());
        repository = new JdbcReservationRepository();
    }

    @AfterEach
    void tearDown() {
        if (previousDbPath == null) {
            System.clearProperty("hotel.db.path");
        } else {
            System.setProperty("hotel.db.path", previousDbPath);
        }
    }

    @Test
    void addsAndReadsReservationWithJoinedCustomerAndRoom() {
        Customer customer = seededCustomer1();
        Room room = seededSuite301();
        Reservation reservation = new Reservation(
                customer, room,
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 23));

        repository.add(reservation);

        assertTrue(reservation.getId() > 0);
        Optional<Reservation> loaded = repository.getById(reservation.getId());
        assertTrue(loaded.isPresent());
        Reservation found = loaded.get();
        assertEquals(1, found.getCustomerId());
        assertEquals("Alice Hassan", found.getCustomer().getName());
        assertEquals(301, found.getRoomNumber());
        assertInstanceOf(Suite.class, found.getRoom());
        assertEquals(RoomType.SUITE, found.getRoom().getType());
        assertEquals(LocalDate.of(2026, 12, 20), found.getCheckIn());
        assertEquals(LocalDate.of(2026, 12, 23), found.getCheckOut());
        assertEquals(ReservationStatus.CONFIRMED, found.getStatus());
        assertEquals(900.00, found.getTotalPrice());
    }

    @Test
    void getAllReturnsSeededAndInsertedReservationsOrderedById() {
        Reservation added = new Reservation(
                seededCustomer2(), seededSingle102(),
                LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 27));
        repository.add(added);

        List<Reservation> all = repository.getAll();

        // Schema seeds 2 reservations (ids 1 and 2) plus the inserted one.
        assertEquals(3, all.size());
        assertEquals(1, all.get(0).getId());
        assertInstanceOf(SingleRoom.class, all.get(0).getRoom());
        assertEquals(2, all.get(1).getId());
        assertInstanceOf(DoubleRoom.class, all.get(1).getRoom());
        assertEquals(added.getId(), all.get(2).getId());
    }

    @Test
    void getByIdReturnsEmptyWhenMissing() {
        assertTrue(repository.getById(9999).isEmpty());
        assertTrue(repository.getById(0).isEmpty());
        assertTrue(repository.getById(-1).isEmpty());
    }

    @Test
    void updatesExistingReservation() {
        Reservation reservation = new Reservation(
                seededCustomer1(), seededSingle102(),
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22));
        repository.add(reservation);

        reservation.setCustomer(seededCustomer2());
        reservation.setRoom(seededSuite301());
        reservation.setStayDates(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 8));
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setTotalPrice(900.00);
        repository.update(reservation);

        Reservation reloaded = repository.getById(reservation.getId()).orElseThrow();
        assertEquals(2, reloaded.getCustomerId());
        assertEquals(301, reloaded.getRoomNumber());
        assertEquals(LocalDate.of(2027, 1, 5), reloaded.getCheckIn());
        assertEquals(LocalDate.of(2027, 1, 8), reloaded.getCheckOut());
        assertEquals(ReservationStatus.CANCELLED, reloaded.getStatus());
        assertEquals(900.00, reloaded.getTotalPrice());
    }

    @Test
    void updateMissingReservationThrowsRecordNotFoundException() {
        Reservation missing = new Reservation(
                9999, seededCustomer1(), seededSingle102(),
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22),
                ReservationStatus.CONFIRMED, 160.00);

        assertThrows(RecordNotFoundException.class, () -> repository.update(missing));
    }

    @Test
    void deletesReservationById() {
        Reservation reservation = new Reservation(
                seededCustomer1(), seededSingle102(),
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22));
        repository.add(reservation);

        repository.delete(reservation.getId());

        assertTrue(repository.getById(reservation.getId()).isEmpty());
    }

    @Test
    void deleteMissingReservationThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class, () -> repository.delete(9999));
    }

    @Test
    void rejectsForeignKeyViolationAsStorageException() {
        Customer missingCustomer = new Customer(
                9999, "Ghost Guest", "01000009999", "ghost@example.com", "Z99999", "Nowhere");
        Reservation invalid = new Reservation(
                missingCustomer, seededSingle102(),
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22));

        assertThrows(StorageException.class, () -> repository.add(invalid));
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(InvalidInputException.class, () -> repository.add(null));
        assertThrows(InvalidInputException.class, () -> repository.update(null));
    }

    private static Customer seededCustomer1() {
        return new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
    }

    private static Customer seededCustomer2() {
        return new Customer(2, "Omar Ali", "01000000002",
                "omar@example.com", "B7654321", "Giza");
    }

    private static Room seededSingle102() {
        return new SingleRoom(102, 1, 80.00, RoomStatus.AVAILABLE);
    }

    private static Room seededSuite301() {
        return new Suite(301, 3, 200.00, RoomStatus.AVAILABLE);
    }
}
