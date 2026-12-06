package hotel.repository.jdbc;

import hotel.exception.InvalidInputException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.StorageException;
import hotel.model.CardPayment;
import hotel.model.CashPayment;
import hotel.model.Customer;
import hotel.model.Payment;
import hotel.model.Reservation;
import hotel.model.SingleRoom;
import hotel.model.enums.PaymentMethod;
import hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcPaymentRepositoryTest {

    private static final LocalDateTime PAYMENT_TIME = LocalDateTime.of(2026, 12, 2, 10, 15, 30);

    @TempDir
    Path tempDirectory;

    private String previousDbPath;
    private JdbcPaymentRepository repository;
    private int reservationId;

    @BeforeEach
    void setUp() {
        previousDbPath = System.getProperty("hotel.db.path");
        System.setProperty("hotel.db.path",
                tempDirectory.resolve("payments-test.db").toString());
        repository = new JdbcPaymentRepository();

        Customer customer = new Customer(0, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
        new JdbcCustomerRepository().add(customer);
        SingleRoom room = new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE);
        new JdbcRoomRepository().add(room);
        Reservation reservation = new Reservation(
                customer, room, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 4));
        new JdbcReservationRepository().add(reservation);
        reservationId = reservation.getId();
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
    void addsAndReadsCashPayment() {
        CashPayment cash = new CashPayment(reservationId, 150.00, PAYMENT_TIME);

        repository.add(cash);

        assertTrue(cash.getId() > 0);
        Optional<Payment> loaded = repository.getById(cash.getId());
        assertTrue(loaded.isPresent());
        assertInstanceOf(CashPayment.class, loaded.get());
        assertEquals(reservationId, loaded.get().getReservationId());
        assertEquals(150.00, loaded.get().getAmount());
        assertEquals(PaymentMethod.CASH, loaded.get().getMethod());
        assertEquals(PAYMENT_TIME, loaded.get().getPaymentDate());
    }

    @Test
    void addsAndReadsCardPayment() {
        CardPayment card = new CardPayment(reservationId, 138.00, PAYMENT_TIME, "4321");

        repository.add(card);

        assertTrue(card.getId() > 0);
        Optional<Payment> loaded = repository.getById(card.getId());
        assertTrue(loaded.isPresent());
        CardPayment loadedCard = assertInstanceOf(CardPayment.class, loaded.get());
        assertEquals("4321", loadedCard.getCardLast4());
        assertEquals(138.00, loadedCard.getAmount());
        assertEquals(PaymentMethod.CARD, loadedCard.getMethod());
    }

    @Test
    void getByIdReturnsEmptyWhenMissing() {
        assertTrue(repository.getById(9999).isEmpty());
    }

    @Test
    void getAllReturnsInsertedPayments() {
        repository.add(new CashPayment(reservationId, 50.00, PAYMENT_TIME));
        repository.add(new CardPayment(reservationId, 75.00, PAYMENT_TIME, "4321"));

        List<Payment> all = repository.getAll();

        assertEquals(2, all.size());
    }

    @Test
    void updatesExistingPayment() {
        CashPayment cash = new CashPayment(reservationId, 100.00, PAYMENT_TIME);
        repository.add(cash);

        LocalDateTime updatedTime = PAYMENT_TIME.plusHours(2);
        CardPayment replacement = new CardPayment(
                cash.getId(), reservationId, 125.50, updatedTime, "9876");
        repository.update(replacement);

        Optional<Payment> loaded = repository.getById(cash.getId());
        assertTrue(loaded.isPresent());
        CardPayment loadedCard = assertInstanceOf(CardPayment.class, loaded.get());
        assertEquals(125.50, loadedCard.getAmount());
        assertEquals(updatedTime, loadedCard.getPaymentDate());
        assertEquals("9876", loadedCard.getCardLast4());
    }

    @Test
    void updateFromCardToCashClearsCardLast4() throws SQLException {
        CardPayment card = new CardPayment(reservationId, 90.00, PAYMENT_TIME, "1234");
        repository.add(card);

        CashPayment cash = new CashPayment(card.getId(), reservationId, 90.00, PAYMENT_TIME);
        repository.update(cash);

        Optional<Payment> loaded = repository.getById(card.getId());
        assertTrue(loaded.isPresent());
        assertInstanceOf(CashPayment.class, loaded.get());
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT card_last4 FROM payments WHERE id = ?")) {
            statement.setInt(1, card.getId());
            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertNull(rs.getString("card_last4"));
            }
        }
    }

    @Test
    void updateMissingPaymentThrowsRecordNotFoundException() {
        CashPayment missing = new CashPayment(9999, reservationId, 50.00, PAYMENT_TIME);

        assertThrows(RecordNotFoundException.class, () -> repository.update(missing));
    }

    @Test
    void deleteMissingPaymentThrowsRecordNotFoundException() {
        assertThrows(RecordNotFoundException.class, () -> repository.delete(9999));
    }

    @Test
    void updateRejectsForeignKeyViolationAsStorageException() {
        CashPayment cash = new CashPayment(reservationId, 100.00, PAYMENT_TIME);
        repository.add(cash);
        CashPayment orphan = new CashPayment(cash.getId(), 9999, 100.00, PAYMENT_TIME);

        assertThrows(StorageException.class, () -> repository.update(orphan));
    }

    @Test
    void deletesPaymentById() {
        CashPayment cash = new CashPayment(reservationId, 75.00, PAYMENT_TIME);
        repository.add(cash);

        repository.delete(cash.getId());

        assertTrue(repository.getById(cash.getId()).isEmpty());
    }

    @Test
    void rejectsForeignKeyViolationAsStorageException() {
        CashPayment orphan = new CashPayment(9999, 50.00, PAYMENT_TIME);

        assertThrows(StorageException.class, () -> repository.add(orphan));
    }

    @Test
    void storesNullCardLast4ForCashPayment() throws SQLException {
        CashPayment cash = new CashPayment(reservationId, 60.00, PAYMENT_TIME);
        repository.add(cash);

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT card_last4 FROM payments WHERE id = ?")) {
            statement.setInt(1, cash.getId());
            try (ResultSet rs = statement.executeQuery()) {
                assertTrue(rs.next());
                assertNull(rs.getString("card_last4"));
            }
        }
    }

    @Test
    void returnsEmptyListWhenTableIsEmpty() {
        for (Payment payment : repository.getAll()) {
            repository.delete(payment.getId());
        }

        List<Payment> all = repository.getAll();
        assertTrue(all.isEmpty());
    }

    @Test
    void handlesInvalidIdsAndNullInputs() {
        assertTrue(repository.getById(0).isEmpty());
        assertTrue(repository.getById(-5).isEmpty());
        assertThrows(InvalidInputException.class, () -> repository.add(null));
        assertThrows(InvalidInputException.class, () -> repository.update(null));
    }
}
