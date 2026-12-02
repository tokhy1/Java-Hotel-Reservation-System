package hotel.model;

import hotel.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExtraServiceTest {

    @Test
    void foodServiceCalculatesItsCharge() {
        ExtraService service = new FoodService(12.50);

        assertEquals(FoodService.TYPE, service.getServiceType());
        assertEquals(37.50, service.calculateCharge(3));
    }

    @Test
    void laundryServiceCalculatesItsCharge() {
        ExtraService service = new LaundryService(8.25);

        assertEquals(LaundryService.TYPE, service.getServiceType());
        assertEquals(24.75, service.calculateCharge(3));
    }

    @Test
    void chargeUsesTheStoredUnitPrice() {
        ExtraService service = new FoodService(10.01);

        assertEquals(30.03, service.calculateCharge(3));
    }

    @Test
    void chargeRejectsNonPositiveQuantity() {
        ExtraService service = new FoodService(10.00);

        assertThrows(InvalidInputException.class, () -> service.calculateCharge(0));
        assertThrows(InvalidInputException.class, () -> service.calculateCharge(-1));
    }

    @Test
    void unitPriceCannotBeNegative() {
        assertThrows(InvalidInputException.class, () -> new FoodService(-1.00));
    }

    @Test
    void serviceOrderValidatesItsFields() {
        ServiceOrder order = new ServiceOrder(1, 10, "food", "Breakfast", 2, 20.00);

        assertEquals("FOOD", order.getServiceType());
        assertEquals("Breakfast", order.getItemName());
        assertEquals(2, order.getQuantity());
        assertEquals(20.00, order.getCharge());

        assertThrows(InvalidInputException.class,
                () -> new ServiceOrder(1, 10, "SPA", "Massage", 1, 50.00));
        assertThrows(InvalidInputException.class,
                () -> new ServiceOrder(1, 10, "FOOD", " ", 1, 50.00));
        assertThrows(InvalidInputException.class,
                () -> new ServiceOrder(1, 10, "FOOD", "Breakfast", 0, 50.00));
        assertThrows(InvalidInputException.class,
                () -> new ServiceOrder(1, 10, "FOOD", "Breakfast", 1, -1.00));
    }
}
