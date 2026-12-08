package com.library.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing by locking an email address after too many consecutive failed sign-ins.
 *
 * <p>State lives in memory, which suits the single-server deployment this project targets (restarting
 * the app clears all locks). Failures are counted per email address, whether or not an account with
 * that address exists, so a lock reveals nothing about which accounts are real.
 *
 * <p>Trade-off: because the key is the email address, someone can deliberately lock another person
 * out for the lock duration. That is the usual price of lockout; the duration is kept short for it.
 */
public final class LoginAttemptTracker {

    /** Upper bound on tracked addresses so a flood of random emails cannot exhaust memory. */
    static final int MAX_TRACKED = 10_000;
    private static final int MAX_KEY_LENGTH = 254;

    private record Entry(int failures, Instant lastFailure, Instant lockedUntil) {
    }

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();
    private final int maxFailures;
    private final Duration lockDuration;
    private final Clock clock;

    public LoginAttemptTracker(int maxFailures, Duration lockDuration, Clock clock) {
        if (maxFailures < 1) {
            throw new IllegalArgumentException("maxFailures must be at least 1");
        }
        if (lockDuration.isZero() || lockDuration.isNegative()) {
            throw new IllegalArgumentException("lockDuration must be positive");
        }
        this.maxFailures = maxFailures;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    public boolean isLocked(String email) {
        Entry entry = entries.get(key(email));
        return entry != null && entry.lockedUntil() != null && clock.instant().isBefore(entry.lockedUntil());
    }

    /**
     * Records a failed sign-in.
     *
     * @return true if the address is locked after this failure (including when it already was)
     */
    public boolean recordFailure(String email) {
        Instant now = clock.instant();
        String key = key(email);
        if (entries.size() >= MAX_TRACKED) {
            makeRoom(now);
        }
        Entry updated = entries.compute(key, (k, current) -> {
            if (current != null && current.lockedUntil() != null && now.isBefore(current.lockedUntil())) {
                return current; // already locked: do not extend the lock
            }
            boolean stale = current == null
                    || current.lockedUntil() != null
                    || Duration.between(current.lastFailure(), now).compareTo(lockDuration) >= 0;
            int failures = stale ? 1 : current.failures() + 1;
            Instant lockedUntil = failures >= maxFailures ? now.plus(lockDuration) : null;
            return new Entry(failures, now, lockedUntil);
        });
        return updated.lockedUntil() != null && now.isBefore(updated.lockedUntil());
    }

    /** A successful sign-in clears the failure count for that address. */
    public void recordSuccess(String email) {
        entries.remove(key(email));
    }

    /** Clears every lock and counter. */
    public void clear() {
        entries.clear();
    }

    int trackedCount() {
        return entries.size();
    }

    /** Drops expired entries; if still full, drops everything that is not currently locked. */
    private void makeRoom(Instant now) {
        entries.entrySet().removeIf(e -> expired(e.getValue(), now));
        if (entries.size() >= MAX_TRACKED) {
            entries.entrySet().removeIf(e -> e.getValue().lockedUntil() == null
                    || !now.isBefore(e.getValue().lockedUntil()));
        }
    }

    private boolean expired(Entry entry, Instant now) {
        if (entry.lockedUntil() != null) {
            return !now.isBefore(entry.lockedUntil());
        }
        return Duration.between(entry.lastFailure(), now).compareTo(lockDuration) >= 0;
    }

    private static String key(String email) {
        String normalised = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return normalised.length() > MAX_KEY_LENGTH ? normalised.substring(0, MAX_KEY_LENGTH) : normalised;
    }
}
