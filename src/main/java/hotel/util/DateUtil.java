package hotel.util;

import hotel.exception.InvalidInputException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Shared date and time helpers for the ISO formats stored in SQLite.
 */
public final class DateUtil {

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private DateUtil() {
        // Utility class.
    }

    /**
     * Parses an ISO local date such as {@code 2026-12-02}.
     *
     * @param value date text
     * @return parsed date
     */
    public static LocalDate parseDate(String value) {
        String text = Validator.requireNonBlank(value, "Date");
        try {
            return LocalDate.parse(text, DATE_FORMATTER);
        } catch (DateTimeParseException exception) {
            throw new InvalidInputException("Date must use the format yyyy-MM-dd.", exception);
        }
    }

    /**
     * Formats a date as ISO text.
     *
     * @param date date to format
     * @return ISO date text
     */
    public static String formatDate(LocalDate date) {
        return Validator.requireNotNull(date, "Date").format(DATE_FORMATTER);
    }

    /**
     * Parses an ISO local date-time. A single space between the date and time
     * is accepted for compatibility with SQLite's {@code datetime()} output.
     *
     * @param value date-time text
     * @return parsed date-time
     */
    public static LocalDateTime parseDateTime(String value) {
        String text = Validator.requireNonBlank(value, "Date and time");
        if (text.indexOf('T') < 0 && text.indexOf(' ') > 0) {
            text = text.replaceFirst(" ", "T");
        }
        try {
            return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            throw new InvalidInputException(
                    "Date and time must use the format yyyy-MM-ddTHH:mm:ss.", exception);
        }
    }

    /**
     * Formats a date-time as ISO text.
     *
     * @param dateTime date-time to format
     * @return ISO date-time text
     */
    public static String formatDateTime(LocalDateTime dateTime) {
        return Validator.requireNotNull(dateTime, "Date and time").format(DATE_TIME_FORMATTER);
    }

    /**
     * Returns the number of nights between two dates.
     *
     * @param checkIn  arrival date
     * @param checkOut departure date
     * @return positive number of nights
     */
    public static int nightsBetween(LocalDate checkIn, LocalDate checkOut) {
        Validator.requireDateOrder(checkIn, checkOut);
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights > Integer.MAX_VALUE) {
            throw new InvalidInputException("The stay is too long.");
        }
        return (int) nights;
    }

    /**
     * Returns today's date.
     *
     * @return current local date
     */
    public static LocalDate today() {
        return LocalDate.now();
    }

    /**
     * Checks whether a date-time falls on a given date.
     *
     * @param dateTime date-time to inspect
     * @param date     date to compare
     * @return {@code true} when both values refer to the same day
     */
    public static boolean isSameDay(LocalDateTime dateTime, LocalDate date) {
        Validator.requireNotNull(dateTime, "Date and time");
        Validator.requireNotNull(date, "Date");
        return dateTime.toLocalDate().equals(date);
    }
}
