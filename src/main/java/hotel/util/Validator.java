package hotel.util;

import hotel.exception.InvalidInputException;

import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Shared validation helpers used by models, services, and views.
 *
 * <p>All methods throw {@link InvalidInputException} with a message suitable
 * for displaying to the user. They do not access the database.</p>
 */
public final class Validator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^\\+?[0-9]{7,15}$");
    private static final Pattern NATIONAL_ID_PATTERN =
            Pattern.compile("^[A-Za-z0-9-]{5,30}$");
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9_]{3,30}$");
    private static final Pattern CARD_LAST4_PATTERN =
            Pattern.compile("^[0-9]{4}$");

    private Validator() {
        // Utility class.
    }

    /**
     * Requires a non-null value.
     *
     * @param value     value to check
     * @param fieldName field name used in the error message
     * @param <T>       value type
     * @return the same value
     */
    public static <T> T requireNotNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidInputException(fieldName + " is required.");
        }
        return value;
    }

    /**
     * Requires text that is not blank and returns it trimmed.
     *
     * @param value     text to check
     * @param fieldName field name used in the error message
     * @return trimmed text
     */
    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException(fieldName + " is required.");
        }
        return value.trim();
    }

    /**
     * Requires a valid e-mail address and returns it trimmed.
     *
     * @param value     e-mail address
     * @param fieldName field name used in the error message
     * @return trimmed e-mail address
     */
    public static String requireValidEmail(String value, String fieldName) {
        String email = requireNonBlank(value, fieldName);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidInputException(fieldName + " must be a valid e-mail address.");
        }
        return email;
    }

    /**
     * Requires a valid phone number and returns it trimmed.
     *
     * @param value     phone number
     * @param fieldName field name used in the error message
     * @return trimmed phone number
     */
    public static String requireValidPhone(String value, String fieldName) {
        String phone = requireNonBlank(value, fieldName);
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new InvalidInputException(
                    fieldName + " must contain 7 to 15 digits and may start with +.");
        }
        return phone;
    }

    /**
     * Requires a plausible national identifier and returns it trimmed.
     *
     * @param value     national identifier
     * @param fieldName field name used in the error message
     * @return trimmed national identifier
     */
    public static String requireValidNationalId(String value, String fieldName) {
        String nationalId = requireNonBlank(value, fieldName);
        if (!NATIONAL_ID_PATTERN.matcher(nationalId).matches()) {
            throw new InvalidInputException(
                    fieldName + " must contain 5 to 30 letters, digits, or hyphens.");
        }
        return nationalId;
    }

    /**
     * Requires a valid staff username.
     *
     * @param value username
     * @return trimmed username
     */
    public static String requireValidUsername(String value) {
        String username = requireNonBlank(value, "Username");
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new InvalidInputException(
                    "Username must contain 3 to 30 letters, digits, or underscores.");
        }
        return username;
    }

    /**
     * Requires a password of at least six characters.
     *
     * @param value password
     * @return the unchanged password
     */
    public static String requireValidPassword(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException("Password is required.");
        }
        if (value.length() < 6) {
            throw new InvalidInputException("Password must contain at least 6 characters.");
        }
        return value;
    }

    /**
     * Requires exactly four digits for a stored card number fragment.
     *
     * @param value last four card digits
     * @return trimmed last four digits
     */
    public static String requireValidCardLast4(String value) {
        String last4 = requireNonBlank(value, "Card last four digits");
        if (!CARD_LAST4_PATTERN.matcher(last4).matches()) {
            throw new InvalidInputException("Card last four digits must be exactly four digits.");
        }
        return last4;
    }

    /**
     * Requires a strictly positive amount.
     *
     * @param value     amount
     * @param fieldName field name used in the error message
     */
    public static void requirePositive(double value, String fieldName) {
        if (value <= 0) {
            throw new InvalidInputException(fieldName + " must be greater than zero.");
        }
        if (!Double.isFinite(value)) {
            throw new InvalidInputException(fieldName + " must be a finite number.");
        }
    }

    /**
     * Requires a zero or positive amount.
     *
     * @param value     amount
     * @param fieldName field name used in the error message
     */
    public static void requireNonNegative(double value, String fieldName) {
        if (value < 0) {
            throw new InvalidInputException(fieldName + " cannot be negative.");
        }
        if (!Double.isFinite(value)) {
            throw new InvalidInputException(fieldName + " must be a finite number.");
        }
    }

    /**
     * Requires a strictly positive integer.
     *
     * @param value     integer
     * @param fieldName field name used in the error message
     */
    public static void requirePositive(int value, String fieldName) {
        if (value <= 0) {
            throw new InvalidInputException(fieldName + " must be greater than zero.");
        }
    }

    /**
     * Requires a zero or positive integer.
     *
     * @param value     integer
     * @param fieldName field name used in the error message
     */
    public static void requireNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new InvalidInputException(fieldName + " cannot be negative.");
        }
    }

    /**
     * Requires a valid stay date range.
     *
     * @param checkIn  arrival date
     * @param checkOut departure date
     */
    public static void requireDateOrder(LocalDate checkIn, LocalDate checkOut) {
        Objects.requireNonNull(checkIn, "checkIn");
        Objects.requireNonNull(checkOut, "checkOut");
        if (!checkOut.isAfter(checkIn)) {
            throw new InvalidInputException("Check-out date must be after the check-in date.");
        }
    }
}
