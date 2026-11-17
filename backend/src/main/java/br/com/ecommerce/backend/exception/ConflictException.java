package br.com.ecommerce.backend.exception;

/** The request is valid but clashes with the current state (duplicate code, in-use resource...). Maps to 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
