package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a log entry for a region. Log entries track author, message, timestamp, and read status.
 */
public final class AuditLogs {

    private final long id;
    private long landId;
    private String author;
    private String message;
    private long sentAt;
    private boolean read;

    /**
     * Creates a new log entry with a generated snowflake ID.
     *
     * @param landId the region id
     * @param author the author
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public AuditLogs(long landId, @NotNull String author, @NotNull String message) {
        this(landId, checkParam(author, "author"), checkParam(message, "message"), System.currentTimeMillis(), false);
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a log entry with a generated snowflake ID.
     *
     * @param landId the region id
     * @param author the author
     * @param message the message
     * @param sentAt the sent at
     * @param read the read
     * @throws IllegalArgumentException if a parameter is null
     */
    public AuditLogs(long landId, @NotNull String author, @NotNull String message, long sentAt, boolean read) {
        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.author = author;
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        this.sentAt = sentAt;
        this.read = read;
    }

    /**
     * Creates a log entry from pre-existing data (deserialization).
     *
     * @param id the id
     * @param landId the region id
     * @param author the author
     * @param message the message
     * @param sentAt the sent at
     * @param read the read
     * @throws IllegalArgumentException if a parameter is null
     */
    public AuditLogs(long id, long landId, @NotNull String author, @NotNull String message, long sentAt, boolean read) {
        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        this.id = id;
        this.landId = landId;
        this.author = author;
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        this.sentAt = sentAt;
        this.read = read;
    }

    /**
     * Returns the unique snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the region ID.
     *
     * @return the region id
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the region ID.
     *
     * @param landId the region id
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     *
     * @return the region
     */
    public @Nullable Land getLand() {
        return RegionManager.findRegion(landId);
    }

    /**
     * Returns the parent region's name safely.
     *
     * @return the region name
     */
    public @NotNull String getLandName() {
        Land region = getLand();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the author name.
     *
     * @return the author
     */
    public @NotNull String getAuthor() {
        return author;
    }

    /**
     * Sets the author name.
     *
     * @param author the author
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setAuthor(@NotNull String author) {
        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        this.author = author;
        update();
    }

    /**
     * Returns the log message.
     *
     * @return the message
     */
    public @NotNull String getMessage() {
        return message;
    }

    /**
     * Sets the log message.
     *
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setMessage(@NotNull String message) {
        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        update();
    }

    /**
     * Returns the send timestamp.
     *
     * @return the sent at
     */
    public long getSentAt() {
        return sentAt;
    }

    /**
     * Sets the send timestamp.
     *
     * @param sentAt the sent at
     */
    public void setSentAt(long sentAt) {
        this.sentAt = sentAt;
        update();
    }

    /**
     * Whether this entry has been read.
     *
     * @return the result
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Sets whether this entry has been read.
     *
     * @param read the read
     */
    public void setRead(boolean read) {
        this.read = read;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.AUDIT_LOGS_CACHE.update(this);
    }
}
