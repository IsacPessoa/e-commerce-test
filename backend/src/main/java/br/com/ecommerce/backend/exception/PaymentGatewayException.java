package br.com.ecommerce.backend.exception;

/** The payment provider refused a request we made (bad key, bad parameter): a problem on our side, not the customer's. */
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(String message) {
        super(message);
    }
}
