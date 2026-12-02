package hotel.model;

import hotel.exception.InvalidPaymentException;
import hotel.model.enums.PaymentMethod;
import hotel.util.Validator;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Base class for a payment recorded against a reservation.
 *
 * <p>The concrete subtype fixes the payment method and validates the extra data
 * that method requires.</p>
 */
public abstract class Payment {

    private int id;
    private int reservationId;
    private double amount;
    private final PaymentMethod method;
    private LocalDateTime paymentDate;

    /**
     * Creates a payment.
     *
     * @param id            database identifier, or {@code 0} for a new record
     * @param reservationId reservation being paid
     * @param amount        paid amount
     * @param method        payment method supplied by the subtype
     * @param paymentDate   date and time of payment
     */
    protected Payment(int id, int reservationId, double amount,
                      PaymentMethod method, LocalDateTime paymentDate) {
        setId(id);
        setReservationId(reservationId);
        setAmount(amount);
        this.method = Objects.requireNonNull(method, "Payment method is required.");
        setPaymentDate(paymentDate);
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

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        Validator.requirePositive(amount, "Payment amount");
        this.amount = roundMoney(amount);
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = Objects.requireNonNull(paymentDate, "Payment date is required.");
    }

    /**
     * Validates the payment data for this method.
     *
     * @throws hotel.exception.InvalidPaymentException when the data is invalid
     */
    public abstract void processPayment();

    /**
     * Validates the fields shared by every payment method.
     *
     * @throws InvalidPaymentException when a shared field is invalid
     */
    protected final void validateCommonFields() {
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new InvalidPaymentException("Payment amount must be greater than zero.");
        }
        if (reservationId <= 0) {
            throw new InvalidPaymentException("A reservation is required for a payment.");
        }
        if (paymentDate == null) {
            throw new InvalidPaymentException("Payment date is required.");
        }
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
        return String.format("Payment{id=%d, reservationId=%d, amount=%.2f, "
                        + "method=%s, paymentDate=%s}",
                id, reservationId, amount, method, paymentDate);
    }
}
