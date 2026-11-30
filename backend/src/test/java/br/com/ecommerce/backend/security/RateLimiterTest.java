package br.com.ecommerce.backend.security;

import br.com.ecommerce.backend.security.RateLimiter.Decision;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final RateLimiter limiter = new RateLimiter(now::get);

    @Test
    void allowsUpToTheLimitThenRefusesAndSaysHowLongToWait() {
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire("k", 3, MINUTE).allowed()).isTrue();
            now.addAndGet(1_000);
        }

        Decision denied = limiter.tryAcquire("k", 3, MINUTE);

        assertThat(denied.allowed()).isFalse();
        // The oldest event was 3 s ago, so a slot frees up in 57 s.
        assertThat(denied.retryAfterSeconds()).isEqualTo(57);
    }

    @Test
    void theWindowSlidesInsteadOfResettingAtABoundary() {
        limiter.tryAcquire("k", 2, MINUTE);          // t = 0
        now.addAndGet(40_000);
        limiter.tryAcquire("k", 2, MINUTE);          // t = 40 s
        now.addAndGet(25_000);                       // t = 65 s: the first event is out, the second is still in

        assertThat(limiter.tryAcquire("k", 2, MINUTE).allowed()).as("one slot freed").isTrue();
        assertThat(limiter.tryAcquire("k", 2, MINUTE).allowed()).as("and only one").isFalse();
    }

    @Test
    void aRefusedAttemptIsNotCounted() {
        limiter.tryAcquire("k", 1, MINUTE);
        for (int i = 0; i < 50; i++) {
            limiter.tryAcquire("k", 1, MINUTE);      // hammering must not push the unlock time further away
        }
        now.addAndGet(60_000);

        assertThat(limiter.tryAcquire("k", 1, MINUTE).allowed()).isTrue();
    }

    @Test
    void keysAreIndependent() {
        limiter.tryAcquire("a", 1, MINUTE);

        assertThat(limiter.tryAcquire("a", 1, MINUTE).allowed()).isFalse();
        assertThat(limiter.tryAcquire("b", 1, MINUTE).allowed()).isTrue();
    }

    @Test
    void checkLooksWithoutCountingAndRecordCountsWithoutLooking() {
        assertThat(limiter.check("k", 2, MINUTE).allowed()).isTrue();
        assertThat(limiter.check("k", 2, MINUTE).allowed()).isTrue();     // still nothing counted
        limiter.record("k", MINUTE);
        limiter.record("k", MINUTE);

        assertThat(limiter.check("k", 2, MINUTE).allowed()).isFalse();
    }

    @Test
    void resetForgetsTheKey() {
        limiter.record("k", MINUTE);
        limiter.record("k", MINUTE);
        limiter.reset("k");

        assertThat(limiter.check("k", 2, MINUTE).allowed()).isTrue();
    }

    @Test
    void purgeDropsKeysWhoseEventsAllExpiredAndKeepsTheRest() {
        limiter.tryAcquire("old", 5, MINUTE);
        now.addAndGet(90_000);
        limiter.tryAcquire("recent", 5, MINUTE);

        limiter.purge();

        assertThat(limiter.trackedKeys()).isEqualTo(1);
        assertThat(limiter.check("recent", 1, MINUTE).allowed()).as("still remembered").isFalse();
    }

    @Test
    void manyThreadsNeverGetMoreThanTheLimit() throws Exception {
        int[] allowed = {0};
        Thread[] threads = new Thread[40];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(() -> {
                if (limiter.tryAcquire("k", 10, MINUTE).allowed()) {
                    synchronized (allowed) {
                        allowed[0]++;
                    }
                }
            });
        }
        for (Thread t : threads) {
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }

        assertThat(allowed[0]).isEqualTo(10);
    }
}
