package hotel.model;

/**
 * Food service priced per item.
 */
public class FoodService extends ExtraService {

    public static final String TYPE = "FOOD";

    public FoodService(double unitPrice) {
        super(TYPE, unitPrice);
    }

    @Override
    public double calculateCharge(int quantity) {
        return calculateChargeFor(quantity);
    }
}
