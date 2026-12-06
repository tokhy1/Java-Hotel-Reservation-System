package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.model.Payment;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.ServiceOrder;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.util.Objects;

/**
 * Check-in, check-out, and final-bill rules for reservations.
 *
 * <p>Check-in is allowed only from {@code CONFIRMED} and marks the room
 * {@code OCCUPIED}. Check-out is allowed only from {@code CHECKED_IN} and
 * marks the room {@code AVAILABLE}. Both mutations require
 * {@link Permission#CHECK_IN_OUT}; the final bill is readable by any
 * authenticated user.</p>
 */
public class StayService {

    private final Repository<Reservation> reservationRepository;
    private final Repository<Room> roomRepository;
    private final Repository<ServiceOrder> serviceOrderRepository;

    /**
     * Creates a stay service backed by the given repositories.
     *
     * @param reservationRepository  repository for reservations
     * @param roomRepository         repository for rooms
     * @param paymentRepository      repository for payments
     * @param serviceOrderRepository repository for extra service orders
     */
    public StayService(Repository<Reservation> reservationRepository,
                       Repository<Room> roomRepository,
                       Repository<Payment> paymentRepository,
                       Repository<ServiceOrder> serviceOrderRepository) {
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
        this.roomRepository = Objects.requireNonNull(
                roomRepository, "Room repository is required.");
        // Required by the approved constructor; payment status is handled by PaymentService.
        Objects.requireNonNull(paymentRepository, "Payment repository is required.");
        this.serviceOrderRepository = Objects.requireNonNull(
                serviceOrderRepository, "Service order repository is required.");
    }

    /**
     * Checks in a confirmed reservation and marks its room occupied.
     *
     * @param reservationId identifier of the reservation to check in
     * @throws RecordNotFoundException   when the reservation or its room does not exist
     * @throws InvalidOperationException when the reservation is not {@code CONFIRMED}
     *                                   or the room is not {@code AVAILABLE}
     */
    public void checkIn(int reservationId) {
        AuthorizationService.check(Permission.CHECK_IN_OUT);
        Validator.requirePositive(reservationId, "Reservation id");

        Reservation reservation = requireReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new InvalidOperationException(
                    "Only confirmed reservations can be checked in. Current status: "
                            + reservation.getStatus() + ".");
        }

        Room room = requireRoom(reservation.getRoomNumber());
        if (room.getStatus() != RoomStatus.AVAILABLE) {
            throw new InvalidOperationException(
                    "Room #" + room.getRoomNumber()
                            + " cannot be checked in because its status is "
                            + room.getStatus() + ".");
        }
        room.setStatus(RoomStatus.OCCUPIED);
        roomRepository.update(room);

        reservation.setRoom(room);
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        reservationRepository.update(reservation);
    }

    /**
     * Checks out a checked-in reservation and marks its room available unless
     * the room is under maintenance.
     *
     * @param reservationId identifier of the reservation to check out
     * @throws RecordNotFoundException   when the reservation or its room does not exist
     * @throws InvalidOperationException when the reservation is not {@code CHECKED_IN}
     */
    public void checkOut(int reservationId) {
        AuthorizationService.check(Permission.CHECK_IN_OUT);
        Validator.requirePositive(reservationId, "Reservation id");

        Reservation reservation = requireReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new InvalidOperationException(
                    "Only checked-in reservations can be checked out. Current status: "
                            + reservation.getStatus() + ".");
        }

        Room room = requireRoom(reservation.getRoomNumber());
        // A room placed under maintenance during the stay stays out of service
        // after checkout until an administrator releases it.
        if (room.getStatus() != RoomStatus.MAINTENANCE) {
            room.setStatus(RoomStatus.AVAILABLE);
        }
        roomRepository.update(room);

        reservation.setRoom(room);
        reservation.setStatus(ReservationStatus.CHECKED_OUT);
        reservationRepository.update(reservation);
    }

    /**
     * Calculates the final bill for a reservation.
     *
     * <p>The final bill is the stored room charge plus every extra service order
     * attached to the reservation, rounded to two decimals.</p>
     *
     * @param reservationId identifier of the reservation
     * @return final bill amount
     * @throws RecordNotFoundException when the reservation does not exist
     */
    public double calculateFinalBill(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");

        Reservation reservation = requireReservation(reservationId);
        double serviceTotal = 0.0;
        for (ServiceOrder order : serviceOrderRepository.getAll()) {
            if (order.getReservationId() == reservationId) {
                serviceTotal += order.getCharge();
            }
        }
        return roundMoney(reservation.getTotalPrice() + serviceTotal);
    }

    private Reservation requireReservation(int reservationId) {
        return reservationRepository.getById(reservationId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Reservation #" + reservationId + " was not found."));
    }

    private Room requireRoom(int roomNumber) {
        return roomRepository.getById(roomNumber)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Room #" + roomNumber + " was not found."));
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
