package me.tayebyassine.homestead.database.models.serialize;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Serializable representation of rental data for a land or subset area. Stores the renter, duration,
 * timestamps, security deposit, price, and optional notice-to-vacate.
 */
public final class SeRent {
    private static final Homestead INSTANCE = Homestead.getInstance();
    private UUID renterId;
    private long duration;
    private long startedAt;
    private long untilAt;
    private SeNoticeToVacate noticeToVacate;
    private double securityDeposit;
    private double price;

    /**
     * Creates a default rent with values from the lands configuration.
     */
    public SeRent() {
        this.renterId = null;
        this.duration = Resources.<LandsFile>get(ResourceType.Lands).getDefaultRentDays() * 24L * 60 * 60 * 1000;
        this.startedAt = 0L;
        this.untilAt = -1L;
        this.noticeToVacate = null;
        this.securityDeposit = Resources.<LandsFile>get(ResourceType.Lands).getDefaultSecurityDeposit();
        this.price = Resources.<LandsFile>get(ResourceType.Lands).getDefaultRentPrice();
    }

    /**
     * Creates a rent with the given parameters.
     *
     * @param renterId UUID of the renter.
     * @param duration Duration in milliseconds.
     * @param startedAt Start timestamp in epoch milliseconds.
     * @param untilAt Expiry timestamp in epoch milliseconds.
     * @param securityDeposit Security deposit amount.
     * @param price Rental price.
     */
    public SeRent(UUID renterId, long duration, long startedAt, long untilAt, double securityDeposit, double price) {
        this.renterId = renterId;
        this.duration = duration;
        this.startedAt = startedAt;
        this.untilAt = untilAt;
        this.noticeToVacate = null;
        this.securityDeposit = securityDeposit;
        this.price = price;
    }

    /**
     * Creates a rent with the given parameters from an offline player.
     *
     * @param renter Player who rents the land.
     * @param duration Duration in milliseconds.
     * @param startedAt Start timestamp in epoch milliseconds.
     * @param untilAt Expiry timestamp in epoch milliseconds.
     * @param securityDeposit Security deposit amount.
     * @param price Rental price.
     */
    public SeRent(@NotNull OfflinePlayer renter, long duration, long startedAt, long untilAt, double securityDeposit, double price) {
        this(renter.getUniqueId(), duration, startedAt, untilAt, securityDeposit, price);
    }

    /**
     * Deserialize a rent from its comma-separated string form.
     *
     * @param serialized Serialized text.
     * @return Rent from its comma-separated string form.
     */
    public static SeRent deserialize(@NotNull String serialized) {
        final String[] split = serialized.split(",");

        try {
            UUID playerId = null;
            if (!split[0].equals("null")) {
                // Also one whom nobody knows at the moment.
                playerId = UUID.fromString(split[0]);
            }

            final long duration = Long.parseLong(split[1]);
            final long startedAt = Long.parseLong(split[2]);
            final long untilAt = Long.parseLong(split[3]);
            final double securityDeposit = Double.parseDouble(split[4]);
            final double price = Double.parseDouble(split[5]);

            final SeRent rent = new SeRent(playerId, duration, startedAt, untilAt, securityDeposit, price);

            if (split.length > 6 && !split[6].equals("null")) {
                rent.setNoticeToVacate(SeNoticeToVacate.deserialize(split[6]));
            }

            return rent;
        } catch (Exception e) {
            return new SeRent();
        }
    }

    /**
     * Returns the renter's UUID.
     *
     * @return Renter's UUID.
     */
    public UUID getRenterId() {
        return renterId;
    }

    /**
     * Sets the renter's UUID.
     *
     * @param renterId UUID of the renter.
     */
    public void setRenterId(UUID renterId) {
        this.renterId = renterId;
    }

    /**
     * Clears renter-specific fields while preserving owner configuration (price, duration, deposit); returns
     * the renter who was removed, or {@code null} if there was none.
     *
     * @return Renter-specific fields while preserving owner configuration (price, duration, deposit); returns the renter who was removed, or {@code null} if there was none.
     */
    public synchronized UUID clearRenter() {
        final UUID renter = renterId;

        this.renterId = null;
        this.startedAt = 0L;
        this.untilAt = -1L;
        this.noticeToVacate = null;

        return renter;
    }

    /**
     * Checks whether the given player is the current renter.
     *
     * @param player Player to check.
     * @return Whether the given player is the current renter.
     */
    public boolean isRenterer(@NotNull OfflinePlayer player) {
        return isRenterer(player.getUniqueId());
    }

    /**
     * Checks whether the given UUID is the current renter.
     *
     * @param renterId UUID of the renter.
     * @return Whether the given UUID is the current renter.
     */
    public boolean isRenterer(@NotNull UUID renterId) {
        return this.renterId != null && this.renterId.equals(renterId);
    }

    /**
     * Returns the renter as an offline player.
     *
     * @return Renter as an offline player.
     */
    public @Nullable OfflinePlayer getRenter() {
        if (INSTANCE == null || renterId == null) return null;

        return INSTANCE.getOfflinePlayerSync(renterId);
    }

    /**
     * Returns the renter's display name safely.
     *
     * @return Renter's display name safely.
     */
    public String getRenterName() {
        final OfflinePlayer player = getRenter();

        return player == null ? "?" : player.getName();
    }

    /**
     * Whether this rent currently has a renter.
     *
     * @return Whether this rent currently has a renter.
     */
    public boolean hasRenter() {
        return renterId != null;
    }

    /**
     * Returns the rental duration in milliseconds.
     *
     * @return Rental duration in milliseconds.
     */
    public long getDuration() {
        return duration;
    }

    /**
     * Sets the rental duration in milliseconds.
     *
     * @param duration Duration in milliseconds.
     */
    public void setDuration(long duration) {
        this.duration = duration;
    }

    /**
     * Whether this is a permanent (non-expiring) rental.
     *
     * @return Whether this is a permanent (non-expiring) rental.
     */
    public boolean isPermanent() {
        return duration == -1L;
    }

    /**
     * Returns the timestamp when the rental started.
     *
     * @return Timestamp when the rental started.
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * Sets the timestamp when the rental started.
     *
     * @param startedAt Start timestamp in epoch milliseconds.
     */
    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
    }

    /**
     * Returns the timestamp when the rental ends.
     *
     * @return Timestamp when the rental ends.
     */
    public long getUntilAt() {
        return untilAt;
    }

    /**
     * Sets the timestamp when the rental ends.
     *
     * @param untilAt Expiry timestamp in epoch milliseconds.
     */
    public void setUntilAt(long untilAt) {
        this.untilAt = untilAt;
    }

    /**
     * Whether the rental has expired.
     *
     * @return Whether the rental has expired.
     */
    public boolean isExpired() {
        if (untilAt == -1L) return false;
        return System.currentTimeMillis() >= untilAt;
    }

    /**
     * Returns the notice-to-vacate, if any.
     *
     * @return Notice-to-vacate, if any.
     */
    public @Nullable SeNoticeToVacate getNoticeToVacate() {
        return noticeToVacate;
    }

    /**
     * Sets the notice-to-vacate.
     *
     * @param noticeToVacate Notice to vacate the land.
     */
    public void setNoticeToVacate(@Nullable SeNoticeToVacate noticeToVacate) {
        this.noticeToVacate = noticeToVacate;
    }

    /**
     * Whether a notice-to-vacate has been issued.
     *
     * @return Whether a notice-to-vacate has been issued.
     */
    public boolean hasNoticeToVacate() {
        return noticeToVacate != null;
    }

    /**
     * Returns the security deposit amount.
     *
     * @return Security deposit amount.
     */
    public double getSecurityDeposit() {
        return securityDeposit;
    }

    /**
     * Sets the security deposit amount.
     *
     * @param securityDeposit Security deposit amount.
     */
    public void setSecurityDeposit(double securityDeposit) {
        this.securityDeposit = securityDeposit;
    }

    /**
     * Returns the rental price.
     *
     * @return Rental price.
     */
    public double getPrice() {
        return price;
    }

    /**
     * Sets the rental price.
     *
     * @param price New rental price.
     */
    public void setPrice(double price) {
        this.price = price;
    }

    /**
     * Serialize the rent to a comma-separated string.
     *
     * @return Serialized Rent to a comma-separated string.
     */
    public String serialize() {
        final String noticeStr = noticeToVacate != null ? noticeToVacate.serialize() : "null";
        return String.format("%s,%s,%s,%s,%s,%s,%s",
                renterId != null ? renterId.toString() : "null",
                duration,
                startedAt,
                untilAt,
                securityDeposit,
                price,
                noticeStr
        );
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
        if (!(obj instanceof SeRent other)) return false;
        return java.util.Objects.equals(this.renterId, other.renterId)
                && this.duration == other.duration
                && this.startedAt == other.startedAt
                && this.untilAt == other.untilAt
                && this.securityDeposit == other.securityDeposit
                && this.price == other.price
                && java.util.Objects.equals(this.noticeToVacate, other.noticeToVacate);
    }

    /* Returns the hash code of this object. */
    @Override
    public int hashCode() {
        return java.util.Objects.hash(renterId, duration, startedAt, untilAt, securityDeposit, price, noticeToVacate);
    }
}
