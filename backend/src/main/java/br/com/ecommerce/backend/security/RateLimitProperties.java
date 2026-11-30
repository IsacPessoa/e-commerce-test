package br.com.ecommerce.backend.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The limits, overridable under {@code app.security.rate-limit}. The defaults aim at "invisible to a person, painful
 * to a script": nobody mistypes a password 5 times in 15 minutes and then wants a sixth try, and nobody places 20
 * guest orders an hour.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.security.rate-limit")
public class RateLimitProperties {

    public record Rule(int limit, Duration window) {
    }

    private boolean enabled = true;

    /** Failed logins for one account from one address. */
    private Rule loginAccount = new Rule(5, Duration.ofMinutes(15));
    /** Failed logins from one address, whatever the account (password spraying). */
    private Rule loginIp = new Rule(30, Duration.ofMinutes(15));
    private Rule registerIp = new Rule(10, Duration.ofHours(1));
    private Rule forgotPasswordIp = new Rule(5, Duration.ofHours(1));
    /** Reset e-mails to one inbox, whoever asks: stops mail-bombing a victim. */
    private Rule forgotPasswordEmail = new Rule(3, Duration.ofHours(1));
    private Rule resetPasswordIp = new Rule(10, Duration.ofHours(1));
    private Rule guestOrderIp = new Rule(20, Duration.ofHours(1));
    /** Orders confirmed to one e-mail address: stops using the shop to spam a stranger's inbox. */
    private Rule guestOrderEmail = new Rule(5, Duration.ofHours(1));
    /** Visitor carts are rows in the database; this keeps one address from filling it. */
    private Rule guestCartIp = new Rule(100, Duration.ofMinutes(10));
}
