package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.exception.RoomNotAvailableException;
import hotel.model.Customer;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.repository.Repository;
import hotel.util.DateUtil;
import hotel.util.Validator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Business rules, availability checks, and authorization for hotel reservations.
 *
 * <p>Reads require a logged-in user. Every mutation requires
 * {@link Permission#MANAGE_RESERVATIONS}. Room pricing delegates to
 * {@link Room#calculatePrice(int)}, and room availability enforces both
 * maintenance status and non-overlapping stay dates.</p>
 */
public class ReservationService {

    private final Repository<Reservation> reservationRepository;
    private final Repository<Room> roomRepository;
    private final Repository<Customer> customerRepository;

    /**
     * Creates a reservation service backed by the given repositories.
     *
     * @param reservationRepository repository for reservations
     * @param roomRepository        repository for rooms
     * @param customerRepository    repository for customers
     */
    public ReservationService(Repository<Reservation> reservationRepository,
                              Repository<Room> roomRepository,
                              Repository<Customer> customerRepository) {
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
        this.roomRepository = Objects.requireNonNull(
                roomRepository, "Room repository is required.");
        this.customerRepository = Objects.requireNonNull(
                customerRepository, "Customer repository is required.");
    }

    /**
     * Validates room availability, calculates the total room price, and creates
     * a confirmed reservation.
     *
     * @param reservation reservation to create
     * @throws RecordNotFoundException   when the customer or room does not exist
     * @throws RoomNotAvailableException when the room is in maintenance or overlaps
     *                                   an active reservation
     */
    public void addReservation(Reservation reservation) {
        AuthorizationService.check(Permission.MANAGE_RESERVATIONS);
        Validator.requireNotNull(reservation, "Reservation");
        Validator.requireDateOrder(reservation.getCheckIn(), reservation.getCheckOut());

        Customer customer = requireCustomer(reservation.getCustomerId());
        Room room = requireRoom(reservation.getRoomNumber());
        requireBookableRoom(room, reservation.getCheckIn(), reservation.getCheckOut(), 0);

        reservation.setCustomer(customer);
        reservation.setRoom(room);
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setTotalPrice(
                calculateTotal(room, reservation.getCheckIn(), reservation.getCheckOut()));

        reservationRepository.add(reservation);
    }

    /**
     * Updates an existing reservation's customer, room, or stay dates after
     * verifying availability and recalculating the room charge.
     *
     * @param reservation reservation with updated details
     * @throws RecordNotFoundException   when the reservation, customer, or room
     *                                   does not exist
     * @throws InvalidOperationException when the reservation is already cancelled,
     *                                   checked out, or a checked-in reservation
     *                                   changes its room or stay dates
     * @throws RoomNotAvailableException when the target room is in maintenance or
     *                                   overlaps another active reservation
     */
    public void updateReservation(Reservation reservation) {
        AuthorizationService.check(Permission.MANAGE_RESERVATIONS);
        Validator.requireNotNull(reservation, "Reservation");
        Validator.requirePositive(reservation.getId(), "Reservation id");
        Validator.requireDateOrder(reservation.getCheckIn(), reservation.getCheckOut());

        Reservation existing = requireReservation(reservation.getId());
        if (existing.getStatus() == ReservationStatus.CANCELLED
                || existing.getStatus() == ReservationStatus.CHECKED_OUT) {
            throw new InvalidOperationException(
                    "Cannot update a reservation with status " + existing.getStatus() + ".");
        }

        boolean checkedIn = existing.getStatus() == ReservationStatus.CHECKED_IN;
        if (checkedIn && (reservation.getRoomNumber() != existing.getRoomNumber()
                || !reservation.getCheckIn().equals(existing.getCheckIn())
                || !reservation.getCheckOut().equals(existing.getCheckOut()))) {
            throw new InvalidOperationException(
                    "Room and stay dates cannot be changed after check-in. "
                            + "Only customer details may be updated.");
        }

        Customer customer = requireCustomer(reservation.getCustomerId());
        Room room = requireRoom(reservation.getRoomNumber());
        if (!checkedIn) {
            requireBookableRoom(
                    room, reservation.getCheckIn(), reservation.getCheckOut(), existing.getId());
        }

        reservation.setCustomer(customer);
        reservation.setRoom(room);
        reservation.setStatus(existing.getStatus());
        // Keep the agreed room charge while the guest is in-house.
        reservation.setTotalPrice(checkedIn
                ? existing.getTotalPrice()
                : calculateTotal(room, reservation.getCheckIn(), reservation.getCheckOut()));

        reservationRepository.update(reservation);
    }

    /**
     * Cancels a confirmed reservation, freeing its room dates for future bookings.
     *
     * @param reservationId identifier of the reservation to cancel
     * @throws RecordNotFoundException   when the reservation does not exist
     * @throws InvalidOperationException when the reservation is not {@code CONFIRMED}
     */
    public void cancelReservation(int reservationId) {
        AuthorizationService.check(Permission.MANAGE_RESERVATIONS);
        Validator.requirePositive(reservationId, "Reservation id");

        Reservation existing = requireReservation(reservationId);
        if (existing.getStatus() != ReservationStatus.CONFIRMED) {
            throw new InvalidOperationException(
                    "Only confirmed reservations can be cancelled. Current status: "
                            + existing.getStatus() + ".");
        }

        existing.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.update(existing);
    }

    /**
     * Returns every stored reservation.
     *
     * @return list of reservations, never {@code null}
     */
    public List<Reservation> getAllReservations() {
        Session.requireCurrentUser();
        return reservationRepository.getAll();
    }

    /**
     * Finds one reservation by identifier.
     *
     * @param reservationId reservation identifier
     * @return matching reservation, or an empty optional
     */
    public Optional<Reservation> getReservation(int reservationId) {
        Session.requireCurrentUser();
        Validator.requirePositive(reservationId, "Reservation id");
        return reservationRepository.getById(reservationId);
    }

    /**
     * Checks whether a room can be booked for the requested stay dates.
     *
     * @param roomNumber room number
     * @param checkIn    arrival date
     * @param checkOut   departure date
     * @return {@code true} when the room is not in maintenance and has no overlapping
     *         non-cancelled reservation
     */
    public boolean isRoomAvailable(int roomNumber, LocalDate checkIn, LocalDate checkOut) {
        Session.requireCurrentUser();
        Validator.requirePositive(roomNumber, "Room number");
        Validator.requireDateOrder(checkIn, checkOut);

        Room room = requireRoom(roomNumber);
        if (room.getStatus() == RoomStatus.MAINTENANCE) {
            return false;
        }
        return !hasOverlap(roomNumber, checkIn, checkOut, 0);
    }

    /**
     * Calculates the total room charge for a stay using the room's polymorphic rate.
     *
     * @param room     room to price
     * @param checkIn  arrival date
     * @param checkOut departure date
     * @return rounded room charge
     */
    public double calculateTotal(Room room, LocalDate checkIn, LocalDate checkOut) {
        Session.requireCurrentUser();
        Validator.requireNotNull(room, "Room");
        int nights = DateUtil.nightsBetween(checkIn, checkOut);
        return roundMoney(room.calculatePrice(nights));
    }

    private Reservation requireReservation(int reservationId) {
        return reservationRepository.getById(reservationId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Reservation #" + reservationId + " was not found."));
    }

    private Customer requireCustomer(int customerId) {
        return customerRepository.getById(customerId)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Customer #" + customerId + " was not found."));
    }

    private Room requireRoom(int roomNumber) {
        return roomRepository.getById(roomNumber)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Room #" + roomNumber + " was not found."));
    }

    private void requireBookableRoom(Room room, LocalDate checkIn, LocalDate checkOut,
                                     int excludedReservationId) {
        if (room.getStatus() == RoomStatus.MAINTENANCE) {
            throw new RoomNotAvailableException(
                    "Room #" + room.getRoomNumber() + " is currently in maintenance.");
        }
        if (hasOverlap(room.getRoomNumber(), checkIn, checkOut, excludedReservationId)) {
            throw new RoomNotAvailableException(String.format(
                    "Room #%d is not available from %s to %s.",
                    room.getRoomNumber(),
                    DateUtil.formatDate(checkIn),
                    DateUtil.formatDate(checkOut)));
        }
    }

    private boolean hasOverlap(int roomNumber, LocalDate checkIn, LocalDate checkOut,
                               int excludedReservationId) {
        List<Reservation> roomReservations = buildReservationsByRoomMap()
                .getOrDefault(roomNumber, List.of());

        for (Reservation existing : roomReservations) {
            if (existing.getId() == excludedReservationId
                    || existing.getStatus() == ReservationStatus.CANCELLED) {
                continue;
            }
            if (checkIn.isBefore(existing.getCheckOut())
                    && checkOut.isAfter(existing.getCheckIn())) {
                return true;
            }
        }
        return false;
    }

    private Map<Integer, List<Reservation>> buildReservationsByRoomMap() {
        Map<Integer, List<Reservation>> byRoom = new HashMap<>();
        for (Reservation reservation : reservationRepository.getAll()) {
            byRoom.computeIfAbsent(reservation.getRoomNumber(), key -> new ArrayList<>())
                    .add(reservation);
        }
        return byRoom;
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
