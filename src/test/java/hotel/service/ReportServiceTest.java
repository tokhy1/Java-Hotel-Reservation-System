package hotel.service;

import hotel.auth.Session;
import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.CardPayment;
import hotel.model.CashPayment;
import hotel.model.Customer;
import hotel.model.DoubleRoom;
import hotel.model.Payment;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.SingleRoom;
import hotel.model.Suite;
import hotel.model.User;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import hotel.util.DateUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportServiceTest {

    private InMemoryRepository<Room> roomRepository;
    private InMemoryRepository<Reservation> reservationRepository;
    private InMemoryRepository<Payment> paymentRepository;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        roomRepository = new InMemoryRepository<>(Room::getRoomNumber);
        reservationRepository = new InMemoryRepository<>(Reservation::getId);
        paymentRepository = new InMemoryRepository<>(Payment::getId);
        reportService = new ReportService(roomRepository, reservationRepository, paymentRepository);
        Session.setCurrentUser(admin());
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void getRoomCountsReturnsZeroesWhenNoRoomsExist() {
        Map<String, Long> counts = reportService.getRoomCounts();

        assertEquals(0L, counts.get("AVAILABLE"));
        assertEquals(0L, counts.get("OCCUPIED"));
        assertEquals(0L, counts.get("MAINTENANCE"));
        assertEquals(0L, counts.get("TOTAL"));
    }

    @Test
    void getRoomCountsCountsEachRoomStatusAndTotal() {
        roomRepository.add(new SingleRoom(101, 1, 80.0, RoomStatus.AVAILABLE));
        roomRepository.add(new SingleRoom(102, 1, 80.0, RoomStatus.OCCUPIED));
        roomRepository.add(new DoubleRoom(201, 2, 120.0, RoomStatus.OCCUPIED));
        roomRepository.add(new DoubleRoom(202, 2, 120.0, RoomStatus.MAINTENANCE));
        roomRepository.add(new Suite(301, 3, 200.0, RoomStatus.AVAILABLE));

        Map<String, Long> counts = reportService.getRoomCounts();

        assertEquals(2L, counts.get("AVAILABLE"));
        assertEquals(2L, counts.get("OCCUPIED"));
        assertEquals(1L, counts.get("MAINTENANCE"));
        assertEquals(5L, counts.get("TOTAL"));
    }

    @Test
    void getTodayCheckInsReturnsOnlyNonCancelledBookingsForToday() {
        LocalDate today = DateUtil.today();
        Customer customer = new Customer(
                1, "Alice Hassan", "01000000001", "alice@example.com", "A1234567", "Cairo");
        Room room101 = new SingleRoom(101, 1, 80.0, RoomStatus.AVAILABLE);
        Room room102 = new SingleRoom(102, 1, 80.0, RoomStatus.OCCUPIED);
        Room room201 = new DoubleRoom(201, 2, 120.0, RoomStatus.OCCUPIED);
        Room room202 = new DoubleRoom(202, 2, 120.0, RoomStatus.AVAILABLE);
        Room room301 = new Suite(301, 3, 200.0, RoomStatus.AVAILABLE);

        Reservation todayConfirmed = new Reservation(
                1, customer, room101, today, today.plusDays(2), ReservationStatus.CONFIRMED, 160.0);
        Reservation todayCheckedIn = new Reservation(
                2, customer, room102, today, today.plusDays(1), ReservationStatus.CHECKED_IN, 80.0);
        Reservation todayCancelled = new Reservation(
                3, customer, room301, today, today.plusDays(3), ReservationStatus.CANCELLED, 900.0);
        Reservation yesterdayBooking = new Reservation(
                4, customer, room201, today.minusDays(1), today.plusDays(1),
                ReservationStatus.CHECKED_IN, 288.0);
        Reservation tomorrowBooking = new Reservation(
                5, customer, room202, today.plusDays(1), today.plusDays(2),
                ReservationStatus.CONFIRMED, 144.0);

        reservationRepository.add(todayConfirmed);
        reservationRepository.add(todayCheckedIn);
        reservationRepository.add(todayCancelled);
        reservationRepository.add(yesterdayBooking);
        reservationRepository.add(tomorrowBooking);

        List<Reservation> result = reportService.getTodayCheckIns();

        assertEquals(2, result.size());
        assertEquals(List.of(1, 2), result.stream().map(Reservation::getId).toList());
    }

    @Test
    void getRevenuePerDayGroupsAndSortsPaymentsByDateAndRoundsTotals() {
        paymentRepository.add(new CashPayment(
                1, 1, 100.10, LocalDateTime.of(2026, 5, 12, 10, 15)));
        paymentRepository.add(new CardPayment(
                2, 1, 50.20, LocalDateTime.of(2026, 5, 12, 18, 45), "1234"));
        paymentRepository.add(new CashPayment(
                3, 2, 200.00, LocalDateTime.of(2026, 5, 10, 9, 0)));

        TreeMap<LocalDate, Double> revenue = reportService.getRevenuePerDay();

        assertEquals(List.of(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 12)),
                new ArrayList<>(revenue.keySet()));
        assertEquals(200.00, revenue.get(LocalDate.of(2026, 5, 10)), 0.0001);
        assertEquals(150.30, revenue.get(LocalDate.of(2026, 5, 12)), 0.0001);
    }

    @Test
    void getRevenuePerDayReturnsEmptyMapWhenNoPaymentsExist() {
        TreeMap<LocalDate, Double> revenue = reportService.getRevenuePerDay();

        assertTrue(revenue.isEmpty());
    }

    @Test
    void getOccupancyRateReturnsZeroWhenNoRoomsExist() {
        assertEquals(0.0, reportService.getOccupancyRate(), 0.0001);
    }

    @Test
    void getOccupancyRateReturnsFractionOfOccupiedRooms() {
        roomRepository.add(new SingleRoom(101, 1, 80.0, RoomStatus.AVAILABLE));
        roomRepository.add(new SingleRoom(102, 1, 80.0, RoomStatus.OCCUPIED));
        roomRepository.add(new DoubleRoom(201, 2, 120.0, RoomStatus.OCCUPIED));
        roomRepository.add(new DoubleRoom(202, 2, 120.0, RoomStatus.MAINTENANCE));
        roomRepository.add(new Suite(301, 3, 200.0, RoomStatus.AVAILABLE));

        assertEquals(0.4, reportService.getOccupancyRate(), 0.0001);
    }

    @Test
    void serviceMethodsRejectUnauthenticatedSession() {
        Session.clear();

        assertThrows(UnauthorizedException.class, () -> reportService.getRoomCounts());
        assertThrows(UnauthorizedException.class, () -> reportService.getTodayCheckIns());
        assertThrows(UnauthorizedException.class, () -> reportService.getRevenuePerDay());
        assertThrows(UnauthorizedException.class, () -> reportService.getOccupancyRate());
    }

    @Test
    void receptionistCanViewDashboardMetricsButCannotViewRevenueReport() {
        Session.setCurrentUser(receptionist());
        roomRepository.add(new SingleRoom(101, 1, 80.0, RoomStatus.OCCUPIED));

        assertEquals(1L, reportService.getRoomCounts().get("TOTAL"));
        assertTrue(reportService.getTodayCheckIns().isEmpty());
        assertEquals(1.0, reportService.getOccupancyRate(), 0.0001);
        assertThrows(UnauthorizedException.class, () -> reportService.getRevenuePerDay());
    }

    @Test
    void adminCanViewRevenueReport() {
        Session.setCurrentUser(admin());
        paymentRepository.add(new CashPayment(1, 1, 75.0, LocalDateTime.of(2026, 5, 1, 12, 0)));

        TreeMap<LocalDate, Double> revenue = reportService.getRevenuePerDay();

        assertEquals(75.0, revenue.get(LocalDate.of(2026, 5, 1)), 0.0001);
    }

    private static User admin() {
        return new Admin(1, "System Administrator", "0000000000",
                "admin@hotel.local", "admin");
    }

    private static User receptionist() {
        return new Receptionist(2, "Receptionist", "01000000002",
                "reception@hotel.local", "reception");
    }

    private static final class InMemoryRepository<T> implements Repository<T> {

        private final List<T> items = new ArrayList<>();
        private final ToIntFunction<T> idExtractor;

        private InMemoryRepository(ToIntFunction<T> idExtractor) {
            this.idExtractor = idExtractor;
        }

        @Override
        public void add(T item) {
            items.add(item);
        }

        @Override
        public List<T> getAll() {
            return new ArrayList<>(items);
        }

        @Override
        public Optional<T> getById(int id) {
            return items.stream()
                    .filter(item -> idExtractor.applyAsInt(item) == id)
                    .findFirst();
        }

        @Override
        public void update(T item) {
            int id = idExtractor.applyAsInt(item);
            for (int i = 0; i < items.size(); i++) {
                if (idExtractor.applyAsInt(items.get(i)) == id) {
                    items.set(i, item);
                    return;
                }
            }
        }

        @Override
        public void delete(int id) {
            items.removeIf(item -> idExtractor.applyAsInt(item) == id);
        }
    }
}
