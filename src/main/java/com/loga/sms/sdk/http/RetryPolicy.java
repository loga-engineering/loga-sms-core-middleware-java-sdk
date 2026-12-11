package com.loga.sms.sdk.http;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Retry policy for transient failures.
 * <ul>
 *     <li>Connection failures (refused, connect timeout, unreachable host): the request never reached the
 *     server, so it is always retried.</li>
 *     <li>HTTP 502, 503, 504, read timeouts and connections reset after the request was sent: retried only
 *     when replaying the request is safe (GET, token request, send with an {@code Idempotency-Key}, V2 batch
 *     whose items carry their own keys).</li>
 * </ul>
 * Delays grow exponentially with full jitter and honour {@code Retry-After} when the server sends it.
 *
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class RetryPolicy {

    public static final int DEFAULT_MAX_RETRIES = 2;
    public static final long DEFAULT_INITIAL_BACKOFF_MS = 500;
    public static final long DEFAULT_MAX_BACKOFF_MS = 5_000;
    public static final long MAX_RETRY_AFTER_MS = 10_000;

    private final int maxRetries;
    private final long initialBackoffMs;
    private final long maxBackoffMs;

    public RetryPolicy(int maxRetries, long initialBackoffMs, long maxBackoffMs) {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries must be 0 or more, got: " + maxRetries);
        }
        this.maxRetries = maxRetries;
        this.initialBackoffMs = Math.max(1, initialBackoffMs);
        this.maxBackoffMs = Math.max(this.initialBackoffMs, maxBackoffMs);
    }

    public static RetryPolicy defaults() {
        return new RetryPolicy(DEFAULT_MAX_RETRIES, DEFAULT_INITIAL_BACKOFF_MS, DEFAULT_MAX_BACKOFF_MS);
    }

    public static RetryPolicy none() {
        return new RetryPolicy(0, DEFAULT_INITIAL_BACKOFF_MS, DEFAULT_MAX_BACKOFF_MS);
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public long getInitialBackoffMs() {
        return initialBackoffMs;
    }

    public long getMaxBackoffMs() {
        return maxBackoffMs;
    }

    static boolean isRetryableStatus(int statusCode) {
        return statusCode == 502 || statusCode == 503 || statusCode == 504;
    }

    /**
     * Delay before retry number {@code retry} (1-based), or -1 when the server asks to wait longer than
     * {@link #MAX_RETRY_AFTER_MS}.
     */
    long delayMs(int retry, String retryAfterHeader) {
        long retryAfterMs = parseRetryAfterMs(retryAfterHeader);
        if (retryAfterMs > MAX_RETRY_AFTER_MS) {
            return -1;
        }
        if (retryAfterMs >= 0) {
            return retryAfterMs;
        }
        long ceiling = Math.min(maxBackoffMs, initialBackoffMs << Math.min(retry - 1, 20));
        return ThreadLocalRandom.current().nextLong(ceiling / 2, ceiling + 1);
    }

    static long parseRetryAfterMs(String value) {
        if (value == null || value.trim().isEmpty()) {
            return -1;
        }
        try {
            return Math.max(0, Long.parseLong(value.trim())) * 1000L;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
