package hotel.model;

import hotel.exception.InvalidInputException;
import hotel.util.Validator;

import java.util.Locale;
import java.util.Set;

/**
 * One ordered extra service attached to a reservation.
 *
 * <p>The stored charge is the final line total. The unit price itself is not
 * persisted; it comes from the matching {@link ExtraService} pricing model.</p>
 */
public class ServiceOrder {

    private static final Set<String> SERVICE_TYPES = Set.of(FoodService.TYPE, LaundryService.TYPE);

    private int id;
    private int reservationId;
    private String serviceType;
    private String itemName;
    private int quantity;
    private double charge;

    /**
     * Creates an order loaded from the database.
     *
     * @param id            database identifier, or {@code 0} for a new record
     * @param reservationId reservation that owns the order
     * @param serviceType   {@code FOOD} or {@code LAUNDRY}
     * @param itemName      ordered item
     * @param quantity      positive quantity
     * @param charge        final line charge
     */
    public ServiceOrder(int id, int reservationId, String serviceType,
                        String itemName, int quantity, double charge) {
        setId(id);
        setReservationId(reservationId);
        setServiceType(serviceType);
        setItemName(itemName);
        setQuantity(quantity);
        setCharge(charge);
    }

    /**
     * Creates a new order with identifier {@code 0}.
     *
     * @param reservationId reservation that owns the order
     * @param serviceType   {@code FOOD} or {@code LAUNDRY}
     * @param itemName      ordered item
     * @param quantity      positive quantity
     * @param charge        final line charge
     */
    public ServiceOrder(int reservationId, String serviceType,
                        String itemName, int quantity, double charge) {
        this(0, reservationId, serviceType, itemName, quantity, charge);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        Validator.requireNonNegative(id, "Id");
        this.id = id;
    }

    public int getReservationId() {
        return reservationId;
    }

    public void setReservationId(int reservationId) {
        Validator.requirePositive(reservationId, "Reservation id");
        this.reservationId = reservationId;
    }

    public String getServiceType() {
        return serviceType;
    }

    public void setServiceType(String serviceType) {
        String value = Validator.requireNonBlank(serviceType, "Service type")
                .toUpperCase(Locale.ROOT);
        if (!SERVICE_TYPES.contains(value)) {
            throw new InvalidInputException("Service type must be FOOD or LAUNDRY.");
        }
        this.serviceType = value;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = Validator.requireNonBlank(itemName, "Item name");
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        Validator.requirePositive(quantity, "Quantity");
        this.quantity = quantity;
    }

    public double getCharge() {
        return charge;
    }

    public void setCharge(double charge) {
        Validator.requireNonNegative(charge, "Charge");
        this.charge = Math.round(charge * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return String.format("ServiceOrder{id=%d, reservationId=%d, serviceType='%s', "
                        + "itemName='%s', quantity=%d, charge=%.2f}",
                id, reservationId, serviceType, itemName, quantity, charge);
    }
}
