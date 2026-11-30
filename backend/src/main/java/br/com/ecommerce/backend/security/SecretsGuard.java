package br.com.ecommerce.backend.security;

import io.jsonwebtoken.io.Decoders;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Stops the application at startup when a secret would make it unsafe, instead of letting it run and be breached.
 * <ul>
 *   <li>Any profile: the JWT key must be valid Base64 of at least 32 bytes (a shorter one would only fail at the first login).</li>
 *   <li>The {@code prod} profile also refuses missing, short, or <b>development</b> values: the ones in
 *       {@code application-dev.yml} contain "dev-only" or are the well-known demo defaults.</li>
 * </ul>
 */
@Slf4j
@Component
public class SecretsGuard implements BeanFactoryPostProcessor, EnvironmentAware {

    /** Development values that do not carry the "dev-only" marker. */
    private static final Set<String> KNOWN_DEFAULTS = Set.of("admin12345", "ecommerce");

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    /**
     * Runs before a single other bean exists. As a plain bean this check could lose the race against the database
     * connection and the app would die with a connection error instead of naming the unsafe secret.
     */
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        check();
    }

    void check() {
        boolean production = environment.acceptsProfiles(Profiles.of("prod"));
        List<String> problems = problems(production,
                environment.getProperty("jwt.secret", ""),
                environment.getProperty("app.guest.order-link-secret", ""),
                environment.getProperty("app.admin.password", ""),
                environment.getProperty("spring.datasource.password", ""));
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start, unsafe configuration:\n - " + String.join("\n - ", problems));
        }
        if (!production) {
            log.warn("Running with DEVELOPMENT secrets (profile 'dev'). Never expose this instance: "
                    + "set SPRING_PROFILES_ACTIVE=prod and provide real secrets. See docs/security.md");
        }
    }

    static List<String> problems(boolean production, String jwtSecret, String orderLinkSecret,
                                 String adminPassword, String databasePassword) {
        List<String> problems = new ArrayList<>();

        byte[] jwtKey = decode(jwtSecret);
        if (jwtKey == null || jwtKey.length < 32) {
            problems.add("jwt.secret (JWT_SECRET) must be Base64 of at least 32 random bytes; generate one with: openssl rand -base64 32");
        }

        if (production) {
            if (isDevelopmentValue(jwtSecret) || (jwtKey != null && isDevelopmentValue(new String(jwtKey)))) {
                problems.add("jwt.secret (JWT_SECRET) is a development value");
            }
            if (orderLinkSecret == null || orderLinkSecret.length() < 32) {
                problems.add("app.guest.order-link-secret (ORDER_LINK_SECRET) must have at least 32 characters");
            } else if (isDevelopmentValue(orderLinkSecret)) {
                problems.add("app.guest.order-link-secret (ORDER_LINK_SECRET) is a development value");
            }
            if (adminPassword != null && !adminPassword.isBlank()
                    && (adminPassword.length() < 12 || isDevelopmentValue(adminPassword))) {
                problems.add("app.admin.password (ADMIN_PASSWORD) must have at least 12 characters and not be a default");
            }
            if (databasePassword == null || databasePassword.isBlank() || isDevelopmentValue(databasePassword)) {
                problems.add("spring.datasource.password (DATABASE_PASSWORD) is missing or a development value");
            }
        }
        return problems;
    }

    private static boolean isDevelopmentValue(String value) {
        return value != null && (value.contains("dev-only") || KNOWN_DEFAULTS.contains(value));
    }

    private static byte[] decode(String secret) {
        if (secret == null || secret.isBlank()) {
            return null;
        }
        try {
            return Decoders.BASE64.decode(secret);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
