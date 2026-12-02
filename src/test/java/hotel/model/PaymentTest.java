package hotel.model;

import hotel.exception.InvalidInputException;
import hotel.model.enums.PaymentMethod;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentTest {

    private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 12, 2, 14, 30);

    @Test
    void cashPaymentUsesTheCashMethod() {
        CashPayment payment = new CashPayment(1, 10, 160.00, PAID_AT);

        assertEquals(PaymentMethod.CASH, payment.getMethod());
        assertEquals(160.00, payment.getAmount());
        assertDoesNotThrow(payment::processPayment);
    }

    @Test
    void cardPaymentStoresOnlyTheLastFourDigits() {
        CardPayment payment = new CardPayment(2, 10, 80.00, PAID_AT, "1234");

        assertEquals(PaymentMethod.CARD, payment.getMethod());
        assertEquals("1234", payment.getCardLast4());
        assertDoesNotThrow(payment::processPayment);
    }

    @Test
    void cardPaymentRejectsMalformedLastFourDigits() {
        assertThrows(InvalidInputException.class,
                () -> new CardPayment(2, 10, 80.00, PAID_AT, "12a4"));
        assertThrows(InvalidInputException.class,
                () -> new CardPayment(2, 10, 80.00, PAID_AT, "123"));
    }

    @Test
    void paymentRejectsNonPositiveAmounts() {
        assertThrows(InvalidInputException.class,
                () -> new CashPayment(1, 10, 0.00, PAID_AT));
        assertThrows(InvalidInputException.class,
                () -> new CashPayment(1, 10, -5.00, PAID_AT));
    }

    @Test
    void paymentRequiresAReservation() {
        assertThrows(InvalidInputException.class,
                () -> new CashPayment(1, 0, 10.00, PAID_AT));
    }

    @Test
    void amountIsRoundedToTwoDecimals() {
        CashPayment payment = new CashPayment(1, 10, 10.556, PAID_AT);

        assertEquals(10.56, payment.getAmount());
    }
}
