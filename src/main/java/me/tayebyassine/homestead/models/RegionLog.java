package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a log entry for a region. Log entries track author, message, timestamp, and read status.
 */
public final class RegionLog {

    private final long id;
    private long regionId;
    private String author;
    private String message;
    private long sentAt;
    private boolean read;

    /**
     * Creates a new log entry with a generated snowflake ID.
     */
    public RegionLog(long regionId, String author, String message) {
        this(regionId, author, message, System.currentTimeMillis(), false);
    }

    /**
     * Creates a log entry with a generated snowflake ID.
     */
    public RegionLog(long regionId, String author, String message, long sentAt, boolean read) {
        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.author = author;
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        this.sentAt = sentAt;
        this.read = read;
    }

    /**
     * Creates a log entry from pre-existing data (deserialization).
     */
    public RegionLog(long id, long regionId, String author, String message, long sentAt, boolean read) {
        this.id = id;
        this.regionId = regionId;
        this.author = author;
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        this.sentAt = sentAt;
        this.read = read;
    }

    /**
     * Returns the unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the region ID.
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the region ID.
     */
    public void setRegionId(long regionId) {
        this.regionId = regionId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name safely.
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the author name.
     */
    public @NotNull String getAuthor() {
        return author;
    }

    /**
     * Sets the author name.
     */
    public void setAuthor(@NotNull String author) {
        this.author = author;
        update();
    }

    /**
     * Returns the log message.
     */
    public @NotNull String getMessage() {
        return message;
    }

    /**
     * Sets the log message.
     */
    public void setMessage(@NotNull String message) {
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        update();
    }

    /**
     * Returns the send timestamp.
     */
    public long getSentAt() {
        return sentAt;
    }

    /**
     * Sets the send timestamp.
     */
    public void setSentAt(long sentAt) {
        this.sentAt = sentAt;
        update();
    }

    /**
     * Whether this entry has been read.
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Sets whether this entry has been read.
     */
    public void setRead(boolean read) {
        this.read = read;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LOG_CACHE.update(this);
    }
}
