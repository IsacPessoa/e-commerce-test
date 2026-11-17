package br.com.ecommerce.backend.exception;

public class InvalidCepException extends RuntimeException {

    public InvalidCepException(String message) {
        super(message);
    }
}
