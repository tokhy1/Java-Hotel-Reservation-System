package hotel.service;

import hotel.auth.Session;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.UnauthorizedException;
import hotel.model.CashPayment;
import hotel.model.Customer;
import hotel.model.Payment;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.ServiceOrder;
import hotel.model.SingleRoom;
import hotel.model.User;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.Role;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StayServiceTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2026, 12, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2026, 12, 12);

    private InMemoryReservationRepository reservationRepository;
    private InMemoryRoomRepository roomRepository;
    private InMemoryPaymentRepository paymentRepository;
    private InMemoryServiceOrderRepository serviceOrderRepository;
    private StayService stayService;

    private Reservation reservation;

    @BeforeEach
    void setUp() {
        reservationRepository = new InMemoryReservationRepository();
        roomRepository = new InMemoryRoomRepository();
        paymentRepository = new InMemoryPaymentRepository();
        serviceOrderRepository = new InMemoryServiceOrderRepository();
        stayService = new StayService(
                reservationRepository, roomRepository, paymentRepository, serviceOrderRepository);

        Receptionist receptionist = new Receptionist(
                2, "Front Desk", "01000000001", "desk@hotel.local", "desk");
        Customer alice = new Customer(
                1, "Alice Hassan", "01000000002", "alice@example.com", "A1234567", "Cairo");
        Room reservedRoom = new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE);
        Room storedRoom = new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE);
        roomRepository.seed(storedRoom);

        reservation = new Reservation(
                1, alice, reservedRoom, CHECK_IN, CHECK_OUT,
                ReservationStatus.CONFIRMED, 200.00);
        reservationRepository.seed(reservation);

        Session.setCurrentUser(receptionist);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static Customer anotherCustomer() {
        return new Customer(
                2, "Omar Ali", "01000000003", "omar@example.com", "B7654321", "Giza");
    }

    @Test
    void checkInMarksReservationCheckedInAndRoomOccupied() {
        stayService.checkIn(1);

        assertEquals(ReservationStatus.CHECKED_IN,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.OCCUPIED,
                roomRepository.getById(101).orElseThrow().getStatus());
        assertEquals(1, reservationRepository.updateCount);
        assertEquals(1, roomRepository.updateCount);
    }

    @Test
    void checkOutMarksReservationCheckedOutAndRoomAvailable() {
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.OCCUPIED);
        paymentRepository.add(new CashPayment(
                1, 1, 200.00, LocalDateTime.of(2026, 12, 12, 11, 0)));

        stayService.checkOut(1);

        assertEquals(ReservationStatus.CHECKED_OUT,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.AVAILABLE,
                roomRepository.getById(101).orElseThrow().getStatus());
        assertEquals(1, reservationRepository.updateCount);
        assertEquals(1, roomRepository.updateCount);
    }

    @Test
    void checkInRejectsRoomInMaintenance() {
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.MAINTENANCE);

        assertThrows(InvalidOperationException.class, () -> stayService.checkIn(1));

        assertEquals(ReservationStatus.CONFIRMED,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.MAINTENANCE,
                roomRepository.getById(101).orElseThrow().getStatus());
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void checkInRepairsStaleOccupiedRoomStatus() {
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.OCCUPIED);

        stayService.checkIn(1);

        assertEquals(ReservationStatus.CHECKED_IN,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.OCCUPIED,
                roomRepository.getById(101).orElseThrow().getStatus());
        assertEquals(1, reservationRepository.updateCount);
        assertEquals(1, roomRepository.updateCount);
    }

    @Test
    void checkInRejectsRoomOccupiedByAnotherActiveStay() {
        Reservation otherStay = new Reservation(
                2, anotherCustomer(), reservation.getRoom(), CHECK_IN, CHECK_OUT,
                ReservationStatus.CHECKED_IN, 200.00);
        reservationRepository.seed(otherStay);
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.OCCUPIED);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class, () -> stayService.checkIn(1));

        assertTrue(exception.getMessage().contains("reservation #2"));
        assertEquals(ReservationStatus.CONFIRMED,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(ReservationStatus.CHECKED_IN,
                reservationRepository.getById(2).orElseThrow().getStatus());
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void checkInRejectsAnotherActiveStayEvenWhenRoomStatusIsAvailable() {
        Reservation otherStay = new Reservation(
                2, anotherCustomer(), reservation.getRoom(), CHECK_IN, CHECK_OUT,
                ReservationStatus.CHECKED_IN, 200.00);
        reservationRepository.seed(otherStay);

        assertThrows(InvalidOperationException.class, () -> stayService.checkIn(1));

        assertEquals(ReservationStatus.CONFIRMED,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.AVAILABLE,
                roomRepository.getById(101).orElseThrow().getStatus());
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void checkOutPreservesMaintenanceStatus() {
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.MAINTENANCE);
        paymentRepository.add(new CashPayment(
                1, 1, 200.00, LocalDateTime.of(2026, 12, 12, 11, 0)));

        stayService.checkOut(1);

        assertEquals(ReservationStatus.CHECKED_OUT,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.MAINTENANCE,
                roomRepository.getById(101).orElseThrow().getStatus());
    }

    @Test
    void checkOutRejectsReservationsWithAnOutstandingBalance() {
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.OCCUPIED);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class, () -> stayService.checkOut(1));

        assertTrue(exception.getMessage().contains("outstanding balance"));
        assertEquals(ReservationStatus.CHECKED_IN,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.OCCUPIED,
                roomRepository.getById(101).orElseThrow().getStatus());
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void checkOutAcceptsPaymentsCoveringFinalBillWithServiceOrders() {
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        roomRepository.getById(101).orElseThrow().setStatus(RoomStatus.OCCUPIED);
        serviceOrderRepository.add(new ServiceOrder(1, "FOOD", "Breakfast", 1, 25.00));
        paymentRepository.add(new CashPayment(
                1, 1, 225.00, LocalDateTime.of(2026, 12, 12, 11, 0)));

        stayService.checkOut(1);

        assertEquals(ReservationStatus.CHECKED_OUT,
                reservationRepository.getById(1).orElseThrow().getStatus());
        assertEquals(RoomStatus.AVAILABLE,
                roomRepository.getById(101).orElseThrow().getStatus());
    }

    @Test
    void checkInRejectsReservationsThatAreNotConfirmed() {
        for (ReservationStatus status : List.of(
                ReservationStatus.CHECKED_IN,
                ReservationStatus.CHECKED_OUT,
                ReservationStatus.CANCELLED)) {
            reservation.setStatus(status);

            assertThrows(InvalidOperationException.class, () -> stayService.checkIn(1));
            assertEquals(status, reservation.getStatus());
            assertEquals(RoomStatus.AVAILABLE,
                    roomRepository.getById(101).orElseThrow().getStatus());
            assertEquals(0, reservationRepository.updateCount);
            assertEquals(0, roomRepository.updateCount);
        }
    }

    @Test
    void checkOutRejectsReservationsThatAreNotCheckedIn() {
        for (ReservationStatus status : List.of(
                ReservationStatus.CONFIRMED,
                ReservationStatus.CHECKED_OUT,
                ReservationStatus.CANCELLED)) {
            reservation.setStatus(status);
            Room storedRoom = roomRepository.getById(101).orElseThrow();
            storedRoom.setStatus(RoomStatus.OCCUPIED);

            assertThrows(InvalidOperationException.class, () -> stayService.checkOut(1));
            assertEquals(status, reservation.getStatus());
            assertEquals(RoomStatus.OCCUPIED, storedRoom.getStatus());
            assertEquals(0, reservationRepository.updateCount);
            assertEquals(0, roomRepository.updateCount);
        }
    }

    @Test
    void rejectsMissingReservations() {
        assertThrows(RecordNotFoundException.class, () -> stayService.checkIn(999));
        assertThrows(RecordNotFoundException.class, () -> stayService.checkOut(999));
        assertThrows(RecordNotFoundException.class, () -> stayService.calculateFinalBill(999));
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void rejectsCheckInAndCheckOutWhenTheRoomRecordIsMissing() {
        reservation.setRoom(new SingleRoom(999, 9, 100.00, RoomStatus.AVAILABLE));

        assertThrows(RecordNotFoundException.class, () -> stayService.checkIn(1));
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);

        reservation.setStatus(ReservationStatus.CHECKED_IN);
        assertThrows(RecordNotFoundException.class, () -> stayService.checkOut(1));
        assertEquals(ReservationStatus.CHECKED_IN, reservation.getStatus());
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void rejectsNonPositiveReservationIds() {
        assertThrows(InvalidInputException.class, () -> stayService.checkIn(0));
        assertThrows(InvalidInputException.class, () -> stayService.checkOut(0));
        assertThrows(InvalidInputException.class, () -> stayService.calculateFinalBill(0));
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void enforcesSessionAndPermissionChecks() {
        Session.clear();

        assertThrows(UnauthorizedException.class, () -> stayService.checkIn(1));
        assertThrows(UnauthorizedException.class, () -> stayService.checkOut(1));
        assertThrows(UnauthorizedException.class, () -> stayService.calculateFinalBill(1));

        Session.setCurrentUser(new User(
                99, "Guest Viewer", "01000000099", "view@hotel.local", "viewer",
                Role.RECEPTIONIST) {
            @Override
            public Set<Permission> getPermissions() {
                return Set.of(Permission.VIEW_DASHBOARD);
            }
        });

        assertThrows(UnauthorizedException.class, () -> stayService.checkIn(1));
        assertThrows(UnauthorizedException.class, () -> stayService.checkOut(1));
        assertEquals(200.00, stayService.calculateFinalBill(1));
        assertEquals(0, reservationRepository.updateCount);
        assertEquals(0, roomRepository.updateCount);
    }

    @Test
    void calculatesFinalBillFromStoredRoomChargeAndMatchingServiceOrders() {
        reservation.setTotalPrice(150.00);
        serviceOrderRepository.add(new ServiceOrder(1, "FOOD", "Breakfast", 2, 25.00));
        serviceOrderRepository.add(new ServiceOrder(1, "LAUNDRY", "Shirt", 1, 10.50));
        serviceOrderRepository.add(new ServiceOrder(2, "FOOD", "Dinner", 1, 99.00));

        assertEquals(185.50, stayService.calculateFinalBill(1));
    }

    @Test
    void finalBillIsRoomChargeWhenNoServiceOrdersExist() {
        assertEquals(200.00, stayService.calculateFinalBill(1));
    }

    @Test
    void finalBillRoundsToTwoDecimals() {
        reservation.setTotalPrice(0.30);
        serviceOrderRepository.add(new ServiceOrder(1, "FOOD", "Tea", 1, 0.10));
        serviceOrderRepository.add(new ServiceOrder(1, "FOOD", "Coffee", 1, 0.20));

        assertEquals(0.60, stayService.calculateFinalBill(1));
    }

    @Test
    void doesNotBlockCheckInOrCheckOutByCalendarDate() {
        reservation.setStayDates(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 3));

        stayService.checkIn(1);
        paymentRepository.add(new CashPayment(
                1, 1, 200.00, LocalDateTime.of(2020, 1, 3, 11, 0)));
        stayService.checkOut(1);

        assertEquals(ReservationStatus.CHECKED_OUT,
                reservationRepository.getById(1).orElseThrow().getStatus());
    }

    private static final class InMemoryReservationRepository
            implements Repository<Reservation> {

        private final Map<Integer, Reservation> store = new LinkedHashMap<>();
        private int nextId = 1;
        private int updateCount;

        void seed(Reservation reservation) {
            store.put(reservation.getId(), reservation);
            nextId = Math.max(nextId, reservation.getId() + 1);
        }

        @Override
        public void add(Reservation item) {
            int id = item.getId() > 0 ? item.getId() : nextId++;
            item.setId(id);
            store.put(id, item);
        }

        @Override
        public List<Reservation> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<Reservation> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(Reservation item) {
            if (!store.containsKey(item.getId())) {
                throw new RecordNotFoundException(
                        "Reservation #" + item.getId() + " was not found.");
            }
            updateCount++;
            store.put(item.getId(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }

    private static final class InMemoryRoomRepository implements Repository<Room> {

        private final Map<Integer, Room> store = new LinkedHashMap<>();
        private int updateCount;

        void seed(Room room) {
            store.put(room.getRoomNumber(), room);
        }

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
            if (!store.containsKey(item.getRoomNumber())) {
                throw new RecordNotFoundException(
                        "Room #" + item.getRoomNumber() + " was not found.");
            }
            updateCount++;
            store.put(item.getRoomNumber(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }

    private static final class InMemoryPaymentRepository implements Repository<Payment> {

        private final Map<Integer, Payment> store = new LinkedHashMap<>();

        @Override
        public void add(Payment item) {
            store.put(item.getId(), item);
        }

        @Override
        public List<Payment> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<Payment> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(Payment item) {
            store.put(item.getId(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }

    private static final class InMemoryServiceOrderRepository
            implements Repository<ServiceOrder> {

        private final Map<Integer, ServiceOrder> store = new LinkedHashMap<>();
        private int nextId = 1;

        @Override
        public void add(ServiceOrder item) {
            int id = item.getId() > 0 ? item.getId() : nextId++;
            item.setId(id);
            store.put(id, item);
        }

        @Override
        public List<ServiceOrder> getAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<ServiceOrder> getById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public void update(ServiceOrder item) {
            store.put(item.getId(), item);
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }
}
