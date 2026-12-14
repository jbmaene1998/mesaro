package com.mesaro.outbox;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.random.RandomGenerator;

/**
 * Exponential backoff for failed outbox events.
 *
 * <p>The default schedule starts at one minute and doubles until a four-hour cap,
 * with ±20% jitter. Ten failures span a bit over eight hours, so a short mail
 * outage does not burn the attempt budget in a few seconds.
 */
@Component
public class OutboxRetryPolicy {

    static final int DEFAULT_MAX_ATTEMPTS = 10;
    static final Duration DEFAULT_INITIAL_DELAY = Duration.ofMinutes(1);
    static final double DEFAULT_MULTIPLIER = 2.0d;
    static final Duration DEFAULT_MAX_DELAY = Duration.ofHours(4);
    static final double DEFAULT_JITTER_RATIO = 0.2d;

    private final int maxAttempts;
    private final Duration initialDelay;
    private final double multiplier;
    private final Duration maxDelay;
    private final double jitterRatio;

    public OutboxRetryPolicy(
            @Value("${app.outbox.max-attempts:10}") int maxAttempts,
            @Value("${app.outbox.initial-delay:PT1M}") Duration initialDelay,
            @Value("${app.outbox.multiplier:2.0}") double multiplier,
            @Value("${app.outbox.max-delay:PT4H}") Duration maxDelay,
            @Value("${app.outbox.jitter-ratio:0.2}") double jitterRatio) {
        if (maxAttempts < 2) {
            throw new IllegalArgumentException("app.outbox.max-attempts must be at least 2");
        }
        if (initialDelay == null || initialDelay.compareTo(Duration.ofSeconds(30)) < 0) {
            throw new IllegalArgumentException("app.outbox.initial-delay must be at least 30 seconds");
        }
        if (multiplier <= 1.0d) {
            throw new IllegalArgumentException("app.outbox.multiplier must be greater than 1");
        }
        if (maxDelay == null || maxDelay.compareTo(Duration.ofHours(1)) < 0 || maxDelay.compareTo(initialDelay) < 0) {
            throw new IllegalArgumentException("app.outbox.max-delay must be at least 1 hour and at least the initial delay");
        }
        if (jitterRatio < 0.0d || jitterRatio > 0.5d) {
            throw new IllegalArgumentException("app.outbox.jitter-ratio must be between 0 and 0.5");
        }
        this.maxAttempts = maxAttempts;
        this.initialDelay = initialDelay;
        this.multiplier = multiplier;
        this.maxDelay = maxDelay;
        this.jitterRatio = jitterRatio;
    }

    public int maxAttempts() {
        return maxAttempts;
    }

    public boolean exhausted(int attemptsAfterFailure) {
        return attemptsAfterFailure >= maxAttempts;
    }

    /**
     * Delay before the next try. {@code attemptsAfterFailure} is the attempt that just failed,
     * starting at 1. The result stays within ±jitter of the exponential delay and never exceeds
     * {@code maxDelay}.
     */
    public Duration delayAfterFailure(int attemptsAfterFailure, RandomGenerator random) {
        if (attemptsAfterFailure < 1) {
            throw new IllegalArgumentException("attemptsAfterFailure must be at least 1");
        }
        if (random == null) {
            throw new IllegalArgumentException("random is required");
        }
        double sample = random.nextDouble();
        if (sample < 0.0d || sample >= 1.0d) {
            throw new IllegalArgumentException("random.nextDouble() must be in [0, 1)");
        }

        double baseMillis = cappedBaseMillis(attemptsAfterFailure);
        double factor = 1.0d + ((sample * 2.0d) - 1.0d) * jitterRatio;
        long jittered = Math.round(baseMillis * factor);
        long lower = Math.round(baseMillis * (1.0d - jitterRatio));
        long upper = Math.min(maxDelay.toMillis(), Math.round(baseMillis * (1.0d + jitterRatio)));
        if (jittered < lower) {
            jittered = lower;
        }
        if (jittered > upper) {
            jittered = upper;
        }
        return Duration.ofMillis(Math.max(jittered, 1));
    }

    private double cappedBaseMillis(int attemptsAfterFailure) {
        double millis = initialDelay.toMillis();
        double cap = maxDelay.toMillis();
        for (int i = 1; i < attemptsAfterFailure && millis < cap; i++) {
            millis = Math.min(cap, millis * multiplier);
        }
        return millis;
    }
}
