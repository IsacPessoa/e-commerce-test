package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.client.PaymentGateway;
import br.com.ecommerce.backend.client.StripeSignature;
import br.com.ecommerce.backend.exception.InvalidWebhookException;
import br.com.ecommerce.backend.service.PaymentEvents;
import br.com.ecommerce.backend.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Where Stripe reports what happened to a payment. It is public (Stripe has no login here), so the signature is the
 * only thing that proves a request is genuine: it is checked against the <b>raw</b> body, before the JSON is read.
 * <p>
 * Answering 2xx tells Stripe "got it". Anything else makes it retry for days, so events we do not care about are
 * acknowledged, and only a bad signature (400) or a failure while applying the event (500) is refused.
 */
@Slf4j
@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
public class StripeWebhookController {

    private final StripeSignature signature;
    private final PaymentEvents paymentEvents;
    private final PaymentService paymentService;
    private final JsonMapper jsonMapper;

    @PostMapping("/stripe")
    public ResponseEntity<Void> receive(@RequestBody String payload,
                                        @RequestHeader(value = "Stripe-Signature", required = false) String header) {
        signature.verify(payload, header);

        JsonNode event;
        try {
            event = jsonMapper.readTree(payload);
        } catch (JacksonException ex) {
            throw new InvalidWebhookException("Malformed event");
        }

        String eventId = event.path("id").asString();
        String type = event.path("type").asString();
        JsonNode object = event.path("data").path("object");
        String reference = object.path("id").asString();

        PaymentEvents.Notice notice = switch (type) {
            case "payment_intent.succeeded" -> new PaymentEvents.Notice(eventId, "STRIPE", type,
                    PaymentEvents.Type.SUCCEEDED, reference, cardOf(reference), null);
            case "payment_intent.payment_failed" -> new PaymentEvents.Notice(eventId, "STRIPE", type,
                    PaymentEvents.Type.FAILED, reference, null,
                    object.path("last_payment_error").path("message").asString("Payment failed"));
            case "payment_intent.canceled" -> new PaymentEvents.Notice(eventId, "STRIPE", type,
                    PaymentEvents.Type.CANCELED, reference, null, null);
            default -> null;
        };
        if (notice == null || eventId.isBlank() || reference.isBlank()) {
            log.debug("Ignoring Stripe event {} ({})", eventId, type);
            return ResponseEntity.ok().build();
        }

        paymentEvents.handle(notice);
        return ResponseEntity.ok().build();
    }

    /** The webhook carries only the id of the charge; the card digits need one more call, made outside the transaction. */
    private PaymentGateway.CardDetails cardOf(String reference) {
        return paymentService.cardDetails(reference);
    }
}
