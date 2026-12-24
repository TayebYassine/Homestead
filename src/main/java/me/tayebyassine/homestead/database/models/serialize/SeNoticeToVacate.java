package me.tayebyassine.homestead.database.models.serialize;

import org.jetbrains.annotations.NotNull;

/**
 * Serializable representation of a notice-to-vacate for rented regions. Tracks when the notice was
 * issued, how many days the renter has to vacate, and whether the renter has acknowledged the notice.
 */
public final class SeNoticeToVacate {

    private long noticeAt;
    private int daysToVacate;
    private boolean acknowledged;

    /**
     * Creates a new notice to vacate.
     *
     * @param noticeAt the notice at
     * @param daysToVacate the days to vacate
     */
    public SeNoticeToVacate(long noticeAt, int daysToVacate) {
        this.noticeAt = noticeAt;
        this.daysToVacate = daysToVacate;
        this.acknowledged = false;
    }

    /**
     * Deserialize a notice from its semicolon-separated string form.
     *
     * @param serialized the serialized
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SeNoticeToVacate deserialize(@NotNull String serialized) {
        if (serialized == null) {
            throw new IllegalArgumentException("Parameter 'serialized' must not be null.");
        }

        String[] split = serialized.split(";");

        try {
            long noticeAt = Long.parseLong(split[0]);
            int daysToVacate = Integer.parseInt(split[1]);
            boolean acknowledged = split.length > 2 && Boolean.parseBoolean(split[2]);

            SeNoticeToVacate notice = new SeNoticeToVacate(noticeAt, daysToVacate);
            notice.acknowledged = acknowledged;
            return notice;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Returns the timestamp when the notice was issued.
     *
     * @return the notice at
     */
    public long getNoticeAt() {
        return noticeAt;
    }

    /**
     * Sets the timestamp when the notice was issued.
     *
     * @param noticeAt the notice at
     */
    public void setNoticeAt(long noticeAt) {
        this.noticeAt = noticeAt;
    }

    /**
     * Returns the number of days the renter has to vacate.
     *
     * @return the days to vacate
     */
    public int getDaysToVacate() {
        return daysToVacate;
    }

    /**
     * Sets the number of days the renter has to vacate.
     *
     * @param daysToVacate the days to vacate
     */
    public void setDaysToVacate(int daysToVacate) {
        this.daysToVacate = daysToVacate;
    }

    /**
     * Calculates the absolute timestamp by which the renter must vacate.
     *
     * @return the vacate at
     */
    public long getVacateAt() {
        return noticeAt + (daysToVacate * 24L * 60 * 60 * 1000);
    }

    /**
     * Whether the renter has acknowledged the notice.
     *
     * @return the result
     */
    public boolean isAcknowledged() {
        return acknowledged;
    }

    /**
     * Sets whether the renter has acknowledged the notice.
     *
     * @param acknowledged the acknowledged
     */
    public void setAcknowledged(boolean acknowledged) {
        this.acknowledged = acknowledged;
    }

    /**
     * Serialise the notice to a semicolon-separated string.
     *
     * @return the result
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
