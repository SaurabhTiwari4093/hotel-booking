package com.hotelbooking.infrastructure.lock;

import com.hotelbooking.application.port.LockManager;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * One {@link ReentrantLock} per key, created on first use. Callers lock only ids that exist (they look the
 * booking or room type up first), so there is one lock per stored booking or room type. Locks are never
 * removed, which is fine while that data also lives in memory and grows at the same rate.
 */
@Component
public class InMemoryLockManager implements LockManager {

    private final Map<Object, ReentrantLock> locksByKey = new ConcurrentHashMap<>();

    @Override
    public <T> T withLock(Object key, Supplier<T> action) {
        ReentrantLock lock = lockFor(key);
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public <T> Optional<T> tryWithLock(Object key, Supplier<T> action) {
        ReentrantLock lock = lockFor(key);
        if (!lock.tryLock()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(action.get());
        } finally {
            lock.unlock();
        }
    }

    private ReentrantLock lockFor(Object key) {
        return locksByKey.computeIfAbsent(key, newKey -> new ReentrantLock());
    }
}
