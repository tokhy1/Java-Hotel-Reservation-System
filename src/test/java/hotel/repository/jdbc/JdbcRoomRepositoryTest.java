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

class JdbcRoomRepositoryTest {

    @TempDir
    Path tempDirectory;

    private String previousDbPath;
    private JdbcRoomRepository repository;

    @BeforeEach
    void setUp() {
        previousDbPath = System.getProperty("hotel.db.path");
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("rooms-test.db").toString());
        repository = new JdbcRoomRepository();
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
    void addsAndReadsAllRoomSubclassesPolymorphically() {
        Room single = new SingleRoom(105, 1, 90.00, RoomStatus.AVAILABLE);
        Room dbl = new DoubleRoom(205, 2, 130.00, RoomStatus.MAINTENANCE);
        Room suite = new Suite(305, 3, 250.00, RoomStatus.OCCUPIED);

        repository.add(single);
        repository.add(dbl);
        repository.add(suite);

        Room loadedSingle = repository.getById(105).orElseThrow();
        assertInstanceOf(SingleRoom.class, loadedSingle);
        assertEquals(RoomType.SINGLE, loadedSingle.getType());
        assertEquals(1, loadedSingle.getFloor());
        assertEquals(90.00, loadedSingle.getPricePerNight());
        assertEquals(RoomStatus.AVAILABLE, loadedSingle.getStatus());

        Room loadedDouble = repository.getById(205).orElseThrow();
        assertInstanceOf(DoubleRoom.class, loadedDouble);
        assertEquals(RoomType.DOUBLE, loadedDouble.getType());
        assertEquals(RoomStatus.MAINTENANCE, loadedDouble.getStatus());

        Room loadedSuite = repository.getById(305).orElseThrow();
        assertInstanceOf(Suite.class, loadedSuite);
        assertEquals(RoomType.SUITE, loadedSuite.getType());
        assertEquals(RoomStatus.OCCUPIED, loadedSuite.getStatus());
    }

    @Test
    void getAllReturnsInsertedRoomsOrderedByRoomNumber() {
        repository.add(new Suite(401, 4, 300.00, RoomStatus.AVAILABLE));
        repository.add(new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE));

        List<Room> rooms = repository.getAll();

        assertEquals(2, rooms.size());
        assertEquals(101, rooms.get(0).getRoomNumber());
        assertEquals(401, rooms.get(rooms.size() - 1).getRoomNumber());
    }

    @Test
    void getByIdReturnsEmptyWhenMissing() {
        Optional<Room> missing = repository.getById(9999);

        assertTrue(missing.isEmpty());
        assertTrue(repository.getById(0).isEmpty());
        assertTrue(repository.getById(-1).isEmpty());
    }

    @Test
    void updatesRoomTypePriceFloorAndStatus() {
        repository.add(new SingleRoom(106, 1, 85.00, RoomStatus.AVAILABLE));

        Room updated = new Suite(106, 4, 220.00, RoomStatus.MAINTENANCE);
        repository.update(updated);

        Room loaded = repository.getById(106).orElseThrow();
        assertInstanceOf(Suite.class, loaded);
        assertEquals(4, loaded.getFloor());
        assertEquals(220.00, loaded.getPricePerNight());
        assertEquals(RoomStatus.MAINTENANCE, loaded.getStatus());
    }

    @Test
    void deletesUnreferencedRoom() {
        repository.add(new SingleRoom(107, 1, 85.00, RoomStatus.AVAILABLE));

        repository.delete(107);

        assertTrue(repository.getById(107).isEmpty());
    }

    @Test
    void rejectsDuplicateRoomNumberAsStorageException() {
        repository.add(new SingleRoom(108, 1, 85.00, RoomStatus.AVAILABLE));

        assertThrows(StorageException.class,
                () -> repository.add(new DoubleRoom(108, 1, 110.00, RoomStatus.AVAILABLE)));
    }

    @Test
    void updateMissingRoomThrowsRecordNotFoundException() {
        Room missing = new SingleRoom(9999, 9, 100.00, RoomStatus.AVAILABLE);

        assertThrows(RecordNotFoundException.class, () -> repository.update(missing));
    }

    @Test
    void deleteMissingRoomThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class, () -> repository.delete(9999));
    }

    @Test
    void deleteReferencedRoomThrowsStorageExceptionDueToForeignKey() {
        Room room = new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE);
        repository.add(room);
        Customer customer = new Customer(
                0, "Alice Hassan", "01000000001", "alice@example.com", "A1234567", "Cairo");
        new JdbcCustomerRepository().add(customer);
        new JdbcReservationRepository().add(new Reservation(
                customer, room, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22)));

        assertThrows(StorageException.class, () -> repository.delete(101));
    }

    @Test
    void rejectsNullRoomOnAddAndUpdate() {
        assertThrows(InvalidInputException.class, () -> repository.add(null));
        assertThrows(InvalidInputException.class, () -> repository.update(null));
    }
}
