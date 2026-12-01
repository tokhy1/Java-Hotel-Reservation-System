package hotel.util;

import hotel.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidatorTest {

    @Test
    void requireNonBlankTrimsText() {
        assertEquals("Alice", Validator.requireNonBlank("  Alice  ", "Name"));
    }

    @Test
    void requireNonBlankRejectsBlankText() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireNonBlank("   ", "Name"));
    }

    @Test
    void requireValidEmailAcceptsCommonAddress() {
        assertEquals("alice@example.com",
                Validator.requireValidEmail(" alice@example.com ", "E-mail"));
    }

    @Test
    void requireValidEmailRejectsMalformedAddress() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireValidEmail("alice.example.com", "E-mail"));
    }

    @Test
    void requireValidPhoneAcceptsInternationalPrefix() {
        assertEquals("+201000000001",
                Validator.requireValidPhone("+201000000001", "Phone"));
    }

    @Test
    void requireValidPhoneRejectsLetters() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireValidPhone("0100ABC", "Phone"));
    }

    @Test
    void requireValidNationalIdAcceptsHyphens() {
        assertEquals("AB-12345",
                Validator.requireValidNationalId("AB-12345", "National ID"));
    }

    @Test
    void requireValidUsernameRejectsShortNames() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireValidUsername("ab"));
    }

    @Test
    void requireValidPasswordRejectsShortPasswords() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireValidPassword("12345"));
    }

    @Test
    void requireValidCardLast4AcceptsFourDigits() {
        assertEquals("1234", Validator.requireValidCardLast4("1234"));
    }

    @Test
    void requireValidCardLast4RejectsNonDigits() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireValidCardLast4("12a4"));
    }

    @Test
    void requirePositiveAcceptsPositiveAmount() {
        assertDoesNotThrow(() -> Validator.requirePositive(10.50, "Price"));
    }

    @Test
    void requirePositiveRejectsZeroAndNegativeValues() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requirePositive(0.0, "Price"));
        assertThrows(InvalidInputException.class,
                () -> Validator.requireNonNegative(-1.0, "Price"));
    }

    @Test
    void requireDateOrderAcceptsLaterCheckOut() {
        assertDoesNotThrow(() -> Validator.requireDateOrder(
                LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 4)));
    }

    @Test
    void requireDateOrderRejectsSameOrEarlierCheckOut() {
        assertThrows(InvalidInputException.class,
                () -> Validator.requireDateOrder(
                        LocalDate.of(2026, 12, 2),
                        LocalDate.of(2026, 12, 2)));
        assertThrows(InvalidInputException.class,
                () -> Validator.requireDateOrder(
                        LocalDate.of(2026, 12, 2),
                        LocalDate.of(2026, 12, 1)));
    }
}
