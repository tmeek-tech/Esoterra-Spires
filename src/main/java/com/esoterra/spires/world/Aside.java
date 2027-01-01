package com.esoterra.spires.world;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;

/**
 * Work that takes the game's background threads some seconds: to plan a city. There are few of those threads (one less than the computer has cores) and the
 * game needs them for small things that must not wait, such as keeping account of the land round each player. So whoever works such a plan out, or waits for
 * the one who does, tells the game's pool of threads that he is gone for a while, and it puts another to work in his place.
 */
final class Aside {
    private Aside() {}

    /** What a task comes to: worked out by the first who asks, while the others wait. */
    static <T> T done(FutureTask<T> task) throws ExecutionException {
        if (!task.isDone()) try {
            ForkJoinPool.managedBlock(new ForkJoinPool.ManagedBlocker() {
                @Override
                public boolean block() {
                    // does nothing where somebody is at it already
                    task.run();
                    try {
                        await(task);
                    } catch (ExecutionException e) {
                        // told below
                    }
                    return true;
                }

                @Override
                public boolean isReleasable() { return task.isDone(); }
            });
        } catch (RejectedExecutionException | InterruptedException e) {
            // there are no more threads to be had: then without
            task.run();
        }
        return await(task);
    }

    /** Waits for it even where the thread is told to stop: a piece of land is never left half done. */
    private static <T> T await(FutureTask<T> task) throws ExecutionException {
        boolean told = false;
        try {
            while (true) try {
                return task.get();
            } catch (InterruptedException e) {
                told = true;
            }
        } finally {
            if (told) Thread.currentThread().interrupt();
        }
    }
}
