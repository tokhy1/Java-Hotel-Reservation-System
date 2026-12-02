package hotel.model;

/**
 * Laundry service priced per item.
 */
public class LaundryService extends ExtraService {

    public static final String TYPE = "LAUNDRY";

    public LaundryService(double unitPrice) {
        super(TYPE, unitPrice);
    }

    @Override
    public double calculateCharge(int quantity) {
        return calculateChargeFor(quantity);
    }
}
