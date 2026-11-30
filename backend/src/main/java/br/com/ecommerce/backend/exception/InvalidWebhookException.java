package br.com.ecommerce.backend.exception;

/** A notification that does not carry a valid signature: not from the provider, or altered on the way. */
public class InvalidWebhookException extends RuntimeException {

    public InvalidWebhookException(String message) {
        super(message);
    }
}
