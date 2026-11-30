package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.exception.ExternalServiceException;
import br.com.ecommerce.backend.exception.PaymentGatewayException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * Stripe, through its REST API (test-mode keys give a full sandbox). Cards only: the number is typed into Stripe's
 * own field in the browser and confirmed there with the {@code clientSecret} returned by {@link #create}, so it never
 * reaches this server. The result comes back as a webhook, handled by {@code StripeWebhookController}.
 * <p>
 * It talks to the API directly instead of through Stripe's Java SDK: three calls, no version pinning, and the
 * tests can fake the server. Pix needs a Stripe account in Brazil and is left out for now.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "stripe")
public class StripePaymentGateway implements PaymentGateway {

    private final RestClient http;

    @Autowired
    public StripePaymentGateway(@Value("${app.payment.stripe.secret-key:}") String secretKey,
                                @Value("${app.payment.stripe.base-url:https://api.stripe.com}") String baseUrl) {
        this(buildClient(secretKey, baseUrl));
    }

    StripePaymentGateway(RestClient http) {
        this.http = http;
    }

    private static RestClient buildClient(String secretKey, String baseUrl) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException(
                    "app.payment.stripe.secret-key (STRIPE_SECRET_KEY) is required when app.payment.provider=stripe");
        }
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(15));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                .build();
    }

    @Override
    public String name() {
        return "STRIPE";
    }

    @Override
    public Set<PaymentMethod> methods() {
        return Set.of(PaymentMethod.CARD);
    }

    @Override
    public Intent create(NewPayment payment) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("amount", String.valueOf(cents(payment.amount())));
        form.add("currency", "brl");
        form.add("payment_method_types[]", "card");
        form.add("description", payment.description());
        form.add("metadata[order_id]", String.valueOf(payment.orderId()));

        // The key makes a retry of this very request (after a timeout, say) return the same intent, not a second one.
        JsonNode intent = post("/v1/payment_intents", form, "order-" + payment.orderId());

        return new Intent(intent.path("id").asString(), Outcome.PENDING, intent.path("client_secret").asString(),
                null, null, null);
    }

    @Override
    public CardDetails cardDetails(String reference) {
        try {
            JsonNode intent = http.get()
                    .uri("/v1/payment_intents/{id}?expand[]=latest_charge", reference)
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode card = intent == null ? null : intent.path("latest_charge").path("payment_method_details").path("card");
            if (card == null || card.isMissingNode() || card.path("last4").isMissingNode()) {
                return null;
            }
            return new CardDetails(card.path("brand").asString("card").toUpperCase(Locale.ROOT), card.path("last4").asString());
        } catch (RestClientException ex) {
            // The payment is confirmed either way: missing the card digits only makes the receipt less detailed.
            log.warn("Could not read the card of payment {}: {}", reference, ex.getMessage());
            return null;
        }
    }

    @Override
    public void cancel(String reference) {
        try {
            post("/v1/payment_intents/" + reference + "/cancel", new LinkedMultiValueMap<>(), null);
        } catch (RuntimeException ex) {
            // Typically "already succeeded": the late webhook then refunds it. Nothing else to do here.
            log.warn("Could not cancel payment {} at the provider: {}", reference, ex.getMessage());
        }
    }

    @Override
    public String refund(String reference, BigDecimal amount) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("payment_intent", reference);
        form.add("amount", String.valueOf(cents(amount)));
        return post("/v1/refunds", form, "refund-" + reference).path("id").asString();
    }

    private JsonNode post(String path, MultiValueMap<String, String> form, String idempotencyKey) {
        try {
            RestClient.RequestBodySpec request = http.post().uri(path).contentType(MediaType.APPLICATION_FORM_URLENCODED);
            if (idempotencyKey != null) {
                request.header("Idempotency-Key", idempotencyKey);
            }
            JsonNode body = request.body(form).retrieve().body(JsonNode.class);
            if (body == null) {
                throw new PaymentGatewayException("Empty answer from Stripe");
            }
            return body;
        } catch (RestClientResponseException ex) {
            throw new PaymentGatewayException("Stripe answered " + ex.getStatusCode().value() + ": " + errorMessage(ex));
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Payment provider is unavailable, try again later");
        }
    }

    private static String errorMessage(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        int at = body.indexOf("\"message\"");
        return at < 0 ? "no details" : body.substring(at, Math.min(body.length(), at + 160)).replace("\n", " ");
    }

    /** Stripe takes the smallest currency unit: R$ 12,34 is 1234. */
    static long cents(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
