package me.tayebyassine.homestead.database.models.serialize;

import org.jetbrains.annotations.NotNull;

/**
 * Serializable representation of a notice-to-vacate for rented lands. Tracks when the notice was
 * issued, how many days the renter has to vacate, and whether the renter has acknowledged the notice.
 */
public final class SeNoticeToVacate {
    private long noticeAt;
    private int daysToVacate;
    private boolean acknowledged;

    /**
     * Creates a new notice to vacate.
     *
     * @param noticeAt Notice timestamp in epoch milliseconds.
     * @param daysToVacate Number of days before the renter must vacate.
     */
    public SeNoticeToVacate(long noticeAt, int daysToVacate) {
        this.noticeAt = noticeAt;
        this.daysToVacate = daysToVacate;
        this.acknowledged = false;
    }

    /**
     * Deserialize a notice from its semicolon-separated string form.
     *
     * @param serialized Serialized text.
     * @return Notice from its semicolon-separated string form.
     */
    public static SeNoticeToVacate deserialize(@NotNull String serialized) {
        final String[] split = serialized.split(";");

        try {
            final long noticeAt = Long.parseLong(split[0]);
            final int daysToVacate = Integer.parseInt(split[1]);
            final boolean acknowledged = split.length > 2 && Boolean.parseBoolean(split[2]);

            final SeNoticeToVacate notice = new SeNoticeToVacate(noticeAt, daysToVacate);
            notice.acknowledged = acknowledged;
            return notice;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Returns the timestamp when the notice was issued.
     *
     * @return Timestamp when the notice was issued.
     */
    public long getNoticeAt() {
        return noticeAt;
    }

    /**
     * Sets the timestamp when the notice was issued.
     *
     * @param noticeAt Notice timestamp in epoch milliseconds.
     */
    public void setNoticeAt(long noticeAt) {
        this.noticeAt = noticeAt;
    }

    /**
     * Returns the number of days the renter has to vacate.
     *
     * @return Number of days the renter has to vacate.
     */
    public int getDaysToVacate() {
        return daysToVacate;
    }

    /**
     * Sets the number of days the renter has to vacate.
     *
     * @param daysToVacate Number of days before the renter must vacate.
     */
    public void setDaysToVacate(int daysToVacate) {
        this.daysToVacate = daysToVacate;
    }

    /**
     * Calculates the absolute timestamp by which the renter must vacate.
     *
     * @return Vacate timestamp in epoch milliseconds.
     */
    public long getVacateAt() {
        return noticeAt + (daysToVacate * 24L * 60 * 60 * 1000);
    }

    /**
     * Whether the renter has acknowledged the notice.
     *
     * @return Whether the renter has acknowledged the notice.
     */
    public boolean isAcknowledged() {
        return acknowledged;
    }

    /**
     * Sets whether the renter has acknowledged the notice.
     *
     * @param acknowledged New acknowledged state.
     */
    public void setAcknowledged(boolean acknowledged) {
        this.acknowledged = acknowledged;
    }

    /**
     * Serialize the notice to a semicolon-separated string.
     *
     * @return Serialized Notice to a semicolon-separated string.
     */
    public String serialize() {
        return String.format("%s;%s;%s", noticeAt, daysToVacate, acknowledged);
    }

    /* Returns a text form of this object. */
    @Override
    public String toString() {
        return serialize();
    }

    /* Checks whether this object equals another one. */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof SeNoticeToVacate other)) return false;
        return this.noticeAt == other.noticeAt
                && this.daysToVacate == other.daysToVacate
                && this.acknowledged == other.acknowledged;
    }

    /* Returns the hash code of this object. */
    @Override
    public int hashCode() {
        return java.util.Objects.hash(noticeAt, daysToVacate, acknowledged);
    }
}
