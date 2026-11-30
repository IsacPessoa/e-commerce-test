package br.com.ecommerce.backend.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Sliding-window limiter: "at most N events per key in the last W". It remembers the time of each recent event,
 * so there is no fixed-window edge where a burst of 2N slips through at a boundary.
 * <p>
 * It lives in this process's memory, which is right for one instance (and for a portfolio). With several instances each
 * would count on its own, and the real limit would be N times larger; that needs a shared store such as Redis.
 */
@Slf4j
@Component
public class RateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {
        static final Decision ALLOWED = new Decision(true, 0);
    }

    /** Events of one key, oldest first. Guarded by its own monitor. */
    private static final class Window {
        final Deque<Long> events = new ArrayDeque<>();
        long windowMs;
    }

    /** A flood of distinct keys must not exhaust memory; past this, new keys simply go untracked. */
    private static final int MAX_KEYS = 100_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    @Autowired
    public RateLimiter() {
        this(System::currentTimeMillis);
    }

    RateLimiter(LongSupplier clock) {
        this.clock = clock;
    }

    /** Counts the event if there is room, and says how long to wait if there is not. */
    public Decision tryAcquire(String key, int limit, Duration window) {
        return evaluate(key, limit, window, true);
    }

    /** Like {@link #tryAcquire} but without counting: "would one more be allowed?" */
    public Decision check(String key, int limit, Duration window) {
        return evaluate(key, limit, window, false);
    }

    /** Counts an event unconditionally (a failed login is counted after the fact). */
    public void record(String key, Duration window) {
        Window w = windowFor(key, window);
        if (w == null) {
            return;
        }
        synchronized (w) {
            prune(w, clock.getAsLong());
            w.events.addLast(clock.getAsLong());
        }
    }

    public void reset(String key) {
        windows.remove(key);
    }

    public void clear() {
        windows.clear();
    }

    int trackedKeys() {
        return windows.size();
    }

    private Decision evaluate(String key, int limit, Duration window, boolean count) {
        Window w = windowFor(key, window);
        if (w == null) {
            return Decision.ALLOWED;
        }
        synchronized (w) {
            long now = clock.getAsLong();
            prune(w, now);
            if (w.events.size() >= limit) {
                long oldest = w.events.peekFirst();
                long waitMs = oldest + w.windowMs - now;
                return new Decision(false, Math.max(1, (waitMs + 999) / 1000));
            }
            if (count) {
                w.events.addLast(now);
            }
            return Decision.ALLOWED;
        }
    }

    private Window windowFor(String key, Duration window) {
        Window existing = windows.get(key);
        if (existing != null) {
            existing.windowMs = Math.max(existing.windowMs, window.toMillis());
            return existing;
        }
        if (windows.size() >= MAX_KEYS) {
            purge();
            if (windows.size() >= MAX_KEYS) {
                log.warn("Rate limiter is tracking {} keys; not tracking a new one", windows.size());
                return null;
            }
        }
        Window created = windows.computeIfAbsent(key, k -> new Window());
        created.windowMs = Math.max(created.windowMs, window.toMillis());
        return created;
    }

    private void prune(Window w, long now) {
        while (!w.events.isEmpty() && w.events.peekFirst() + w.windowMs <= now) {
            w.events.removeFirst();
        }
    }

    /** Drops keys whose events have all expired, so memory follows the traffic that is actually recent. */
    @Scheduled(fixedDelay = 300_000)
    void purge() {
        long now = clock.getAsLong();
        windows.entrySet().removeIf(entry -> {
            Window w = entry.getValue();
            synchronized (w) {
                prune(w, now);
                return w.events.isEmpty();
            }
        });
    }
}
