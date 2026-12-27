package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A mail sent by a player to a land. Mails hold only player messages, not actions.
 */
public final class Mail {
    private final long id;
    private long landId;
    private String author;
    private String message;
    private long sentAt;
    private boolean read;

    /**
     * Creates a new mail with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param author Name of the author.
     * @param message Message text.
     */
    public Mail(long landId, @NotNull String author, @NotNull String message) {
        this(landId, author, message, System.currentTimeMillis(), false);
    }

    /**
     * Creates a mail with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param author Name of the author.
     * @param message Message text.
     * @param sentAt Send timestamp in epoch milliseconds.
     * @param read {@code true} if the mail is already read.
     */
    public Mail(long landId, @NotNull String author, @NotNull String message, long sentAt, boolean read) {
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
     * @param id ID of the mail.
     * @param landId ID of the land.
     * @param author Name of the author.
     * @param message Message text.
     * @param sentAt Send timestamp in epoch milliseconds.
     * @param read {@code true} if the mail is already read.
     */
    public Mail(long id, long landId, @NotNull String author, @NotNull String message, long sentAt, boolean read) {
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
     * @return Unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the land ID.
     *
     * @return Land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the land ID.
     *
     * @param landId ID of the land.
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the parent land from the cache.
     *
     * @return Parent land from the cache.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the parent land's name safely.
     *
     * @return Parent land's name safely.
     */
    public @NotNull String getLandName() {
        final Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the author name.
     *
     * @return Author name.
     */
    public @NotNull String getAuthor() {
        return author;
    }

    /**
     * Sets the author name.
     *
     * @param author Name of the author.
     */
    public void setAuthor(@NotNull String author) {
        this.author = author;
        update();
    }

    /**
     * Returns the mail message.
     *
     * @return Mail message.
     */
    public @NotNull String getMessage() {
        return message;
    }

    /**
     * Sets the mail message.
     *
     * @param message Message text.
     */
    public void setMessage(@NotNull String message) {
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
        update();
    }

    /**
     * Returns the send timestamp.
     *
     * @return Send timestamp.
     */
    public long getSentAt() {
        return sentAt;
    }

    /**
     * Sets the send timestamp.
     *
     * @param sentAt Send timestamp in epoch milliseconds.
     */
    public void setSentAt(long sentAt) {
        this.sentAt = sentAt;
        update();
    }

    /**
     * Whether this mail has been read.
     *
     * @return Whether this mail has been read.
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Sets whether this mail has been read.
     *
     * @param read New read state.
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
