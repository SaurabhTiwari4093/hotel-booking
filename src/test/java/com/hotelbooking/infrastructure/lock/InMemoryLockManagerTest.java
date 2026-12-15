package com.hotelbooking.infrastructure.lock;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryLockManagerTest {

    private final InMemoryLockManager lockManager = new InMemoryLockManager();

    /** Every booking's lock is created by whichever requests reach it first, often several at once. */
    @Test
    void threadsThatFirstUseAKeyTogetherStillExcludeEachOther() throws Exception {
        int threads = 8;
        AtomicBoolean overlapped = new AtomicBoolean();
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            for (int round = 0; round < 500 && !overlapped.get(); round++) {
                String freshKey = "booking-" + round;
                AtomicInteger holders = new AtomicInteger();
                CountDownLatch startTogether = new CountDownLatch(1);
                CountDownLatch finished = new CountDownLatch(threads);
                for (int thread = 0; thread < threads; thread++) {
                    executor.execute(() -> {
                        try {
                            startTogether.await();
                            lockManager.withLock(freshKey, () -> {
                                if (holders.incrementAndGet() > 1) {
                                    overlapped.set(true);
                                }
                                Thread.yield();
                                holders.decrementAndGet();
                            });
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                        } finally {
                            finished.countDown();
                        }
                    });
                }
                startTogether.countDown();
                finished.await();
            }
        }

        assertThat(overlapped).isFalse();
    }
}
