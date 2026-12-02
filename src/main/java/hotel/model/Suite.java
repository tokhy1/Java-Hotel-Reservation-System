package hotel.model;

import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;

/**
 * Suite priced at the base nightly rate plus 50%.
 */
public class Suite extends Room {

    public Suite(int roomNumber, int floor, double pricePerNight, RoomStatus status) {
        super(roomNumber, floor, pricePerNight, status);
    }

    @Override
    public RoomType getType() {
        return RoomType.SUITE;
    }

    @Override
    public double calculatePrice(int nights) {
        return calculateBasePrice(nights, 1.50);
    }
}
