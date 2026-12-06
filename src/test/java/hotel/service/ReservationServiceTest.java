package hotel.service;

import hotel.auth.Session;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.RoomNotAvailableException;
import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.Customer;
import hotel.model.DoubleRoom;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationServiceTest {

    private InMemoryRepository<Reservation> reservationRepository;
    private InMemoryRoomRepository roomRepository;
    private InMemoryRepository<Customer> customerRepository;
    private ReservationService service;

    private Customer alice;
    private Customer omar;
    private Room single101;
    private Room double201;
    private Room suite301;

    @BeforeEach
    void setUp() {
        reservationRepository = new InMemoryRepository<>();
        roomRepository = new InMemoryRoomRepository();
        customerRepository = new InMemoryRepository<>();
        service = new ReservationService(
                reservationRepository, roomRepository, customerRepository);

        alice = new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
        omar = new Customer(2, "Omar Ali", "01000000002",
                "omar@example.com", "B7654321", "Giza");
        customerRepository.seed(alice.getId(), alice);
        customerRepository.seed(omar.getId(), omar);

        single101 = new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE);
        double201 = new DoubleRoom(201, 2, 100.00, RoomStatus.AVAILABLE);
        suite301 = new Suite(301, 3, 200.00, RoomStatus.AVAILABLE);
        roomRepository.add(single101);
        roomRepository.add(double201);
        roomRepository.add(suite301);

        Session.setCurrentUser(new Receptionist(
                2, "Front Desk", "01000000010", "desk@hotel.local", "desk"));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void createsValidReservationAndCalculatesPolymorphicTotal() {
        Reservation reservation = new Reservation(
                alice, double201,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 13));

        service.addReservation(reservation);

        assertTrue(reservation.getId() > 0);
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        // 3 nights * 100.00 * 1.20 (DoubleRoom multiplier) = 360.00
        assertEquals(360.00, reservation.getTotalPrice());
        assertEquals(1, service.getAllReservations().size());
    }

    @Test
    void calculatesTotalUsingRoomPolymorphism() {
        LocalDate in = LocalDate.of(2026, 6, 10);
        LocalDate out = LocalDate.of(2026, 6, 12);

        assertEquals(200.00, service.calculateTotal(single101, in, out));
        assertEquals(240.00, service.calculateTotal(double201, in, out));
        assertEquals(600.00, service.calculateTotal(suite301, in, out));
    }

    @Test
    void rejectsInvalidDatesAndMissingReferences() {
        Reservation missingCustomer = new Reservation(
                new Customer(99, "Ghost", "01000000099", "g@example.com", "G99999", null),
                single101, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12));
        Reservation missingRoom = new Reservation(
                alice, new SingleRoom(999, 9, 80.00, RoomStatus.AVAILABLE),
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12));

        assertThrows(InvalidInputException.class, () -> service.addReservation(null));
        assertThrows(InvalidInputException.class,
                () -> service.calculateTotal(single101,
                        LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 10)));
        assertThrows(RecordNotFoundException.class, () -> service.addReservation(missingCustomer));
        assertThrows(RecordNotFoundException.class, () -> service.addReservation(missingRoom));
    }

    @Test
    void rejectsRoomInMaintenance() {
        Room maintenanceRoom = new SingleRoom(105, 1, 90.00, RoomStatus.MAINTENANCE);
        roomRepository.add(maintenanceRoom);

        Reservation attempt = new Reservation(
                alice, maintenanceRoom,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12));

        assertFalse(service.isRoomAvailable(
                105, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12)));
        assertThrows(RoomNotAvailableException.class, () -> service.addReservation(attempt));
    }

    @Test
    void rejectsOverlappingReservationsForSameRoom() {
        service.addReservation(new Reservation(
                alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15)));

        Reservation overlap = new Reservation(
                omar, single101,
                LocalDate.of(2026, 6, 12), LocalDate.of(2026, 6, 17));

        assertFalse(service.isRoomAvailable(
                101, LocalDate.of(2026, 6, 12), LocalDate.of(2026, 6, 17)));
        assertThrows(RoomNotAvailableException.class, () -> service.addReservation(overlap));
    }

    @Test
    void allowsAdjacentDatesBeforeAndAfterExistingReservation() {
        service.addReservation(new Reservation(
                alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15)));

        Reservation after = new Reservation(
                omar, single101,
                LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 20));
        Reservation before = new Reservation(
                omar, single101,
                LocalDate.of(2026, 6, 5), LocalDate.of(2026, 6, 10));

        assertTrue(service.isRoomAvailable(
                101, LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 20)));
        assertTrue(service.isRoomAvailable(
                101, LocalDate.of(2026, 6, 5), LocalDate.of(2026, 6, 10)));

        service.addReservation(after);
        service.addReservation(before);
        assertEquals(3, service.getAllReservations().size());
    }

    @Test
    void cancelledReservationDoesNotBlockAvailability() {
        Reservation first = new Reservation(
                alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15));
        service.addReservation(first);
        service.cancelReservation(first.getId());

        assertEquals(ReservationStatus.CANCELLED,
                service.getReservation(first.getId()).orElseThrow().getStatus());
        assertTrue(service.isRoomAvailable(
                101, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15)));

        Reservation replacement = new Reservation(
                omar, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15));
        service.addReservation(replacement);
        assertEquals(ReservationStatus.CONFIRMED, replacement.getStatus());
    }

    @Test
    void cancellingNonConfirmedOrMissingReservationIsRejected() {
        assertThrows(RecordNotFoundException.class, () -> service.cancelReservation(999));

        Reservation checkedIn = new Reservation(
                0, alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12),
                ReservationStatus.CHECKED_IN, 200.00);
        reservationRepository.add(checkedIn);

        assertThrows(InvalidOperationException.class,
                () -> service.cancelReservation(checkedIn.getId()));
    }

    @Test
    void updatesReservationDatesAndRoomWithoutSelfConflict() {
        Reservation existing = new Reservation(
                alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15));
        service.addReservation(existing);

        // Extend stay on same room (overlaps with its own previous range, which must be allowed)
        existing.setStayDates(LocalDate.of(2026, 6, 12), LocalDate.of(2026, 6, 18));
        service.updateReservation(existing);
        assertEquals(600.00, service.getReservation(existing.getId()).orElseThrow().getTotalPrice());

        // Move to Suite for 2 nights -> 2 * 200 * 1.50 = 600.00
        existing.setRoom(suite301);
        existing.setStayDates(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 3));
        service.updateReservation(existing);

        Reservation reloaded = service.getReservation(existing.getId()).orElseThrow();
        assertEquals(301, reloaded.getRoomNumber());
        assertEquals(600.00, reloaded.getTotalPrice());
        assertTrue(service.isRoomAvailable(
                101, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 18)));
    }

    @Test
    void checkedInReservationRejectsRoomAndDateChanges() {
        Reservation checkedIn = new Reservation(
                0, alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12),
                ReservationStatus.CHECKED_IN, 200.00);
        reservationRepository.add(checkedIn);

        Reservation roomChange = new Reservation(
                checkedIn.getId(), omar, suite301,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12),
                ReservationStatus.CHECKED_IN, 200.00);
        assertThrows(InvalidOperationException.class,
                () -> service.updateReservation(roomChange));

        Reservation dateChange = new Reservation(
                checkedIn.getId(), omar, single101,
                LocalDate.of(2026, 6, 11), LocalDate.of(2026, 6, 13),
                ReservationStatus.CHECKED_IN, 200.00);
        assertThrows(InvalidOperationException.class,
                () -> service.updateReservation(dateChange));

        Reservation stored = service.getReservation(checkedIn.getId()).orElseThrow();
        assertEquals(101, stored.getRoomNumber());
        assertEquals(LocalDate.of(2026, 6, 10), stored.getCheckIn());
        assertEquals(LocalDate.of(2026, 6, 12), stored.getCheckOut());
    }

    @Test
    void checkedInReservationAllowsCustomerOnlyUpdateAndKeepsRoomCharge() {
        Reservation checkedIn = new Reservation(
                0, alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12),
                ReservationStatus.CHECKED_IN, 150.00);
        reservationRepository.add(checkedIn);

        Reservation customerChange = new Reservation(
                checkedIn.getId(), omar, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12),
                ReservationStatus.CHECKED_IN, 150.00);
        service.updateReservation(customerChange);

        Reservation stored = service.getReservation(checkedIn.getId()).orElseThrow();
        assertEquals(omar.getId(), stored.getCustomerId());
        assertEquals(101, stored.getRoomNumber());
        assertEquals(150.00, stored.getTotalPrice());
        assertEquals(ReservationStatus.CHECKED_IN, stored.getStatus());
    }

    @Test
    void updateRejectsOverlapWithAnotherReservationAndMissingOrCancelled() {
        Reservation first = new Reservation(
                alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 15));
        Reservation second = new Reservation(
                omar, single101,
                LocalDate.of(2026, 6, 16), LocalDate.of(2026, 6, 18));
        service.addReservation(first);
        service.addReservation(second);

        second.setStayDates(LocalDate.of(2026, 6, 14), LocalDate.of(2026, 6, 18));
        assertThrows(RoomNotAvailableException.class, () -> service.updateReservation(second));

        service.cancelReservation(first.getId());
        first.setStayDates(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 2));
        assertThrows(InvalidOperationException.class, () -> service.updateReservation(first));

        Reservation missing = new Reservation(
                999, alice, single101,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 2),
                ReservationStatus.CONFIRMED, 100.00);
        assertThrows(RecordNotFoundException.class, () -> service.updateReservation(missing));
    }

    @Test
    void returnsEmptyWhenReservationIsMissing() {
        assertTrue(service.getReservation(999).isEmpty());
    }

    @Test
    void enforcesSessionAndPermissionChecks() {
        Session.clear();
        Reservation sample = new Reservation(
                alice, single101,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12));

        assertThrows(UnauthorizedException.class, () -> service.getAllReservations());
        assertThrows(UnauthorizedException.class, () -> service.getReservation(1));
        assertThrows(UnauthorizedException.class,
                () -> service.isRoomAvailable(
                        101, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12)));
        assertThrows(UnauthorizedException.class,
                () -> service.calculateTotal(
                        single101, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12)));
        assertThrows(UnauthorizedException.class, () -> service.addReservation(sample));
        assertThrows(UnauthorizedException.class, () -> service.updateReservation(sample));

        Session.setCurrentUser(new User(
                99, "Guest Viewer", "01000000099", "view@hotel.local", "viewer",
                hotel.model.enums.Role.RECEPTIONIST) {
            @Override
            public Set<Permission> getPermissions() {
                return Set.of(Permission.VIEW_DASHBOARD);
            }
        });

        assertThrows(UnauthorizedException.class, () -> service.addReservation(sample));
        assertThrows(UnauthorizedException.class, () -> service.updateReservation(sample));
        assertThrows(UnauthorizedException.class, () -> service.cancelReservation(1));
        assertEquals(200.00, service.calculateTotal(
                single101, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12)));

        Session.setCurrentUser(new Admin(
                1, "Admin", "01000000000", "admin@hotel.local", "admin"));
        service.addReservation(sample);
        assertEquals(1, service.getAllReservations().size());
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
            if (item instanceof Reservation reservation) {
                int id = reservation.getId() > 0 ? reservation.getId() : nextId++;
                reservation.setId(id);
                store.put(id, item);
            }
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
            if (item instanceof Reservation reservation) {
                if (!store.containsKey(reservation.getId())) {
                    throw new RecordNotFoundException(
                            "Reservation #" + reservation.getId() + " was not found.");
                }
                store.put(reservation.getId(), item);
            }
        }

        @Override
        public void delete(int id) {
            if (store.remove(id) == null) {
                throw new RecordNotFoundException("Record #" + id + " was not found.");
            }
        }
    }

    private static final class InMemoryRoomRepository implements Repository<Room> {
        private final Map<Integer, Room> store = new LinkedHashMap<>();

        @Override
        public void add(Room item) {
            store.put(item.getRoomNumber(), item);
        }

        @Override
        public List<Room> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<Room> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(Room item) {
            store.put(item.getRoomNumber(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }
}
