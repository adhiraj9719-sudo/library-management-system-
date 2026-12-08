package com.library.exception;

/** The input was rejected (blank field, weak password, duplicate email...). Maps to HTTP 400 on the web. */
public class ValidationException extends LibraryException {
    private static final long serialVersionUID = 1L;


    public ValidationException(String message) {
        super(message);
    }
}
