package com.timetable.model;

/**
 * Thrown when client input fails validation or business rules.
 */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
