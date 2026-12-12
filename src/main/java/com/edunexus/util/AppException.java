package com.edunexus.util;

/** Thrown for database, file or other technical problems. */
public class AppException extends RuntimeException {
    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
