package hotel.model;

import hotel.exception.InvalidInputException;
import hotel.model.enums.RoomStatus;
import hotel.model.enums.RoomType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoomTest {

    @Test
    void singleRoomUsesTheBasePrice() {
        Room room = new SingleRoom(101, 1, 100.00, RoomStatus.AVAILABLE);

        assertEquals(RoomType.SINGLE, room.getType());
        assertEquals(300.00, room.calculatePrice(3));
    }

    @Test
    void doubleRoomAddsTwentyPercent() {
        Room room = new DoubleRoom(201, 2, 100.00, RoomStatus.AVAILABLE);

        assertEquals(RoomType.DOUBLE, room.getType());
        assertEquals(240.00, room.calculatePrice(2));
    }

    @Test
    void suiteAddsFiftyPercent() {
        Room room = new Suite(301, 3, 100.00, RoomStatus.AVAILABLE);

        assertEquals(RoomType.SUITE, room.getType());
        assertEquals(450.00, room.calculatePrice(3));
    }

    @Test
    void priceIsRoundedToTwoDecimals() {
        Room room = new DoubleRoom(202, 2, 99.99, RoomStatus.AVAILABLE);

        assertEquals(359.96, room.calculatePrice(3));
    }

    @Test
    void priceRejectsNonPositiveNights() {
        Room room = new SingleRoom(102, 1, 80.00, RoomStatus.AVAILABLE);

        assertThrows(InvalidInputException.class, () -> room.calculatePrice(0));
        assertThrows(InvalidInputException.class, () -> room.calculatePrice(-1));
    }
}
