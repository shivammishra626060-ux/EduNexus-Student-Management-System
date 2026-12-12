package com.edunexus.util;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Input checks. Every method returns the cleaned value or throws ValidationException. */
public final class Validator {
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private Validator() { }

    public static String required(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(field + " is required.");
        }
        return value.trim();
    }

    public static String name(String value, String field) {
        String s = required(value, field);
        if (!s.matches("[A-Za-z][A-Za-z .'-]{1,99}")) {
            throw new ValidationException(field + " must contain letters only (min 2 characters).");
        }
        return s;
    }

    public static String email(String value) {
        String s = required(value, "Email");
        if (!EMAIL.matcher(s).matches()) {
            throw new ValidationException("Enter a valid email address.");
        }
        return s;
    }

    public static String phone(String value) {
        String s = required(value, "Phone");
        if (!s.matches("[0-9]{10}")) {
            throw new ValidationException("Phone must be exactly 10 digits.");
        }
        return s;
    }

    public static String password(String value) {
        if (value == null || value.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters.");
        }
        return value;
    }

    public static int positiveInt(String value, String field) {
        try {
            int n = Integer.parseInt(required(value, field));
            if (n <= 0) {
                throw new ValidationException(field + " must be greater than 0.");
            }
            return n;
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a whole number.");
        }
    }

    public static int intInRange(String value, String field, int min, int max) {
        try {
            int n = Integer.parseInt(required(value, field));
            if (n < min || n > max) {
                throw new ValidationException(field + " must be between " + min + " and " + max + ".");
            }
            return n;
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a whole number.");
        }
    }

    public static double positiveAmount(String value, String field) {
        try {
            double d = Double.parseDouble(required(value, field));
            if (d <= 0) {
                throw new ValidationException(field + " must be greater than 0.");
            }
            return d;
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a number.");
        }
    }

    /** Expects the format yyyy-MM-dd, for example 2025-07-18. */
    public static LocalDate date(String value, String field) {
        try {
            return LocalDate.parse(required(value, field));
        } catch (DateTimeParseException e) {
            throw new ValidationException(field + " must be in yyyy-MM-dd format (e.g. 2025-07-18).");
        }
    }
}
