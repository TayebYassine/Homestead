package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.database.Database;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The timers that move money of every land. One of them runs at a time, and a stop waits for it.
 */
public final class LandPass {
    private static final ReentrantLock RUNNING = new ReentrantLock(true);

    // How long a stop waits.
    private static final long waitMillis = 10_000L;

    private LandPass() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Runs the pass on the server thread. */
    public static void run(Runnable pass) {
        RUNNING.lock();
        try {
            if (Database.acceptsChanges()) {
                pass.run();
            }
        } finally {
            RUNNING.unlock();
        }
    }

    /**
     * Wait for the pass that is running. It ends before its next land, because no changes are accepted during a stop.
     */
    public static void awaitEnd() {
        try {
            if (RUNNING.tryLock(waitMillis, TimeUnit.MILLISECONDS)) {
                RUNNING.unlock();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
