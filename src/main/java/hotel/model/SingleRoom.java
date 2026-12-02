package hotel.model;

import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;

/**
 * Single room priced at the base nightly rate.
 */
public class SingleRoom extends Room {

    public SingleRoom(int roomNumber, int floor, double pricePerNight, RoomStatus status) {
        super(roomNumber, floor, pricePerNight, status);
    }

    @Override
    public RoomType getType() {
        return RoomType.SINGLE;
    }

    @Override
    public double calculatePrice(int nights) {
        return calculateBasePrice(nights, 1.00);
    }
}
