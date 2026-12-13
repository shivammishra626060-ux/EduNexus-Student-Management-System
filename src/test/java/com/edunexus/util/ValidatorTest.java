package com.edunexus.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ValidatorTest {
    @Test
    void validatesContactNumbersAndDates() {
        assertEquals("admin@example.test", Validator.email("admin@example.test"));
        assertEquals("1234567890", Validator.phone("1234567890"));
        assertEquals(2, Validator.positiveInt("2", "Duration"));
        assertEquals(LocalDate.of(2026, 12, 13), Validator.date("2026-12-13", "Date"));

        assertThrows(ValidationException.class, () -> Validator.email("not-an-email"));
        assertThrows(ValidationException.class, () -> Validator.phone("12345"));
        assertThrows(ValidationException.class, () -> Validator.positiveInt("0", "Duration"));
        assertThrows(ValidationException.class, () -> Validator.date("2026-13-40", "Date"));
    }
}
