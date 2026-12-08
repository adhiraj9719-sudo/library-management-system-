package com.library.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptTrackerTest {

    /** A clock the test can move forward, so lock expiry is tested without sleeping. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptTracker attempts = new LoginAttemptTracker(3, Duration.ofMinutes(15), clock);

    @Test
    void locksOnTheFailureThatReachesTheLimit() {
        assertFalse(attempts.recordFailure("ann@example.com"));
        assertFalse(attempts.recordFailure("ann@example.com"));
        assertFalse(attempts.isLocked("ann@example.com"));
        assertTrue(attempts.recordFailure("ann@example.com"));
        assertTrue(attempts.isLocked("ann@example.com"));
    }

    @Test
    void lockExpiresAfterTheConfiguredDuration() {
        for (int i = 0; i < 3; i++) {
            attempts.recordFailure("ann@example.com");
        }
        clock.advance(Duration.ofMinutes(14));
        assertTrue(attempts.isLocked("ann@example.com"));
        clock.advance(Duration.ofMinutes(2));
        assertFalse(attempts.isLocked("ann@example.com"));
        // After expiry the count starts again from one.
        assertFalse(attempts.recordFailure("ann@example.com"));
    }

    @Test
    void failuresWhileLockedDoNotExtendTheLock() {
        for (int i = 0; i < 3; i++) {
            attempts.recordFailure("ann@example.com");
        }
        clock.advance(Duration.ofMinutes(10));
        assertTrue(attempts.recordFailure("ann@example.com"));
        clock.advance(Duration.ofMinutes(6));
        assertFalse(attempts.isLocked("ann@example.com"), "lock should end 15 minutes after it began");
    }

    @Test
    void successfulSignInResetsTheCounter() {
        attempts.recordFailure("ann@example.com");
        attempts.recordFailure("ann@example.com");
        attempts.recordSuccess("ann@example.com");
        assertFalse(attempts.recordFailure("ann@example.com"));
        assertFalse(attempts.recordFailure("ann@example.com"));
        assertFalse(attempts.isLocked("ann@example.com"));
    }

    @Test
    void oldFailuresAgeOut() {
        attempts.recordFailure("ann@example.com");
        attempts.recordFailure("ann@example.com");
        clock.advance(Duration.ofMinutes(20));
        assertFalse(attempts.recordFailure("ann@example.com"), "stale failures must not count");
    }

    @Test
    void emailsAreNormalisedAndTrackedIndependently() {
        attempts.recordFailure("Ann@Example.com");
        attempts.recordFailure(" ann@example.COM ");
        assertTrue(attempts.recordFailure("ANN@example.com"));
        assertTrue(attempts.isLocked("ann@example.com"));
        assertFalse(attempts.isLocked("bob@example.com"));
    }

    @Test
    void handlesNullAndOversizedInput() {
        assertFalse(attempts.isLocked(null));
        for (int i = 0; i < 3; i++) {
            attempts.recordFailure(null);
            attempts.recordFailure("x".repeat(5000));
        }
        assertTrue(attempts.isLocked(null));
        // Keys are cut to 254 characters, so a huge input cannot be used to bloat memory.
        assertTrue(attempts.isLocked("x".repeat(254)));
        assertEquals(2, attempts.trackedCount());
    }

    @Test
    void memoryUseIsBounded() {
        for (int i = 0; i < LoginAttemptTracker.MAX_TRACKED + 500; i++) {
            attempts.recordFailure("bot" + i + "@example.com");
        }
        assertTrue(attempts.trackedCount() <= LoginAttemptTracker.MAX_TRACKED,
                "tracked " + attempts.trackedCount());
    }

    @Test
    void activeLocksSurviveCleanup() {
        for (int i = 0; i < 3; i++) {
            attempts.recordFailure("victim@example.com");
        }
        for (int i = 0; i < LoginAttemptTracker.MAX_TRACKED + 500; i++) {
            attempts.recordFailure("bot" + i + "@example.com");
        }
        assertTrue(attempts.isLocked("victim@example.com"));
    }

    @Test
    void clearRemovesEverything() {
        for (int i = 0; i < 3; i++) {
            attempts.recordFailure("ann@example.com");
        }
        attempts.clear();
        assertFalse(attempts.isLocked("ann@example.com"));
        assertEquals(0, attempts.trackedCount());
    }

    @Test
    void rejectsNonsenseConfiguration() {
        assertThrows(IllegalArgumentException.class,
                () -> new LoginAttemptTracker(0, Duration.ofMinutes(1), clock));
        assertThrows(IllegalArgumentException.class,
                () -> new LoginAttemptTracker(3, Duration.ZERO, clock));
    }
}
