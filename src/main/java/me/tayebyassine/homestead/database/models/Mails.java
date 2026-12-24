package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A mail sent by a player to a land. Mails hold only player messages, not actions.
 */
public final class Mails {

    private final long id;
    private long landId;
    private String author;
    private String message;
    private long sentAt;
    private boolean read;

    /**
     * Creates a new mail with a generated snowflake ID.
     *
     * @param landId the land id
     * @param author the author
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public Mails(long landId, @NotNull String author, @NotNull String message) {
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
     * Creates a mail with a generated snowflake ID.
     *
     * @param landId the land id
     * @param author the author
     * @param message the message
     * @param sentAt the sent at
     * @param read the read
     * @throws IllegalArgumentException if a parameter is null
     */
    public Mails(long landId, @NotNull String author, @NotNull String message, long sentAt, boolean read) {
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
     * Creates a mail from pre-existing data (deserialization).
     *
     * @param id the id
     * @param landId the land id
     * @param author the author
     * @param message the message
     * @param sentAt the sent at
     * @param read the read
     * @throws IllegalArgumentException if a parameter is null
     */
    public Mails(long id, long landId, @NotNull String author, @NotNull String message, long sentAt, boolean read) {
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
     * Returns the land ID.
     *
     * @return the land id
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the land ID.
     *
     * @param landId the land id
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the parent land from the cache.
     *
     * @return the land
     */
    public @Nullable Land getLand() {
        return RegionManager.findRegion(landId);
    }

    /**
     * Returns the parent land's name safely.
     *
     * @return the land name
     */
    public @NotNull String getLandName() {
        Land land = getLand();

        return land == null ? "?" : land.getName();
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
     * Returns the mail message.
     *
     * @return the message
     */
    public @NotNull String getMessage() {
        return message;
    }

    /**
     * Sets the mail message.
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
     * Whether this mail has been read.
     *
     * @return the result
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Sets whether this mail has been read.
     *
     * @param read the read
     */
    public void setRead(boolean read) {
        this.read = read;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.MAILS_CACHE.update(this);
    }
}
