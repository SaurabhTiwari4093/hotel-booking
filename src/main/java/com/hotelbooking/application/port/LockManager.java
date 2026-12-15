package com.hotelbooking.application.port;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Runs an action while holding an exclusive lock on a key, such as a {@code RoomTypeId} or a {@code BookingId}.
 * Callers that need two locks always take the booking lock before the room type lock, so they cannot deadlock.
 *
 * <p>The in-process implementation is enough for one instance. Running several instances needs a shared
 * implementation (database row locks or a distributed lock) behind this same interface.
 */
public interface LockManager {

    <T> T withLock(Object key, Supplier<T> action);

    default void withLock(Object key, Runnable action) {
        withLock(key, () -> {
            action.run();
            return null;
        });
    }

    /**
     * Runs the action only if the lock is free right now; otherwise returns empty without waiting. The action
     * must not return null, which would be indistinguishable from a busy lock.
     */
    <T> Optional<T> tryWithLock(Object key, Supplier<T> action);
}
