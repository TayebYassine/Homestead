package me.tayebyassine.homestead.snowflake;

import me.tayebyassine.homestead.logs.Logger;

import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Enumeration;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;


/**
 * Snowflake ID Generator for Homestead models.
 */
public final class SnowflakeGenerator {
    private static final long CUSTOM_EPOCH = 1704067200000L; // 2024-01-01T00:00:00.000Z

    private static final long WORKER_ID_BITS = 10L;
    private static final long SEQUENCE_BITS = 12L;

    private static final long MAX_WORKER_ID = (1L << WORKER_ID_BITS) - 1;
    private static final long MAX_SEQUENCE = (1L << SEQUENCE_BITS) - 1;

    private static final long WORKER_ID_SHIFT = SEQUENCE_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS;

    private final long workerId;
    private final Lock lock = new ReentrantLock();

    private volatile long lastTimestamp = -1L;
    private volatile long sequence = 0L;

    /**
     * Creates a generator with a specific worker ID.
     *
     * @param workerId ID of the worker.
     */
    public SnowflakeGenerator(long workerId) {
        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new IllegalArgumentException("Worker ID must be between 0 and " + MAX_WORKER_ID + ", got: " + workerId);
        }

        this.workerId = workerId;
    }

    /**
     * Creates a generator with a random worker ID.
     */
    public SnowflakeGenerator() {
        this.workerId = generateWorkerId();
    }

    /**
     * Extracts the timestamp (as epoch millis) from a Snowflake ID.
     *
     * @param snowflakeId Snowflake ID to decode.
     * @return Timestamp (as epoch millis) from a Snowflake ID.
     */
    public static long extractTimestamp(long snowflakeId) {
        return (snowflakeId >> TIMESTAMP_SHIFT) + CUSTOM_EPOCH;
    }

    /**
     * Extracts the worker ID from a Snowflake ID.
     *
     * @param snowflakeId Snowflake ID to decode.
     * @return Worker ID from a Snowflake ID.
     */
    public static long extractWorkerId(long snowflakeId) {
        return (snowflakeId >> WORKER_ID_SHIFT) & MAX_WORKER_ID;
    }

    /**
     * Extracts the sequence number from a Snowflake ID.
     *
     * @param snowflakeId Snowflake ID to decode.
     * @return Sequence number from a Snowflake ID.
     */
    public static long extractSequence(long snowflakeId) {
        return snowflakeId & MAX_SEQUENCE;
    }

    /**
     * Converts a Snowflake ID to an Instant.
     *
     * @param snowflakeId Snowflake ID to decode.
     * @return Instant represented by the Snowflake ID.
     */
    public static Instant toInstant(long snowflakeId) {
        return Instant.ofEpochMilli(extractTimestamp(snowflakeId));
    }

    /* Generates the worker ID. */
    private static long generateWorkerId() {
        long id = 0L;
        try {
            final Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                while (interfaces.hasMoreElements()) {
                    final NetworkInterface ni = interfaces.nextElement();
                    final byte[] mac = ni.getHardwareAddress();
                    if (mac != null && mac.length >= 6) {
                        id = (long) (mac[0] & 0xFF) << 40
                                | (long) (mac[1] & 0xFF) << 32
                                | (long) (mac[2] & 0xFF) << 24
                                | (long) (mac[3] & 0xFF) << 16
                                | (long) (mac[4] & 0xFF) << 8
                                | (long) (mac[5] & 0xFF);
                        id = (id ^ (id >>> 10) ^ (id >>> 20)) & MAX_WORKER_ID;
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (id == 0L) {
            id = new SecureRandom().nextInt((int) MAX_WORKER_ID + 1);
        }

        return id;
    }

    /**
     * Generates the next unique Snowflake ID.
     *
     * @return Next unique Snowflake ID.
     */
    public long nextId() {
        lock.lock();
        try {
            long currentTimestamp = getCurrentTimestamp();

            if (currentTimestamp < lastTimestamp) {
                throw new IllegalStateException("Refusing to generate ID for " + (lastTimestamp - currentTimestamp) + " milliseconds");
            }

            if (currentTimestamp == lastTimestamp) {
                sequence = (sequence + 1) & MAX_SEQUENCE;

                if (sequence == 0) {
                    Logger.error("[Snowflake] Sequence overflow, waiting for next millisecond. Worker=" + workerId);
                    currentTimestamp = waitForNextMillis(lastTimestamp);
                }
            } else {
                sequence = 0L;
            }

            lastTimestamp = currentTimestamp;
            final long id = ((currentTimestamp - CUSTOM_EPOCH) << TIMESTAMP_SHIFT)
                    | (workerId << WORKER_ID_SHIFT)
                    | sequence;

            Logger.debug("[Snowflake] Generated ID=" + id + " timestamp=" + currentTimestamp + " worker=" + workerId + " sequence=" + sequence);

            return id;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Generates the next unique Snowflake ID.
     *
     * @return Next unique Snowflake ID as a string.
     */
    public String nextIdString() {
        return Long.toUnsignedString(nextId());
    }

    /**
     * Returns the worker ID of this generator instance.
     *
     * @return Worker ID of this generator instance.
     */
    public long getWorkerId() {
        return workerId;
    }

    /**
     * Returns a 64-bit long value representing the number of milliseconds elapsed since the Unix epoch.
     *
     * @return 64-Bit long value representing the number of milliseconds elapsed since the Unix epoch.
     */
    private long getCurrentTimestamp() {
        return System.currentTimeMillis();
    }

    /* Waits until the clock passes the given time. */
    private long waitForNextMillis(long lastTimestamp) {
        long timestamp = getCurrentTimestamp();

        while (timestamp <= lastTimestamp) {
            timestamp = getCurrentTimestamp();
        }

        return timestamp;
    }
}