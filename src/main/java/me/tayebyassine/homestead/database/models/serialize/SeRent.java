package me.tayebyassine.homestead.database.models.serialize;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Serializable representation of rental data for a region or sub-area. Stores the renter, duration,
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
     * Creates a default rent with values from the regions configuration.
     */
    public SeRent() {
        this.renterId = null;
        this.duration = Resources.<RegionsFile>get(ResourceType.Regions).getDefaultRentDays() * 24L * 60 * 60 * 1000;
        this.startedAt = 0L;
        this.untilAt = -1L;
        this.noticeToVacate = null;
        this.securityDeposit = Resources.<RegionsFile>get(ResourceType.Regions).getDefaultSecurityDeposit();
        this.price = Resources.<RegionsFile>get(ResourceType.Regions).getDefaultRentPrice();
    }

    /**
     * Creates a rent with the given parameters.
     *
     * @param renterId the renter id
     * @param duration the duration
     * @param startedAt the started at
     * @param untilAt the until at
     * @param securityDeposit the security deposit
     * @param price the price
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
     * @param renter the renter
     * @param duration the duration
     * @param startedAt the started at
     * @param untilAt the until at
     * @param securityDeposit the security deposit
     * @param price the price
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeRent(@NotNull OfflinePlayer renter, long duration, long startedAt, long untilAt, double securityDeposit, double price) {
        this(checkParam(renter, "renter").getUniqueId(), duration, startedAt, untilAt, securityDeposit, price);
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Deserialize a rent from its comma-separated string form.
     *
     * @param serialized the serialized
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SeRent deserialize(@NotNull String serialized) {
        if (serialized == null) {
            throw new IllegalArgumentException("Parameter 'serialized' must not be null.");
        }

        String[] split = serialized.split(",");

        try {
            UUID playerId = null;
            if (!split[0].equals("null")) {
                // Also one whom nobody knows at the moment.
                playerId = UUID.fromString(split[0]);
            }

            long duration = Long.parseLong(split[1]);
            long startedAt = Long.parseLong(split[2]);
            long untilAt = Long.parseLong(split[3]);
            double securityDeposit = Double.parseDouble(split[4]);
            double price = Double.parseDouble(split[5]);

            SeRent rent = new SeRent(playerId, duration, startedAt, untilAt, securityDeposit, price);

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
     * @return the renter id
     */
    public UUID getRenterId() {
        return renterId;
    }

    /**
     * Sets the renter's UUID.
     *
     * @param renterId the renter id
     */
    public void setRenterId(UUID renterId) {
        this.renterId = renterId;
    }

    /**
     * Clears renter-specific fields while preserving owner configuration (price, duration, deposit); returns
     * the renter who was removed, or {@code null} if there was none.
     *
     * @return the result
     */
    public synchronized UUID clearRenter() {
        UUID renter = renterId;

        this.renterId = null;
        this.startedAt = 0L;
        this.untilAt = -1L;
        this.noticeToVacate = null;

        return renter;
    }

    /**
     * Checks whether the given player is the current renter.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isRenterer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isRenterer(player.getUniqueId());
    }

    /**
     * Checks whether the given UUID is the current renter.
     *
     * @param renterId the renter id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isRenterer(@NotNull UUID renterId) {
        if (renterId == null) {
            throw new IllegalArgumentException("Parameter 'renterId' must not be null.");
        }

        return this.renterId != null && this.renterId.equals(renterId);
    }

    /**
     * Returns the renter as an offline player.
     *
     * @return the renter
     */
    public @Nullable OfflinePlayer getRenter() {
        if (INSTANCE == null || renterId == null) return null;

        return INSTANCE.getOfflinePlayerSync(renterId);
    }

    /**
     * Returns the renter's display name safely.
     *
     * @return the renter name
     */
    public String getRenterName() {
        OfflinePlayer player = getRenter();

        return player == null ? "?" : player.getName();
    }

    /**
     * Whether this rent currently has a renter.
     *
     * @return the result
     */
    public boolean hasRenter() {
        return renterId != null;
    }

    /**
     * Returns the rental duration in milliseconds.
     *
     * @return the duration
     */
    public long getDuration() {
        return duration;
    }

    /**
     * Sets the rental duration in milliseconds.
     *
     * @param duration the duration
     */
    public void setDuration(long duration) {
        this.duration = duration;
    }

    /**
     * Whether this is a permanent (non-expiring) rental.
     *
     * @return the result
     */
    public boolean isPermanent() {
        return duration == -1L;
    }

    /**
     * Returns the timestamp when the rental started.
     *
     * @return the started at
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * Sets the timestamp when the rental started.
     *
     * @param startedAt the started at
     */
    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
    }

    /**
     * Returns the timestamp when the rental ends.
     *
     * @return the until at
     */
    public long getUntilAt() {
        return untilAt;
    }

    /**
     * Sets the timestamp when the rental ends.
     *
     * @param untilAt the until at
     */
    public void setUntilAt(long untilAt) {
        this.untilAt = untilAt;
    }

    /**
     * Whether the rental has expired.
     *
     * @return the result
     */
    public boolean isExpired() {
        if (untilAt == -1L) return false;
        return System.currentTimeMillis() >= untilAt;
    }

    /**
     * Returns the notice-to-vacate, if any.
     *
     * @return the notice to vacate
     */
    public @Nullable SeNoticeToVacate getNoticeToVacate() {
        return noticeToVacate;
    }

    /**
     * Sets the notice-to-vacate.
     *
     * @param noticeToVacate the notice to vacate
     */
    public void setNoticeToVacate(@Nullable SeNoticeToVacate noticeToVacate) {
        this.noticeToVacate = noticeToVacate;
    }

    /**
     * Whether a notice-to-vacate has been issued.
     *
     * @return the result
     */
    public boolean hasNoticeToVacate() {
        return noticeToVacate != null;
    }

    /**
     * Returns the security deposit amount.
     *
     * @return the security deposit
     */
    public double getSecurityDeposit() {
        return securityDeposit;
    }

    /**
     * Sets the security deposit amount.
     *
     * @param securityDeposit the security deposit
     */
    public void setSecurityDeposit(double securityDeposit) {
        this.securityDeposit = securityDeposit;
    }

    /**
     * Returns the rental price.
     *
     * @return the price
     */
    public double getPrice() {
        return price;
    }

    /**
     * Sets the rental price.
     *
     * @param price the price
     */
    public void setPrice(double price) {
        this.price = price;
    }

    /**
     * Serialize the rent to a comma-separated string.
     *
     * @return the result
     */
    public String serialize() {
        String noticeStr = noticeToVacate != null ? noticeToVacate.serialize() : "null";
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
