package hotel.model;

import hotel.model.enums.ReservationStatus;
import hotel.util.DateUtil;
import hotel.util.Validator;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A booking of one room by one customer for a date range.
 *
 * <p>The stored total price covers the room charge only. Extra service orders
 * are added by the service layer when the final bill is calculated.</p>
 */
public class Reservation {

    private int id;
    private Customer customer;
    private Room room;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private ReservationStatus status;
    private double totalPrice;

    /**
     * Creates a reservation loaded from the database.
     *
     * @param id         database identifier, or {@code 0} for a new record
     * @param customer   guest who placed the booking
     * @param room       booked room
     * @param checkIn    arrival date
     * @param checkOut   departure date
     * @param status     lifecycle status
     * @param totalPrice stored room charge
     */
    public Reservation(int id, Customer customer, Room room,
                       LocalDate checkIn, LocalDate checkOut,
                       ReservationStatus status, double totalPrice) {
        setId(id);
        setCustomer(customer);
        setRoom(room);
        setStayDates(checkIn, checkOut);
        setStatus(status);
        setTotalPrice(totalPrice);
    }

    /**
     * Creates a new confirmed reservation and calculates its room charge.
     *
     * @param customer guest who placed the booking
     * @param room     booked room
     * @param checkIn  arrival date
     * @param checkOut departure date
     */
    public Reservation(Customer customer, Room room, LocalDate checkIn, LocalDate checkOut) {
        setCustomer(customer);
        setRoom(room);
        setStayDates(checkIn, checkOut);
        this.status = ReservationStatus.CONFIRMED;
        this.totalPrice = room.calculatePrice(getNights());
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        Validator.requireNonNegative(id, "Id");
        this.id = id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = Objects.requireNonNull(customer, "Customer is required.");
    }

    /**
     * Returns the database identifier of the booking customer.
     *
     * @return customer id
     */
    public int getCustomerId() {
        return customer.getId();
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = Objects.requireNonNull(room, "Room is required.");
    }

    /**
     * Returns the database identifier of the booked room.
     *
     * @return room number
     */
    public int getRoomNumber() {
        return room.getRoomNumber();
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    /**
     * Changes the arrival date after checking the date range.
     *
     * <p>Use {@link #setStayDates(LocalDate, LocalDate)} when both dates change
     * at once, so a temporary invalid range cannot be created.</p>
     *
     * @param checkIn arrival date
     */
    public void setCheckIn(LocalDate checkIn) {
        setStayDates(checkIn, checkOut);
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    /**
     * Changes the departure date after checking the date range.
     *
     * <p>Use {@link #setStayDates(LocalDate, LocalDate)} when both dates change
     * at once.</p>
     *
     * @param checkOut departure date
     */
    public void setCheckOut(LocalDate checkOut) {
        setStayDates(checkIn, checkOut);
    }

    /**
     * Validates and stores both stay dates together.
     *
     * @param checkIn  arrival date
     * @param checkOut departure date
     */
    public void setStayDates(LocalDate checkIn, LocalDate checkOut) {
        Validator.requireDateOrder(checkIn, checkOut);
        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    /**
     * Returns the number of nights in the stay.
     *
     * @return positive night count
     */
    public int getNights() {
        return DateUtil.nightsBetween(checkIn, checkOut);
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public void setStatus(ReservationStatus status) {
        this.status = Objects.requireNonNull(status, "Reservation status is required.");
    }

    public double getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(double totalPrice) {
        Validator.requireNonNegative(totalPrice, "Total price");
        this.totalPrice = Math.round(totalPrice * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return String.format("Reservation{id=%d, customerId=%d, roomNumber=%d, "
                        + "checkIn=%s, checkOut=%s, status=%s, totalPrice=%.2f}",
                id, getCustomerId(), getRoomNumber(), checkIn, checkOut, status, totalPrice);
    }
}
