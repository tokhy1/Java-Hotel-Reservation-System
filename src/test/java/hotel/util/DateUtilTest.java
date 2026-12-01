package hotel.util;

import hotel.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DateUtilTest {

    @Test
    void parsesAndFormatsIsoDate() {
        LocalDate date = DateUtil.parseDate("2026-12-02");
        assertEquals(LocalDate.of(2026, 12, 2), date);
        assertEquals("2026-12-02", DateUtil.formatDate(date));
    }

    @Test
    void parsesIsoDateTimeWithT() {
        LocalDateTime dateTime = DateUtil.parseDateTime("2026-12-02T14:30:00");
        assertEquals(LocalDateTime.of(2026, 12, 2, 14, 30), dateTime);
    }

    @Test
    void parsesSqliteDateTimeWithSpace() {
        LocalDateTime dateTime = DateUtil.parseDateTime("2026-12-02 14:30:00");
        assertEquals(LocalDateTime.of(2026, 12, 2, 14, 30), dateTime);
    }

    @Test
    void rejectsInvalidDate() {
        assertThrows(InvalidInputException.class, () -> DateUtil.parseDate("02/12/2026"));
    }

    @Test
    void calculatesNightsBetweenDates() {
        assertEquals(3, DateUtil.nightsBetween(
                LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 5)));
    }

    @Test
    void rejectsNonPositiveStay() {
        assertThrows(InvalidInputException.class, () -> DateUtil.nightsBetween(
                LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 2)));
    }

    @Test
    void detectsSameDay() {
        assertTrue(DateUtil.isSameDay(
                LocalDateTime.of(2026, 12, 2, 14, 30),
                LocalDate.of(2026, 12, 2)));
    }
}
