package hotel.service;

import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.Customer;
import hotel.model.DoubleRoom;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import hotel.repository.Repository;
import hotel.repository.jdbc.JdbcRoomRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomServiceTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2026, 12, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2026, 12, 12);

    @TempDir
    Path tempDirectory;

    private String previousDbPath;
    private InMemoryRepository<Reservation> reservationRepository;
    private RoomService roomService;
    private Admin admin;
    private Receptionist receptionist;

    @BeforeEach
    void setUp() {
        previousDbPath = System.getProperty("hotel.db.path");
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("room-service-test.db").toString());

        reservationRepository = new InMemoryRepository<>();
        roomService = new RoomService(new JdbcRoomRepository(), reservationRepository);

        admin = new Admin(1, "System Administrator", "0000000000",
                "admin@hotel.local", "admin");
        receptionist = new Receptionist(2, "Front Desk", "01000000001",
                "desk@hotel.local", "desk");

        Session.setCurrentUser(admin);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
        if (previousDbPath == null) {
            System.clearProperty("hotel.db.path");
        } else {
            System.setProperty("hotel.db.path", previousDbPath);
        }
    }

    @Test
    void adminCanAddAndReadBackRoomsWithCorrectSubclass() {
        roomService.addRoom(new SingleRoom(105, 1, 95.00, RoomStatus.AVAILABLE));
        roomService.addRoom(new DoubleRoom(205, 2, 140.00, RoomStatus.AVAILABLE));
        roomService.addRoom(new Suite(305, 3, 250.00, RoomStatus.MAINTENANCE));

        Room single = roomService.getRoom(105).orElseThrow();
        Room dbl = roomService.getRoom(205).orElseThrow();
        Room suite = roomService.getRoom(305).orElseThrow();

        assertInstanceOf(SingleRoom.class, single);
        assertInstanceOf(DoubleRoom.class, dbl);
        assertInstanceOf(Suite.class, suite);
        assertEquals(190.00, single.calculatePrice(2));
        assertEquals(336.00, dbl.calculatePrice(2));
        assertEquals(750.00, suite.calculatePrice(2));
    }

    @Test
    void rejectsDuplicateRoomNumber() {
        roomService.addRoom(new SingleRoom(110, 1, 90.00, RoomStatus.AVAILABLE));

        DuplicateRecordException exception = assertThrows(DuplicateRecordException.class,
                () -> roomService.addRoom(new DoubleRoom(110, 1, 120.00, RoomStatus.AVAILABLE)));

        assertTrue(exception.getMessage().contains("110"));
    }

    @Test
    void rejectsInvalidRoomNumberAndPrice() {
        assertThrows(InvalidInputException.class,
                () -> new SingleRoom(0, 1, 80.00, RoomStatus.AVAILABLE));
        assertThrows(InvalidInputException.class,
                () -> new Suite(309, 3, 0.0, RoomStatus.AVAILABLE));
        assertThrows(InvalidInputException.class,
                () -> new DoubleRoom(209, 2, -50.0, RoomStatus.AVAILABLE));
        assertThrows(InvalidInputException.class, () -> roomService.addRoom(null));
        assertThrows(InvalidInputException.class, () -> roomService.updateRoom(null));
        assertThrows(InvalidInputException.class, () -> roomService.getRoom(0));
        assertThrows(InvalidInputException.class, () -> roomService.deleteRoom(0));
    }

    @Test
    void updatesExistingRoom() {
        roomService.addRoom(new SingleRoom(111, 1, 80.00, RoomStatus.AVAILABLE));

        Room updated = new SingleRoom(111, 1, 105.00, RoomStatus.MAINTENANCE);
        roomService.updateRoom(updated);

        Room loaded = roomService.getRoom(111).orElseThrow();
        assertEquals(105.00, loaded.getPricePerNight());
        assertEquals(RoomStatus.MAINTENANCE, loaded.getStatus());
    }

    @Test
    void updateRoomRejectsMaintenanceForCheckedInReservation() {
        Room occupied = new SingleRoom(117, 1, 90.00, RoomStatus.OCCUPIED);
        roomService.addRoom(occupied);
        Customer customer = new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
        reservationRepository.seed(21, new Reservation(
                21, customer, occupied, CHECK_IN, CHECK_OUT,
                ReservationStatus.CHECKED_IN, 180.00));

        Room maintenance = new SingleRoom(117, 1, 90.00, RoomStatus.MAINTENANCE);

        assertThrows(InvalidOperationException.class,
                () -> roomService.updateRoom(maintenance));
        assertEquals(RoomStatus.OCCUPIED,
                roomService.getRoom(117).orElseThrow().getStatus());
    }

    @Test
    void updateRoomRejectsAvailableForCheckedInReservation() {
        Room occupied = new DoubleRoom(211, 2, 130.00, RoomStatus.OCCUPIED);
        roomService.addRoom(occupied);
        Customer customer = new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
        reservationRepository.seed(22, new Reservation(
                22, customer, occupied, CHECK_IN, CHECK_OUT,
                ReservationStatus.CHECKED_IN, 260.00));

        Room available = new DoubleRoom(211, 2, 130.00, RoomStatus.AVAILABLE);

        assertThrows(InvalidOperationException.class,
                () -> roomService.updateRoom(available));
        assertEquals(RoomStatus.OCCUPIED,
                roomService.getRoom(211).orElseThrow().getStatus());
    }

    @Test
    void updateAndDeleteMissingRoomThrowRecordNotFoundException() {
        Room missing = new Suite(999, 9, 300.00, RoomStatus.AVAILABLE);

        assertThrows(RecordNotFoundException.class, () -> roomService.updateRoom(missing));
        assertThrows(RecordNotFoundException.class, () -> roomService.deleteRoom(999));
        assertTrue(roomService.getRoom(999).isEmpty());
    }

    @Test
    void deletesAvailableUnreferencedRoom() {
        roomService.addRoom(new SingleRoom(112, 1, 85.00, RoomStatus.AVAILABLE));

        roomService.deleteRoom(112);

        assertTrue(roomService.getRoom(112).isEmpty());
    }

    @Test
    void blocksDeletingOccupiedRoom() {
        roomService.addRoom(new DoubleRoom(210, 2, 130.00, RoomStatus.OCCUPIED));

        InvalidOperationException exception = assertThrows(InvalidOperationException.class,
                () -> roomService.deleteRoom(210));

        assertTrue(exception.getMessage().toLowerCase().contains("occupied"));
        assertTrue(roomService.getRoom(210).isPresent());
    }

    @Test
    void blocksDeletingRoomReferencedByAnyReservation() {
        Room room = new SingleRoom(113, 1, 90.00, RoomStatus.AVAILABLE);
        roomService.addRoom(room);
        Customer customer = new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
        reservationRepository.seed(15, new Reservation(
                15, customer, room, CHECK_IN, CHECK_OUT,
                ReservationStatus.CANCELLED, 180.00));

        InvalidOperationException exception = assertThrows(InvalidOperationException.class,
                () -> roomService.deleteRoom(113));

        assertTrue(exception.getMessage().contains("15"));
        assertTrue(roomService.getRoom(113).isPresent());
    }

    @Test
    void receptionistIsBlockedFromMutationsButAllowedToReadAndSearch() {
        roomService.addRoom(new Suite(310, 3, 220.00, RoomStatus.AVAILABLE));
        Session.setCurrentUser(receptionist);

        assertThrows(UnauthorizedException.class,
                () -> roomService.addRoom(new SingleRoom(114, 1, 80.00, RoomStatus.AVAILABLE)));
        assertThrows(UnauthorizedException.class,
                () -> roomService.updateRoom(new Suite(310, 3, 250.00, RoomStatus.AVAILABLE)));
        assertThrows(UnauthorizedException.class,
                () -> roomService.deleteRoom(310));

        assertFalse(roomService.getAllRooms().isEmpty());
        assertTrue(roomService.getRoom(310).isPresent());
        assertTrue(roomService.searchRoom(310).isPresent());
        assertFalse(roomService.searchRoom(RoomType.SUITE).isEmpty());
        assertFalse(roomService.getRoomsByType(RoomType.SUITE).isEmpty());
        assertFalse(roomService.getRoomsByStatus(RoomStatus.AVAILABLE).isEmpty());
        assertFalse(roomService.getRoomsSortedByPrice().isEmpty());
        assertTrue(roomService.getRoomMap().containsKey(310));
        assertFalse(roomService.getAvailableRooms(CHECK_IN, CHECK_OUT).isEmpty());
    }

    @Test
    void emptySessionCannotReadOrMutateRooms() {
        Session.clear();

        assertThrows(UnauthorizedException.class, () -> roomService.getAllRooms());
        assertThrows(UnauthorizedException.class, () -> roomService.getRoom(101));
        assertThrows(UnauthorizedException.class, () -> roomService.searchRoom(101));
        assertThrows(UnauthorizedException.class, () -> roomService.searchRoom(RoomType.SINGLE));
        assertThrows(UnauthorizedException.class, () -> roomService.getRoomsByType(RoomType.SINGLE));
        assertThrows(UnauthorizedException.class, () -> roomService.getRoomsByStatus(RoomStatus.AVAILABLE));
        assertThrows(UnauthorizedException.class, () -> roomService.getRoomsSortedByPrice());
        assertThrows(UnauthorizedException.class, () -> roomService.getRoomMap());
        assertThrows(UnauthorizedException.class,
                () -> roomService.getAvailableRooms(CHECK_IN, CHECK_OUT));
        assertThrows(UnauthorizedException.class,
                () -> roomService.addRoom(new SingleRoom(115, 1, 80.00, RoomStatus.AVAILABLE)));
        assertThrows(UnauthorizedException.class, () -> roomService.deleteRoom(101));
    }

    @Test
    void filtersByTypeAndStatusAndSupportsOverloadedSearch() {
        roomService.addRoom(new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE));
        roomService.addRoom(new Suite(301, 3, 200.00, RoomStatus.AVAILABLE));
        roomService.addRoom(new Suite(311, 3, 240.00, RoomStatus.MAINTENANCE));

        List<Room> suites = roomService.getRoomsByType(RoomType.SUITE);
        assertEquals(2, suites.size());
        assertEquals(suites.size(), roomService.searchRoom(RoomType.SUITE).size());

        List<Room> maintenanceRooms = roomService.getRoomsByStatus(RoomStatus.MAINTENANCE);
        assertEquals(1, maintenanceRooms.size());
        assertEquals(311, maintenanceRooms.get(0).getRoomNumber());

        Optional<Room> foundByNumber = roomService.searchRoom(311);
        assertTrue(foundByNumber.isPresent());
        assertInstanceOf(Suite.class, foundByNumber.get());

        assertThrows(InvalidInputException.class, () -> roomService.getRoomsByType(null));
        assertThrows(InvalidInputException.class, () -> roomService.getRoomsByStatus(null));
        assertThrows(InvalidInputException.class, () -> roomService.searchRoom((RoomType) null));
    }

    @Test
    void sortsRoomsByPriceAscendingAndBuildsLookupMap() {
        roomService.addRoom(new SingleRoom(116, 1, 50.00, RoomStatus.AVAILABLE));
        roomService.addRoom(new Suite(312, 3, 500.00, RoomStatus.AVAILABLE));

        List<Room> sorted = roomService.getRoomsSortedByPrice();
        for (int index = 1; index < sorted.size(); index++) {
            assertTrue(sorted.get(index - 1).getPricePerNight()
                    <= sorted.get(index).getPricePerNight());
        }
        assertEquals(116, sorted.get(0).getRoomNumber());
        assertEquals(312, sorted.get(sorted.size() - 1).getRoomNumber());

        Map<Integer, Room> roomMap = roomService.getRoomMap();
        assertEquals(sorted.size(), roomMap.size());
        assertInstanceOf(Suite.class, roomMap.get(312));
        assertEquals(50.00, roomMap.get(116).getPricePerNight());
    }

    @Test
    void getAvailableRoomsExcludesMaintenanceAndOverlappingReservations() {
        Room room101 = new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE);
        Room room102 = new SingleRoom(102, 1, 80.00, RoomStatus.AVAILABLE);
        Room maintenanceRoom = new DoubleRoom(212, 2, 120.00, RoomStatus.MAINTENANCE);
        roomService.addRoom(room101);
        roomService.addRoom(room102);
        roomService.addRoom(maintenanceRoom);

        Customer customer = new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
        // Active reservation on room 101 for Dec 10..12
        reservationRepository.seed(1, new Reservation(
                1, customer, room101, CHECK_IN, CHECK_OUT,
                ReservationStatus.CONFIRMED, 160.00));
        // Cancelled reservation on room 102 for Dec 10..12 should NOT block availability
        reservationRepository.seed(2, new Reservation(
                2, customer, room102, CHECK_IN, CHECK_OUT,
                ReservationStatus.CANCELLED, 160.00));

        // Overlapping range Dec 11..13 -> room 101 excluded, maintenance 212 excluded, 102 included
        List<Room> overlapping = roomService.getAvailableRooms(
                LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 13));
        assertFalse(containsRoom(overlapping, 101));
        assertFalse(containsRoom(overlapping, 212));
        assertTrue(containsRoom(overlapping, 102));

        // Adjacent range Dec 12..14 -> room 101 IS available
        List<Room> adjacent = roomService.getAvailableRooms(
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 14));
        assertTrue(containsRoom(adjacent, 101));
        assertFalse(containsRoom(adjacent, 212));

        assertThrows(InvalidInputException.class,
                () -> roomService.getAvailableRooms(CHECK_OUT, CHECK_IN));
        assertThrows(InvalidInputException.class,
                () -> roomService.getAvailableRooms(CHECK_IN, CHECK_IN));
        assertThrows(InvalidInputException.class,
                () -> roomService.getAvailableRooms(null, CHECK_OUT));
    }

    private static boolean containsRoom(List<Room> rooms, int roomNumber) {
        return rooms.stream().anyMatch(room -> room.getRoomNumber() == roomNumber);
    }

    private static final class InMemoryRepository<T> implements Repository<T> {

        private final Map<Integer, T> store = new LinkedHashMap<>();
        private int nextId = 1;

        void seed(int id, T item) {
            store.put(id, item);
            nextId = Math.max(nextId, id + 1);
        }

        @Override
        public void add(T item) {
            store.put(nextId++, item);
        }

        @Override
        public List<T> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<T> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(T item) {
            throw new UnsupportedOperationException("RoomService never updates reservations.");
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }
}
