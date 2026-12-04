package hotel.service;

import hotel.auth.Session;
import hotel.exception.InvalidInputException;
import hotel.exception.InvalidPaymentException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.UnauthorizedException;
import hotel.model.Admin;
import hotel.model.CardPayment;
import hotel.model.CashPayment;
import hotel.model.Customer;
import hotel.model.Payment;
import hotel.model.Receptionist;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.ServiceOrder;
import hotel.model.SingleRoom;
import hotel.model.enums.ReservationStatus;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentServiceTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2026, 12, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2026, 12, 12);
    private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 12, 10, 14, 0);

    private InMemoryRepository<Payment> paymentRepository;
    private InMemoryRepository<Reservation> reservationRepository;
    private InMemoryRepository<ServiceOrder> serviceOrderRepository;
    private PaymentService paymentService;

    private Admin admin;
    private Receptionist receptionist;
    private Reservation reservation;

    @BeforeEach
    void setUp() {
        paymentRepository = new InMemoryRepository<>();
        reservationRepository = new InMemoryRepository<>();
        serviceOrderRepository = new InMemoryRepository<>();
        paymentService = new PaymentService(
                paymentRepository, reservationRepository, serviceOrderRepository);

        admin = new Admin(1, "Admin User", "01000000000", "admin@hotel.local", "admin");
        receptionist = new Receptionist(
                2, "Front Desk", "01000000001", "desk@hotel.local", "desk");

        Customer customer = new Customer(
                1, "Alice Hassan", "01000000002", "alice@example.com", "A1234567", "Cairo");
        Room room = new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE);
        reservation = new Reservation(
                1, customer, room, CHECK_IN, CHECK_OUT, ReservationStatus.CONFIRMED, 200.00);
        reservationRepository.seed(1, reservation);

        Session.setCurrentUser(receptionist);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void recordsCashAndCardPartialPaymentsAndUpdatesPaidStatus() {
        serviceOrderRepository.seed(1, new ServiceOrder(1, 1, "FOOD", "Breakfast", 2, 25.00));

        assertFalse(paymentService.isPaid(1));
        assertEquals(225.00, paymentService.getBalance(1));

        paymentService.recordPayment(new CashPayment(1, 100.00, PAID_AT));

        assertFalse(paymentService.isPaid(1));
        assertEquals(125.00, paymentService.getBalance(1));

        paymentService.recordPayment(new CardPayment(1, 125.00, PAID_AT.plusHours(1), "1234"));

        assertTrue(paymentService.isPaid(1));
        assertEquals(0.00, paymentService.getBalance(1));
        assertEquals(2, paymentService.getPaymentsByReservation(1).size());
    }

    @Test
    void adminCanRecordPayment() {
        Session.setCurrentUser(admin);

        paymentService.recordPayment(new CashPayment(1, 50.00, PAID_AT));

        assertEquals(150.00, paymentService.getBalance(1));
    }

    @Test
    void addingServiceOrderAfterPaymentChangesPaidStatus() {
        paymentService.recordPayment(new CashPayment(1, 200.00, PAID_AT));
        assertTrue(paymentService.isPaid(1));
        assertEquals(0.00, paymentService.getBalance(1));

        serviceOrderRepository.seed(1, new ServiceOrder(1, 1, "LAUNDRY", "Shirt", 1, 25.00));

        assertFalse(paymentService.isPaid(1));
        assertEquals(25.00, paymentService.getBalance(1));
        paymentService.recordPayment(new CashPayment(1, 25.00, PAID_AT.plusHours(1)));
        assertTrue(paymentService.isPaid(1));
    }

    @Test
    void recordPaymentRejectsNullPayment() {
        assertThrows(InvalidInputException.class, () -> paymentService.recordPayment(null));
    }

    @Test
    void rejectsOverpayment() {
        paymentService.recordPayment(new CashPayment(1, 150.00, PAID_AT));

        InvalidPaymentException exception = assertThrows(InvalidPaymentException.class,
                () -> paymentService.recordPayment(new CardPayment(1, 50.01, PAID_AT, "1234")));

        assertTrue(exception.getMessage().contains("exceeds"));
    }

    @Test
    void rejectsPaymentForCancelledReservation() {
        reservation.setStatus(ReservationStatus.CANCELLED);

        assertThrows(InvalidPaymentException.class,
                () -> paymentService.recordPayment(new CashPayment(1, 50.00, PAID_AT)));
    }

    @Test
    void rejectsPaymentForMissingReservation() {
        assertThrows(RecordNotFoundException.class,
                () -> paymentService.recordPayment(new CashPayment(99, 50.00, PAID_AT)));
    }

    @Test
    void requiresAuthenticatedSessionForReadsAndWrites() {
        Session.clear();

        assertThrows(UnauthorizedException.class, () -> paymentService.isPaid(1));
        assertThrows(UnauthorizedException.class, () -> paymentService.getBalance(1));
        assertThrows(UnauthorizedException.class, () -> paymentService.getPaymentsByReservation(1));
        assertThrows(UnauthorizedException.class,
                () -> paymentService.recordPayment(new CashPayment(1, 50.00, PAID_AT)));
    }

    @Test
    void receptionistCannotUpdateOrVoidPayments() {
        CashPayment payment = new CashPayment(1, 100.00, PAID_AT);
        paymentService.recordPayment(payment);
        int paymentId = payment.getId();

        assertThrows(UnauthorizedException.class, () -> paymentService.updatePayment(
                new CashPayment(paymentId, 1, 80.00, PAID_AT)));
        assertThrows(UnauthorizedException.class, () -> paymentService.voidPayment(paymentId));
    }

    @Test
    void adminCanUpdateAndVoidPayments() {
        CashPayment payment = new CashPayment(1, 100.00, PAID_AT);
        paymentService.recordPayment(payment);
        int paymentId = payment.getId();

        Session.setCurrentUser(admin);

        paymentService.updatePayment(new CardPayment(paymentId, 1, 150.00, PAID_AT, "5678"));
        assertEquals(50.00, paymentService.getBalance(1));

        assertThrows(InvalidPaymentException.class, () -> paymentService.updatePayment(
                new CardPayment(paymentId, 1, 200.01, PAID_AT, "5678")));

        paymentService.voidPayment(paymentId);
        assertEquals(200.00, paymentService.getBalance(1));
        assertFalse(paymentService.isPaid(1));
        assertTrue(paymentService.getPaymentsByReservation(1).isEmpty());
    }

    @Test
    void voidMissingPaymentThrowsRecordNotFound() {
        Session.setCurrentUser(admin);

        assertThrows(RecordNotFoundException.class, () -> paymentService.voidPayment(999));
    }

    @Test
    void updateExcludesExistingPaymentButIncludesSiblingPayments() {
        CashPayment first = new CashPayment(1, 80.00, PAID_AT);
        CashPayment second = new CashPayment(1, 70.00, PAID_AT.plusMinutes(5));
        paymentService.recordPayment(first);
        paymentService.recordPayment(second);

        Session.setCurrentUser(admin);

        // Total bill is 200.00; first is 80.00, so second can be increased up to 120.00
        paymentService.updatePayment(new CashPayment(second.getId(), 1, 120.00, PAID_AT.plusMinutes(10)));
        assertTrue(paymentService.isPaid(1));
        assertEquals(0.00, paymentService.getBalance(1));

        // Exceeding 120.00 (200.00 - 80.00) must be rejected
        assertThrows(InvalidPaymentException.class, () -> paymentService.updatePayment(
                new CashPayment(second.getId(), 1, 120.01, PAID_AT.plusMinutes(10))));
    }

    @Test
    void updateMissingReservationThrowsRecordNotFoundException() {
        CashPayment payment = new CashPayment(1, 50.00, PAID_AT);
        paymentService.recordPayment(payment);
        Session.setCurrentUser(admin);

        CashPayment moved = new CashPayment(payment.getId(), 999, 50.00, PAID_AT);
        assertThrows(RecordNotFoundException.class, () -> paymentService.updatePayment(moved));
    }

    @Test
    void rejectsInvalidUpdateAndVoidInputs() {
        Session.setCurrentUser(admin);

        assertThrows(InvalidInputException.class, () -> paymentService.updatePayment(null));
        assertThrows(InvalidInputException.class, () -> paymentService.updatePayment(
                new CashPayment(0, 1, 50.00, PAID_AT)));
        assertThrows(RecordNotFoundException.class, () -> paymentService.updatePayment(
                new CashPayment(999, 1, 50.00, PAID_AT)));
        assertThrows(InvalidInputException.class, () -> paymentService.voidPayment(0));

        CashPayment payment = new CashPayment(1, 50.00, PAID_AT);
        paymentService.recordPayment(payment);
        reservation.setStatus(ReservationStatus.CANCELLED);
        assertThrows(InvalidPaymentException.class, () -> paymentService.updatePayment(
                new CashPayment(payment.getId(), 1, 40.00, PAID_AT)));

        Session.clear();
        assertThrows(UnauthorizedException.class, () -> paymentService.voidPayment(payment.getId()));
    }

    @Test
    void filtersPaymentsByReservationAndRejectsMissingReservationQueries() {
        Customer otherCustomer = new Customer(
                2, "Omar Ali", "01000000003", "omar@example.com", "B7654321", "Giza");
        Room otherRoom = new SingleRoom(102, 1, 100.00, RoomStatus.AVAILABLE);
        Reservation otherReservation = new Reservation(
                2, otherCustomer, otherRoom, CHECK_IN, CHECK_OUT, ReservationStatus.CONFIRMED, 200.00);
        reservationRepository.seed(2, otherReservation);

        paymentService.recordPayment(new CashPayment(1, 50.00, PAID_AT));
        paymentService.recordPayment(new CashPayment(2, 90.00, PAID_AT));

        List<Payment> res1Payments = paymentService.getPaymentsByReservation(1);
        assertEquals(1, res1Payments.size());
        assertEquals(50.00, res1Payments.get(0).getAmount());

        assertThrows(RecordNotFoundException.class, () -> paymentService.getPaymentsByReservation(999));
        assertThrows(RecordNotFoundException.class, () -> paymentService.isPaid(999));
        assertThrows(RecordNotFoundException.class, () -> paymentService.getBalance(999));
        assertThrows(InvalidInputException.class, () -> paymentService.getPaymentsByReservation(0));
    }

    @Test
    void handlesDecimalPrecisionAndZeroRemainingBalance() {
        reservation.setTotalPrice(100.00);

        paymentService.recordPayment(new CashPayment(1, 33.33, PAID_AT));
        paymentService.recordPayment(new CashPayment(1, 33.33, PAID_AT));
        paymentService.recordPayment(new CashPayment(1, 33.34, PAID_AT));

        assertEquals(0.00, paymentService.getBalance(1));
        assertTrue(paymentService.isPaid(1));

        assertThrows(InvalidPaymentException.class,
                () -> paymentService.recordPayment(new CashPayment(1, 0.01, PAID_AT)));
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
            int id = nextId++;
            if (item instanceof Payment payment) {
                payment.setId(id);
            }
            store.put(id, item);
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
            if (item instanceof Payment payment) {
                store.put(payment.getId(), item);
            }
        }

        @Override
        public void delete(int id) {
            store.remove(id);
        }
    }
}
