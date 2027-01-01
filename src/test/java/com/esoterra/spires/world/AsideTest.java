package com.esoterra.spires.world;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsideTest {
    /** The game's own pool on a computer with two cores: one thread. */
    private static ForkJoinPool one() { return new ForkJoinPool(1, ForkJoinPool.defaultForkJoinWorkerThreadFactory, null, true); }

    @Test
    void smallThingsGoOnWhileACityIsPlanned() throws Exception {
        ForkJoinPool pool = one();
        CountDownLatch planned = new CountDownLatch(1);
        FutureTask<Integer> plan = new FutureTask<>(() -> {
            planned.await();
            return 7;
        });
        Future<Integer> works = pool.submit(() -> Aside.done(plan)), waits = pool.submit(() -> Aside.done(plan)), waitsToo = pool.submit(() -> Aside.done(plan));
        for (int i = 0; i < 20; i++) pool.submit(() -> {}).get(20, TimeUnit.SECONDS);
        planned.countDown();
        assertEquals(7, works.get(20, TimeUnit.SECONDS));
        assertEquals(7, waits.get(20, TimeUnit.SECONDS));
        assertEquals(7, waitsToo.get(20, TimeUnit.SECONDS));
        pool.shutdown();
    }

    @Test
    void whatWentWrongIsToldToEverybody() {
        FutureTask<Integer> plan = new FutureTask<>(() -> { throw new IllegalStateException("no"); });
        for (int i = 0; i < 2; i++) assertEquals("no", assertThrows(ExecutionException.class, () -> Aside.done(plan)).getCause().getMessage());
    }

    @Test
    void aThreadThatIsToldToStopStillWaits() throws Exception {
        CountDownLatch begun = new CountDownLatch(1), planned = new CountDownLatch(1);
        FutureTask<Integer> plan = new FutureTask<>(() -> {
            begun.countDown();
            planned.await();
            return 7;
        });
        Thread works = new Thread(plan);
        works.start();
        begun.await();
        AtomicBoolean right = new AtomicBoolean();
        Thread waits = new Thread(() -> {
            try {
                right.set(Aside.done(plan) == 7 && Thread.currentThread().isInterrupted());
            } catch (ExecutionException e) {
                right.set(false);
            }
        });
        waits.start();
        waits.interrupt();
        Thread.sleep(50);
        assertTrue(waits.isAlive());
        planned.countDown();
        waits.join(20000);
        assertTrue(right.get());
    }
}
