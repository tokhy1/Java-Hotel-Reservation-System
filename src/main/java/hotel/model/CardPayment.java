package hotel.model;

import hotel.exception.InvalidPaymentException;
import hotel.model.enums.PaymentMethod;
import hotel.util.Validator;

import java.time.LocalDateTime;

/**
 * A card payment. Only the last four card digits are stored.
 */
public class CardPayment extends Payment {

    private String cardLast4;

    public CardPayment(int id, int reservationId, double amount,
                       LocalDateTime paymentDate, String cardLast4) {
        super(id, reservationId, amount, PaymentMethod.CARD, paymentDate);
        setCardLast4(cardLast4);
    }

    public CardPayment(int reservationId, double amount,
                       LocalDateTime paymentDate, String cardLast4) {
        this(0, reservationId, amount, paymentDate, cardLast4);
    }

    public String getCardLast4() {
        return cardLast4;
    }

    public void setCardLast4(String cardLast4) {
        this.cardLast4 = Validator.requireValidCardLast4(cardLast4);
    }

    @Override
    public void processPayment() {
        validateCommonFields();
        if (cardLast4 == null || !cardLast4.matches("\\d{4}")) {
            throw new InvalidPaymentException(
                    "Card last four digits must be exactly four digits.");
        }
    }

    @Override
    public String toString() {
        return String.format("CardPayment{id=%d, reservationId=%d, amount=%.2f, "
                        + "paymentDate=%s, cardLast4='%s'}",
                getId(), getReservationId(), getAmount(), getPaymentDate(), cardLast4);
    }
}
