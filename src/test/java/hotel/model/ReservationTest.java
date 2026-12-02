package hotel.model;

import hotel.exception.InvalidInputException;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReservationTest {

    @Test
    void newReservationIsConfirmedAndUsesTheRoomPrice() {
        Reservation reservation = new Reservation(
                customer(), new DoubleRoom(201, 2, 100.00, RoomStatus.AVAILABLE),
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13));

        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals(3, reservation.getNights());
        assertEquals(360.00, reservation.getTotalPrice());
        assertEquals(1, reservation.getCustomerId());
        assertEquals(201, reservation.getRoomNumber());
    }

    @Test
    void persistedReservationKeepsItsStoredPrice() {
        Reservation reservation = new Reservation(7, customer(),
                new Suite(301, 3, 200.00, RoomStatus.AVAILABLE),
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                ReservationStatus.CHECKED_IN, 600.00);

        assertEquals(7, reservation.getId());
        assertEquals(2, reservation.getNights());
        assertEquals(600.00, reservation.getTotalPrice());
        assertEquals(ReservationStatus.CHECKED_IN, reservation.getStatus());
    }

    @Test
    void stayDatesCanBeChangedTogether() {
        Reservation reservation = new Reservation(customer(),
                new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE),
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12));

        reservation.setStayDates(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22));

        assertEquals(LocalDate.of(2026, 12, 20), reservation.getCheckIn());
        assertEquals(LocalDate.of(2026, 12, 22), reservation.getCheckOut());
    }

    @Test
    void invalidDateRangeIsRejected() {
        Customer customer = customer();
        Room room = new SingleRoom(101, 1, 80.00, RoomStatus.AVAILABLE);

        assertThrows(InvalidInputException.class, () -> new Reservation(
                customer, room, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10)));
        assertThrows(InvalidInputException.class, () -> new Reservation(
                customer, room, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9)));
    }

    private Customer customer() {
        return new Customer(1, "Alice Hassan", "01000000001",
                "alice@example.com", "A1234567", "Cairo");
    }
}
