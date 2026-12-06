package hotel.service;

import hotel.auth.AuthorizationService;
import hotel.auth.Session;
import hotel.exception.DuplicateRecordException;
import hotel.exception.InvalidOperationException;
import hotel.exception.RecordNotFoundException;
import hotel.model.Reservation;
import hotel.model.Room;
import hotel.model.enums.Permission;
import hotel.model.enums.ReservationStatus;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import hotel.repository.Repository;
import hotel.util.Validator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Business rules and authorization checks for hotel rooms.
 *
 * <p>Reads require an authenticated session. Adding, updating, and deleting
 * rooms require {@link Permission#MANAGE_ROOMS}.</p>
 */
public class RoomService {

    private final Repository<Room> roomRepository;
    private final Repository<Reservation> reservationRepository;

    /**
     * Creates a room service backed by the given repositories.
     *
     * @param roomRepository        repository for rooms
     * @param reservationRepository repository for reservations
     */
    public RoomService(Repository<Room> roomRepository,
                       Repository<Reservation> reservationRepository) {
        this.roomRepository = Objects.requireNonNull(
                roomRepository, "Room repository is required.");
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "Reservation repository is required.");
    }

    /**
     * Registers a new room after verifying its room number is unused.
     *
     * @param room room to store
     * @throws DuplicateRecordException when the room number already exists
     */
    public void addRoom(Room room) {
        AuthorizationService.check(Permission.MANAGE_ROOMS);
        Validator.requireNotNull(room, "Room");

        if (roomRepository.getById(room.getRoomNumber()).isPresent()) {
            throw new DuplicateRecordException(
                    "Room #" + room.getRoomNumber() + " already exists.");
        }
        roomRepository.add(room);
    }

    /**
     * Updates an existing room.
     *
     * @param room room with updated fields
     * @throws RecordNotFoundException   when the room does not exist
     * @throws InvalidOperationException when a checked-in room is changed to
     *                                   {@code AVAILABLE} or {@code MAINTENANCE}
     */
    public void updateRoom(Room room) {
        AuthorizationService.check(Permission.MANAGE_ROOMS);
        Validator.requireNotNull(room, "Room");
        Validator.requirePositive(room.getRoomNumber(), "Room number");

        Room existing = requireRoom(room.getRoomNumber());
        if (room.getStatus() != existing.getStatus()) {
            requireNoCheckedInReservation(existing.getRoomNumber(), room.getStatus());
        }
        roomRepository.update(room);
    }

    /**
     * Deletes a room when it is not occupied and no reservation references it.
     *
     * @param roomNumber room identifier
     * @throws RecordNotFoundException   when the room does not exist
     * @throws InvalidOperationException when the room is occupied or referenced
     *                                   by a reservation
     */
    public void deleteRoom(int roomNumber) {
        AuthorizationService.check(Permission.MANAGE_ROOMS);
        Validator.requirePositive(roomNumber, "Room number");

        Room room = requireRoom(roomNumber);
        if (room.getStatus() == RoomStatus.OCCUPIED) {
            throw new InvalidOperationException(
                    "Cannot delete room #" + roomNumber + " because it is currently occupied.");
        }

        Optional<Reservation> blocking = findReservationFor(roomNumber);
        if (blocking.isPresent()) {
            throw new InvalidOperationException(String.format(
                    "Cannot delete room #%d because reservation #%d still references it.",
                    roomNumber, blocking.get().getId()));
        }

        roomRepository.delete(roomNumber);
    }

    /**
     * Returns every stored room.
     *
     * @return list of rooms, never {@code null}
     */
    public List<Room> getAllRooms() {
        Session.requireCurrentUser();
        return new ArrayList<>(roomRepository.getAll());
    }

    /**
     * Finds a room by its room number.
     *
     * @param roomNumber room number
     * @return matching room, or an empty optional when absent
     */
    public Optional<Room> getRoom(int roomNumber) {
        Session.requireCurrentUser();
        Validator.requirePositive(roomNumber, "Room number");
        return roomRepository.getById(roomNumber);
    }

    /**
     * Searches for a room by its room number.
     *
     * @param roomNumber room number
     * @return matching room, or an empty optional when absent
     */
    public Optional<Room> searchRoom(int roomNumber) {
        return getRoom(roomNumber);
    }

    /**
     * Searches for rooms matching the given category.
     *
     * @param type room type to match
     * @return matching rooms, never {@code null}
     */
    public List<Room> searchRoom(RoomType type) {
        return getRoomsByType(type);
    }

    /**
     * Returns rooms available for booking across the given date range.
     *
     * <p>Rooms in {@link RoomStatus#MAINTENANCE} and rooms with a non-cancelled
     * reservation overlapping {@code [checkIn, checkOut)} are excluded.</p>
     *
     * @param checkIn  arrival date
     * @param checkOut departure date
     * @return available rooms, never {@code null}
     */
    public List<Room> getAvailableRooms(LocalDate checkIn, LocalDate checkOut) {
        Session.requireCurrentUser();
        Validator.requireNotNull(checkIn, "Check-in date");
        Validator.requireNotNull(checkOut, "Check-out date");
        Validator.requireDateOrder(checkIn, checkOut);

        List<Reservation> reservations = reservationRepository.getAll();
        List<Room> available = new ArrayList<>();
        for (Room room : roomRepository.getAll()) {
            if (room.getStatus() != RoomStatus.MAINTENANCE
                    && !hasOverlappingReservation(room.getRoomNumber(), checkIn, checkOut, reservations)) {
                available.add(room);
            }
        }
        return available;
    }

    /**
     * Filters rooms by category.
     *
     * @param type room category
     * @return matching rooms, never {@code null}
     */
    public List<Room> getRoomsByType(RoomType type) {
        Session.requireCurrentUser();
        Validator.requireNotNull(type, "Room type");

        List<Room> matching = new ArrayList<>();
        for (Room room : roomRepository.getAll()) {
            if (room.getType() == type) {
                matching.add(room);
            }
        }
        return matching;
    }

    /**
     * Filters rooms by physical status.
     *
     * @param status room status
     * @return matching rooms, never {@code null}
     */
    public List<Room> getRoomsByStatus(RoomStatus status) {
        Session.requireCurrentUser();
        Validator.requireNotNull(status, "Room status");

        List<Room> matching = new ArrayList<>();
        for (Room room : roomRepository.getAll()) {
            if (room.getStatus() == status) {
                matching.add(room);
            }
        }
        return matching;
    }

    /**
     * Returns all rooms sorted by base nightly price ascending, then by room number.
     *
     * @return sorted list of rooms, never {@code null}
     */
    public List<Room> getRoomsSortedByPrice() {
        Session.requireCurrentUser();

        List<Room> sorted = new ArrayList<>(roomRepository.getAll());
        sorted.sort(Comparator.comparingDouble(Room::getPricePerNight)
                .thenComparingInt(Room::getRoomNumber));
        return sorted;
    }

    /**
     * Returns a map of all rooms keyed by room number for fast lookup.
     *
     * @return map of room number to room, never {@code null}
     */
    public Map<Integer, Room> getRoomMap() {
        Session.requireCurrentUser();

        Map<Integer, Room> roomMap = new HashMap<>();
        for (Room room : roomRepository.getAll()) {
            roomMap.put(room.getRoomNumber(), room);
        }
        return roomMap;
    }

    private Room requireRoom(int roomNumber) {
        return roomRepository.getById(roomNumber)
                .orElseThrow(() -> new RecordNotFoundException(
                        "Room #" + roomNumber + " was not found."));
    }

    private Optional<Reservation> findReservationFor(int roomNumber) {
        for (Reservation reservation : reservationRepository.getAll()) {
            if (reservation.getRoomNumber() == roomNumber) {
                return Optional.of(reservation);
            }
        }
        return Optional.empty();
    }

    private void requireNoCheckedInReservation(int roomNumber, RoomStatus newStatus) {
        if (newStatus != RoomStatus.AVAILABLE && newStatus != RoomStatus.MAINTENANCE) {
            return;
        }
        for (Reservation reservation : reservationRepository.getAll()) {
            if (reservation.getRoomNumber() == roomNumber
                    && reservation.getStatus() == ReservationStatus.CHECKED_IN) {
                throw new InvalidOperationException(
                        "Cannot change room #" + roomNumber + " to " + newStatus
                                + " while reservation #" + reservation.getId()
                                + " is checked in.");
            }
        }
    }

    private static boolean hasOverlappingReservation(int roomNumber,
                                                     LocalDate checkIn,
                                                     LocalDate checkOut,
                                                     List<Reservation> reservations) {
        for (Reservation reservation : reservations) {
            if (reservation.getRoomNumber() == roomNumber
                    && reservation.getStatus() != ReservationStatus.CANCELLED
                    && checkIn.isBefore(reservation.getCheckOut())
                    && checkOut.isAfter(reservation.getCheckIn())) {
                return true;
            }
        }
        return false;
    }
}
