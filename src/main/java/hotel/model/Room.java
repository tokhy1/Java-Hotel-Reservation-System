package hotel.model;

import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import hotel.util.Validator;

import java.util.Objects;

/**
 * Base class for hotel rooms.
 *
 * <p>Each subtype supplies its own {@link RoomType} and price multiplier.</p>
 */
public abstract class Room {

    private int roomNumber;
    private int floor;
    private double pricePerNight;
    private RoomStatus status;

    protected Room(int roomNumber, int floor, double pricePerNight, RoomStatus status) {
        setRoomNumber(roomNumber);
        setFloor(floor);
        setPricePerNight(pricePerNight);
        setStatus(status);
    }

    public int getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(int roomNumber) {
        Validator.requirePositive(roomNumber, "Room number");
        this.roomNumber = roomNumber;
    }

    public int getFloor() {
        return floor;
    }

    public void setFloor(int floor) {
        Validator.requirePositive(floor, "Floor");
        this.floor = floor;
    }

    public double getPricePerNight() {
        return pricePerNight;
    }

    public void setPricePerNight(double pricePerNight) {
        Validator.requirePositive(pricePerNight, "Price per night");
        this.pricePerNight = pricePerNight;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = Objects.requireNonNull(status, "Room status is required.");
    }

    /**
     * Returns the room category represented by this object.
     *
     * @return room type
     */
    public abstract RoomType getType();

    /**
     * Calculates the stay price using the subtype's multiplier.
     *
     * @param nights number of nights
     * @return rounded total price
     */
    public abstract double calculatePrice(int nights);

    /**
     * Applies a room-type multiplier to the base nightly price.
     *
     * @param nights     positive number of nights
     * @param multiplier room-type multiplier
     * @return rounded total price
     */
    protected final double calculateBasePrice(int nights, double multiplier) {
        Validator.requirePositive(nights, "Nights");
        return roundMoney(pricePerNight * multiplier * nights);
    }

    /**
     * Rounds a money value to two decimal places.
     *
     * @param amount amount to round
     * @return rounded amount
     */
    protected static double roundMoney(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return String.format("Room{number=%d, type=%s, floor=%d, price=%.2f, status=%s}",
                roomNumber, getType(), floor, pricePerNight, status);
    }
}
