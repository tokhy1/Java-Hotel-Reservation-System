package hotel.model;

import hotel.util.Validator;

/**
 * Base class for a priced extra service such as food or laundry.
 */
public abstract class ExtraService {

    private final String serviceType;
    private double unitPrice;

    /**
     * Creates a service pricing model.
     *
     * @param serviceType value stored in the database ({@code FOOD} or
     *                    {@code LAUNDRY})
     * @param unitPrice   price per unit
     */
    protected ExtraService(String serviceType, double unitPrice) {
        this.serviceType = Validator.requireNonBlank(serviceType, "Service type");
        setUnitPrice(unitPrice);
    }

    public String getServiceType() {
        return serviceType;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(double unitPrice) {
        Validator.requireNonNegative(unitPrice, "Unit price");
        this.unitPrice = roundMoney(unitPrice);
    }

    /**
     * Calculates the charge for an ordered quantity.
     *
     * @param quantity positive quantity
     * @return rounded charge
     */
    public abstract double calculateCharge(int quantity);

    /**
     * Shared quantity validation and money rounding for subclasses.
     *
     * @param quantity positive quantity
     * @return rounded charge
     */
    protected final double calculateChargeFor(int quantity) {
        Validator.requirePositive(quantity, "Quantity");
        return roundMoney(unitPrice * quantity);
    }

    /**
     * Rounds a money value to two decimal places.
     *
     * @param value amount to round
     * @return rounded amount
     */
    protected static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return String.format("ExtraService{type='%s', unitPrice=%.2f}", serviceType, unitPrice);
    }
}
