package com.edunexus.util;

/** Thrown when the user enters invalid data. The message is safe to show on screen. */
public class ValidationException extends IllegalArgumentException {
    public ValidationException(String message) {
        super(message);
    }
}
