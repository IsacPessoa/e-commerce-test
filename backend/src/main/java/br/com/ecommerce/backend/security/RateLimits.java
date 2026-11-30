package br.com.ecommerce.backend.security;

import br.com.ecommerce.backend.exception.TooManyRequestsException;
import br.com.ecommerce.backend.security.RateLimitProperties.Rule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Where each limit is applied, in one place. Controllers call these before doing the work. */
@Component
@RequiredArgsConstructor
public class RateLimits {

    private final RateLimiter limiter;
    private final RateLimitProperties props;

    // ---- login: count only the failures, so a person who types it right is never slowed ----------------

    public void beforeLogin(String ip, String email) {
        if (!props.isEnabled()) {
            return;
        }
        deny(limiter.check(accountKey(ip, email), props.getLoginAccount().limit(), props.getLoginAccount().window()));
        deny(limiter.check(ipKey(ip), props.getLoginIp().limit(), props.getLoginIp().window()));
    }

    public void loginFailed(String ip, String email) {
        if (props.isEnabled()) {
            limiter.record(accountKey(ip, email), props.getLoginAccount().window());
            limiter.record(ipKey(ip), props.getLoginIp().window());
        }
    }

    public void loginSucceeded(String ip, String email) {
        limiter.reset(accountKey(ip, email));
    }

    // ---- everything else counts every call -------------------------------------------------------------

    public void register(String ip) {
        acquire("register:" + ip, props.getRegisterIp());
    }

    public void forgotPassword(String ip, String email) {
        acquire("forgot-ip:" + ip, props.getForgotPasswordIp());
        acquire("forgot-email:" + normalize(email), props.getForgotPasswordEmail());
    }

    public void resetPassword(String ip) {
        acquire("reset:" + ip, props.getResetPasswordIp());
    }

    public void guestOrder(String ip, String email) {
        acquire("guest-order-ip:" + ip, props.getGuestOrderIp());
        if (email != null && !email.isBlank()) {
            acquire("guest-order-email:" + normalize(email), props.getGuestOrderEmail());
        }
    }

    public void guestCart(String ip) {
        acquire("guest-cart:" + ip, props.getGuestCartIp());
    }

    private void acquire(String key, Rule rule) {
        if (props.isEnabled()) {
            deny(limiter.tryAcquire(key, rule.limit(), rule.window()));
        }
    }

    private static void deny(RateLimiter.Decision decision) {
        if (!decision.allowed()) {
            throw new TooManyRequestsException(decision.retryAfterSeconds());
        }
    }

    private static String accountKey(String ip, String email) {
        return "login-account:" + ip + "|" + normalize(email);
    }

    private static String ipKey(String ip) {
        return "login-ip:" + ip;
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
