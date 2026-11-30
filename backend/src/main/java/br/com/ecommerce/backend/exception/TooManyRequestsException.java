package br.com.ecommerce.backend.exception;

/** The caller did something too often. {@code retryAfterSeconds} becomes the {@code Retry-After} header. */
public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(long retryAfterSeconds) {
        super("Too many attempts. Try again in " + describe(retryAfterSeconds));
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

    private static String describe(long seconds) {
        if (seconds < 90) {
            return seconds + " second(s)";
        }
        return Math.round(seconds / 60.0) + " minute(s)";
    }
}
