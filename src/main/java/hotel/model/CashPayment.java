package hotel.model;

import hotel.model.enums.PaymentMethod;

import java.time.LocalDateTime;

/**
 * A cash payment.
 */
public class CashPayment extends Payment {

    public CashPayment(int id, int reservationId, double amount, LocalDateTime paymentDate) {
        super(id, reservationId, amount, PaymentMethod.CASH, paymentDate);
    }

    public CashPayment(int reservationId, double amount, LocalDateTime paymentDate) {
        this(0, reservationId, amount, paymentDate);
    }

    @Override
    public void processPayment() {
        validateCommonFields();
    }
}
