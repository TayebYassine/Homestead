package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.models.serialize.SeLocation;
import me.tayebyassine.homestead.models.serialize.SeRent;
import me.tayebyassine.homestead.util.minecraft.chunks.ProtectionMode;
import me.tayebyassine.homestead.util.minecraft.plugins.MapColor;
import me.tayebyassine.homestead.util.minecraft.time.RegionTime;
import me.tayebyassine.homestead.util.minecraft.weather.RegionWeather;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A claimable region, the primary territorial unit, with an owner, flags, finances, map options,
 * weather/time overrides, and optional rent. Mutations persist automatically through
 * {@link #update()}.
 */
public final class Region {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final long createdAt;
    private String name;
    private String displayName;
    private String description;
    private UUID ownerId;
    private SeLocation location;
    private long playerFlags = 0L;
    private long worldFlags = 0L;
    private double taxes = 0.0;
    private double bank = 0.0;
    private int mapColor = MapColor.DEFAULT;
    private String mapIcon;
    private SeRent rent;
    private int weather = RegionWeather.SERVER;
    private int time = RegionTime.SERVER;
    private SeLocation welcomeSign;
    private long upkeepAt = 0L;

    /**
     * Creates a new region owned by the given player, with a generated snowflake ID.
     */
    public Region(String name, OfflinePlayer player) {
        this(name, player.getUniqueId());
    }

    /**
     * Creates a new region for the given owner UUID, with a generated snowflake ID.
     */
    public Region(String name, UUID ownerId) {
        this.id = Homestead.getSnowflake().nextId();
        this.name = name;
        this.ownerId = ownerId;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Restores a region from persisted data.
     */
    public Region(long id, String name, UUID ownerId, long createdAt) {
        this.id = id;
        this.name = name;
        this.ownerId = ownerId;
        this.createdAt = createdAt;
    }

    /**
     * Returns the region's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp in epoch millis.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the region name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the region name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the optional display name.
     */
    public @Nullable String getDisplayName() {
        return displayName;
    }

    /**
     * Sets the optional display name.
     */
    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName;
        update();
    }

    /**
     * Returns the optional description.
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * Sets the optional description.
     */
    public void setDescription(@Nullable String description) {
        this.description = description;
        update();
    }

    /**
     * Returns the owner UUID.
     */
    public @NotNull UUID getOwnerId() {
        return ownerId;
    }

    /**
     * Sets the owner UUID.
     */
    public void setOwnerId(@NotNull UUID ownerId) {
        this.ownerId = ownerId;
        update();
    }

    /**
     * Returns the owner as an offline player.
     */
    public @Nullable OfflinePlayer getOwner() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(ownerId);
    }

    /**
     * Sets the owner.
     */
    public void setOwner(@NotNull OfflinePlayer owner) {
        this.ownerId = owner.getUniqueId();
        update();
    }

    /**
     * Returns the owner's name safely.
     */
    public @NotNull String getOwnerName() {
        OfflinePlayer player = getOwner();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Checks whether the given player is the owner.
     */
    public boolean isOwner(OfflinePlayer player) {
        return isOwner(player.getUniqueId());
    }

    /**
     * Checks whether the given UUID is the owner.
     */
    public boolean isOwner(UUID id) {
        return this.ownerId.equals(id);
    }

    /**
     * Returns the region's set location (spawn/home point).
     */
    public @Nullable SeLocation getLocation() {
        return location;
    }

    /**
     * Sets the region's location from a Bukkit location.
     */
    public void setLocation(@Nullable Location location) {
        this.location = location == null ? null : new SeLocation(location);
        update();
    }

    /**
     * Sets the region's location from a serialisable location.
     */
    public void setLocation(@Nullable SeLocation location) {
        this.location = location;
        update();
    }

    /**
     * Resets the region's location to {@code null}.
     */
    public void resetLocation() {
        this.location = null;
        update();
    }

    /**
     * Returns the player flags bitmask.
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask.
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Checks whether a specific player flag is set.
     */
    public boolean isPlayerFlagSet(long flag) {
        if (ProtectionMode.isEnabled()) return false;

        return FlagCalculator.isFlagSet(playerFlags, flag);
    }

    /**
     * Checks whether a specific player flag is set.
     */
    public boolean isPlayerFlagSet(PlayerFlag flag) {
        return isPlayerFlagSet(flag.getBitmask());
    }

    /**
     * Returns the world flags' bitmask.
     */
    public long getWorldFlags() {
        return worldFlags;
    }

    /**
     * Sets the world flags' bitmask.
     */
    public void setWorldFlags(long worldFlags) {
        this.worldFlags = worldFlags;
        update();
    }

    /**
     * Checks whether a specific world flag is set.
     */
    public boolean isWorldFlagSet(long flag) {
        if (ProtectionMode.isEnabled()) return false;

        return FlagCalculator.isFlagSet(worldFlags, flag);
    }

    /**
     * Checks whether a specific world flag is set.
     */
    public boolean isWorldFlagSet(WorldFlag flag) {
        return isWorldFlagSet(flag.getBitmask());
    }

    /**
     * Returns the accumulated taxes.
     */
    public double getTaxes() {
        return taxes;
    }

    /**
     * Sets the accumulated taxes.
     */
    public void setTaxes(double taxes) {
        this.taxes = taxes;
        update();
    }

    /**
     * Returns the bank balance.
     */
    public double getBank() {
        return bank;
    }

    /**
     * Sets the bank balance.
     */
    public void setBank(double bank) {
        this.bank = bank;
        update();
    }

    /**
     * Deposit an amount into the bank.
     */
    public void depositBank(double amount) {
        if (amount <= 0) return;

        setBank(getBank() + amount);
    }

    /**
     * Withdraw an amount from the bank.
     */
    public void withdrawBank(double amount) {
        if (amount <= 0 || !Double.isFinite(amount)) return;

        setBank(Math.max(0, getBank() - amount));
    }

    /**
     * Returns the map colour index.
     */
    public int getMapColor() {
        return mapColor;
    }

    /**
     * Sets the map colour index.
     */
    public void setMapColor(int mapColor) {
        this.mapColor = mapColor;
        update();
    }

    /**
     * Returns the map icon code.
     */
    public @Nullable String getMapIcon() {
        return mapIcon;
    }

    /**
     * Sets the map icon code.
     */
    public void setMapIcon(@Nullable String mapIcon) {
        this.mapIcon = mapIcon;
        update();
    }

    /**
     * Returns the rent configuration.
     */
    public @NotNull SeRent getRent() {
        if (rent == null) {
            rent = new SeRent();
        }
        return rent;
    }

    /**
     * Sets the rent configuration.
     */
    public void setRent(@Nullable SeRent rent) {
        this.rent = rent != null ? rent : new SeRent();
        update();
    }

    /**
     * Returns the weather override.
     */
    public int getWeather() {
        return weather;
    }

    /**
     * Sets the weather override.
     */
    public void setWeather(int weather) {
        this.weather = weather;
        update();
    }

    /**
     * Returns the time override.
     */
    public int getTime() {
        return time;
    }

    /**
     * Sets the time override.
     */
    public void setTime(int time) {
        this.time = time;
        update();
    }

    /**
     * Returns the welcome sign location.
     */
    public @Nullable SeLocation getWelcomeSign() {
        return welcomeSign;
    }

    /**
     * Sets the welcome sign location.
     */
    public void setWelcomeSign(@Nullable SeLocation welcomeSign) {
        this.welcomeSign = welcomeSign;
        update();
    }

    /**
     * Returns the last upkeep timestamp.
     */
    public long getUpkeepAt() {
        return upkeepAt;
    }

    /**
     * Sets the last upkeep timestamp.
     */
    public void setUpkeepAt(long upkeepAt) {
        this.upkeepAt = upkeepAt;
        update();
    }

    /**
     * Checks if the region is public.
     */
    public boolean isPublic() {
        return FlagCalculator.isFlagSet(playerFlags, PlayerFlag.PASSTHROUGH.getBitmask()) && FlagCalculator.isFlagSet(playerFlags, PlayerFlag.TELEPORT_SPAWN.getBitmask());
    }

    private void update() {
        Homestead.REGION_CACHE.putOrUpdate(this);
    }
}
