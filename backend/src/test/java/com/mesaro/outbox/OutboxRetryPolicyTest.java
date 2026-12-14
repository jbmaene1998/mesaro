package com.mesaro.outbox;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxRetryPolicyTest {

    private final OutboxRetryPolicy policy = new OutboxRetryPolicy(
            OutboxRetryPolicy.DEFAULT_MAX_ATTEMPTS,
            OutboxRetryPolicy.DEFAULT_INITIAL_DELAY,
            OutboxRetryPolicy.DEFAULT_MULTIPLIER,
            OutboxRetryPolicy.DEFAULT_MAX_DELAY,
            OutboxRetryPolicy.DEFAULT_JITTER_RATIO
    );

    @Test
    void delaysDoubleFromOneMinuteUntilTheFourHourCap() {
        assertThat(policy.delayAfterFailure(1, fixed(0.5))).isEqualTo(Duration.ofMinutes(1));
        assertThat(policy.delayAfterFailure(2, fixed(0.5))).isEqualTo(Duration.ofMinutes(2));
        assertThat(policy.delayAfterFailure(3, fixed(0.5))).isEqualTo(Duration.ofMinutes(4));
        assertThat(policy.delayAfterFailure(6, fixed(0.5))).isEqualTo(Duration.ofMinutes(32));
        assertThat(policy.delayAfterFailure(8, fixed(0.5))).isEqualTo(Duration.ofMinutes(128));
        assertThat(policy.delayAfterFailure(9, fixed(0.5))).isEqualTo(Duration.ofHours(4));
        assertThat(policy.delayAfterFailure(30, fixed(0.5))).isEqualTo(Duration.ofHours(4));
    }

    @Test
    void jitterStaysInsideTwentyPercentAndChangesTheDelay() {
        Duration base = Duration.ofMinutes(16);
        assertThat(policy.delayAfterFailure(5, fixed(0.0))).isEqualTo(multiply(base, 0.8));
        Duration high = policy.delayAfterFailure(5, fixed(Math.nextDown(1.0)));
        assertThat(high).isBetween(multiply(base, 1.2).minusMillis(2), multiply(base, 1.2));

        Set<Duration> seen = new HashSet<>();
        RandomGenerator varying = new Random(7);
        for (int i = 0; i < 20; i++) {
            Duration delay = policy.delayAfterFailure(5, varying);
            assertThat(delay).isBetween(multiply(base, 0.8), multiply(base, 1.2));
            seen.add(delay);
        }
        assertThat(seen.size()).isGreaterThan(1);
    }

    @Test
    void cappedDelayNeverExceedsFourHours() {
        for (int attempt = 1; attempt <= 30; attempt++) {
            assertThat(policy.delayAfterFailure(attempt, fixed(0.0)).compareTo(Duration.ofHours(4))).isLessThanOrEqualTo(0);
            assertThat(policy.delayAfterFailure(attempt, fixed(Math.nextDown(1.0))).compareTo(Duration.ofHours(4))).isLessThanOrEqualTo(0);
        }
    }

    @Test
    void threeFailuresStayInTheRetryWindowAndTheScheduleCoversHours() {
        assertThat(policy.exhausted(1)).isFalse();
        assertThat(policy.exhausted(3)).isFalse();
        assertThat(policy.exhausted(9)).isFalse();
        assertThat(policy.exhausted(10)).isTrue();

        Duration firstThree = Duration.ZERO;
        Duration untilDeadLetter = Duration.ZERO;
        for (int attempt = 1; attempt < policy.maxAttempts(); attempt++) {
            Duration delay = policy.delayAfterFailure(attempt, fixed(0.5));
            untilDeadLetter = untilDeadLetter.plus(delay);
            if (attempt <= 3) {
                firstThree = firstThree.plus(delay);
            }
        }
        assertThat(firstThree).isEqualTo(Duration.ofMinutes(7));
        assertThat(untilDeadLetter).isGreaterThan(Duration.ofHours(4));
        assertThat(policy.delayAfterFailure(1, fixed(0.0))).isGreaterThanOrEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void rejectsSecondScaleConfiguration() {
        assertThatThrownBy(() -> new OutboxRetryPolicy(10, Duration.ofSeconds(1), 2.0, Duration.ofHours(4), 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("initial-delay");
        assertThatThrownBy(() -> new OutboxRetryPolicy(10, Duration.ofMinutes(1), 2.0, Duration.ofMinutes(10), 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("max-delay");
        assertThatThrownBy(() -> policy.delayAfterFailure(0, fixed(0.5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static RandomGenerator fixed(double sample) {
        return new Random() {
            @Override
            public double nextDouble() {
                return sample;
            }
        };
    }

    private static Duration multiply(Duration duration, double factor) {
        return Duration.ofMillis(Math.round(duration.toMillis() * factor));
    }
}
