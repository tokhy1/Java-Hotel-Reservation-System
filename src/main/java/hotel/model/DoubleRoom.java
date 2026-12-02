package hotel.model;

import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;

/**
 * Double room priced at the base nightly rate plus 20%.
 */
public class DoubleRoom extends Room {

    public DoubleRoom(int roomNumber, int floor, double pricePerNight, RoomStatus status) {
        super(roomNumber, floor, pricePerNight, status);
    }

    @Override
    public RoomType getType() {
        return RoomType.DOUBLE;
    }

    @Override
    public double calculatePrice(int nights) {
        return calculateBasePrice(nights, 1.20);
    }
}
