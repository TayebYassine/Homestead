package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.player.PlayerLandEnterAndExitListener;
import me.tayebyassine.homestead.utility.chunk.ProtectionMode;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.plugin.MapColor;
import me.tayebyassine.homestead.utility.time.LandTime;
import me.tayebyassine.homestead.utility.weather.LandWeather;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A claimable land, the primary territorial unit, with an owner, flags, finances, map options,
 * weather/time overrides, and optional rent. Mutations persist automatically through
 * {@link #update()}.
 */
public final class Land {
    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final long createdAt;
    private String name;
    private String displayName;
    private String description;
    private volatile UUID ownerId;
    private LandType landType = LandType.CHUNK;
    private SeLocation location;
    private long playerFlags = 0L;
    private long worldFlags = 0L;
    private double taxes = 0.0;
    private volatile double bank = 0.0;
    private volatile boolean bankClosed = false;
    private int mapColor = MapColor.DEFAULT;
    private String mapIcon;
    private SeRent rent;
    private int weather = LandWeather.SERVER;
    private int time = LandTime.SERVER;
    private SeLocation welcomeSign;
    private long upkeepAt = 0L;

    /**
     * Creates a new land owned by the given player, with a generated snowflake ID.
     *
     * @param name Name of the new land.
     * @param player Target player.
     */
    public Land(@NotNull String name, @NotNull OfflinePlayer player) {
        this(name, player.getUniqueId());
    }

    /**
     * Creates a new land for the given owner UUID, with a generated snowflake ID.
     *
     * @param name Name of the new land.
     * @param ownerId UUID of the owner.
     */
    public Land(@NotNull String name, @NotNull UUID ownerId) {
        this.id = Homestead.getSnowflake().nextId();
        this.name = name;
        this.ownerId = ownerId;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a new land of the given type for the given owner UUID, with a generated snowflake ID.
     *
     * @param name Name of the new land.
     * @param ownerId UUID of the owner.
     * @param landType Type of the land.
     */
    public Land(@NotNull String name, @NotNull UUID ownerId, @NotNull LandType landType) {
        this(name, ownerId);
        this.landType = landType;
    }

    /**
     * Restores a land from persisted data with its land type.
     *
     * @param id ID of the land.
     * @param name Name of the new land.
     * @param ownerId UUID of the owner.
     * @param createdAt Creation timestamp in epoch milliseconds.
     * @param landType Type of the land.
     */
    public Land(long id, @NotNull String name, @NotNull UUID ownerId, long createdAt, @NotNull LandType landType) {
        this(id, name, ownerId, createdAt);
        this.landType = landType;
    }

    /**
     * Restores a land from persisted data.
     *
     * @param id ID of the land.
     * @param name Name of the new land.
     * @param ownerId UUID of the owner.
     * @param createdAt Creation timestamp in epoch milliseconds.
     */
    public Land(long id, @NotNull String name, @NotNull UUID ownerId, long createdAt) {
        this.id = id;
        this.name = name;
        this.ownerId = ownerId;
        this.createdAt = createdAt;
    }

    /**
     * Returns the land type.
     *
     * @return Land type.
     */
    public @NotNull LandType getLandType() {
        return landType;
    }

    /**
     * Sets the land type.
     *
     * @param landType Type of the land.
     */
    public void setLandType(@NotNull LandType landType) {
        this.landType = landType;
        update();
    }

    /**
     * Checks whether the land claims whole chunks.
     *
     * @return Whether the land claims whole chunks.
     */
    public boolean isChunk() {
        return landType == LandType.CHUNK;
    }

    /**
     * Checks whether the land claims areas.
     *
     * @return Whether the land claims areas.
     */
    public boolean isArea() {
        return landType == LandType.AREA;
    }

    /**
     * Returns the chunks of this land.
     *
     * @return Chunks of this land.
     */
    public @NotNull List<Chunk> getChunks() {
        return Homestead.LAND_INDEXED_CHUNK_CACHE.get(id);
    }

    /**
     * Returns the areas of this land.
     *
     * @return Areas of this land.
     */
    public @NotNull List<Area> getAreas() {
        final List<Area> areas = new ArrayList<>();

        for (Area area : Homestead.AREA_CACHE.values()) {
            if (area.getLandId() == id) {
                areas.add(area);
            }
        }

        return areas;
    }

    /**
     * Returns the groups of this land.
     *
     * @return Groups of this land.
     */
    public @NotNull List<Group> getGroups() {
        final List<Group> groups = new ArrayList<>();

        for (Group group : Homestead.GROUP_CACHE.values()) {
            if (group.getLandId() == id) {
                groups.add(group);
            }
        }

        return groups;
    }

    /**
     * Returns the members of this land.
     *
     * @return Members of this land.
     */
    public @NotNull List<Member> getMembers() {
        return Homestead.MEMBER_CACHE.getByLand(id);
    }

    /**
     * Returns the land's snowflake ID.
     *
     * @return Land's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp in epoch millis.
     *
     * @return Creation timestamp in epoch millis.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the land name.
     *
     * @return Land name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the land name.
     *
     * @param name New name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the optional display name.
     *
     * @return Optional display name.
     */
    public @Nullable String getDisplayName() {
        return displayName;
    }

    /**
     * Sets the optional display name.
     *
     * @param displayName New display name.
     */
    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName;
        update();
    }

    /**
     * Returns the optional description.
     *
     * @return Optional description.
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * Sets the optional description.
     *
     * @param description New description.
     */
    public void setDescription(@Nullable String description) {
        this.description = description;
        update();
    }

    /**
     * Returns the owner UUID.
     *
     * @return Owner UUID.
     */
    public @NotNull UUID getOwnerId() {
        return ownerId;
    }

    /**
     * Sets the owner UUID.
     *
     * @param ownerId UUID of the owner.
     */
    public void setOwnerId(@NotNull UUID ownerId) {
        final UUID previous = this.ownerId;

        this.ownerId = ownerId;
        update();
        forgetEntry(previous);
    }

    /**
     * Returns the owner as an offline player.
     *
     * @return Owner as an offline player.
     */
    public @Nullable OfflinePlayer getOwner() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(ownerId);
    }

    /**
     * Sets the owner.
     *
     * @param owner New owner.
     */
    public void setOwner(@NotNull OfflinePlayer owner) {
        setOwnerId(owner.getUniqueId());
    }

    /**
     * Returns the owner's name safely.
     *
     * @return Owner's name safely.
     */
    public @NotNull String getOwnerName() {
        final OfflinePlayer player = getOwner();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Checks whether the given player is the owner.
     *
     * @param player Player to check.
     * @return Whether the given player is the owner.
     */
    public boolean isOwner(@NotNull OfflinePlayer player) {
        return isOwner(player.getUniqueId());
    }

    /**
     * Checks whether the given UUID is the owner.
     *
     * @param id ID of the land.
     * @return Whether the given UUID is the owner.
     */
    public boolean isOwner(@NotNull UUID id) {
        return this.ownerId.equals(id);
    }

    /**
     * Returns the land's set location (spawn/home point), or {@code null} if not set or its world is not loaded.
     *
     * @return Land's set location (spawn/home point), or {@code null} if not set or its world is not loaded.
     */
    public @Nullable SeLocation getLocation() {
        final SeLocation location = this.location;
        return location == null || location.getWorld() == null ? null : location;
    }

    /**
     * Sets the land's location from a Bukkit location.
     *
     * @param location Target location.
     */
    public void setLocation(@Nullable Location location) {
        this.location = location == null ? null : new SeLocation(location);
        update();
    }

    /**
     * Sets the land's location from a serializable location.
     *
     * @param location Target location.
     */
    public void setLocation(@Nullable SeLocation location) {
        this.location = location;
        update();
    }

    /**
     * Get the land's set location, also in a world that is not loaded.
     *
     * @return Location, or {@code null} if not set.
     */
    public @Nullable SeLocation getStoredLocation() {
        return location;
    }

    /**
     * Resets the land's location to {@code null}.
     */
    public void resetLocation() {
        this.location = null;
        update();
    }

    /**
     * Returns the player flags bitmask.
     *
     * @return Player flags bitmask.
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask.
     *
     * @param playerFlags Player flag bitmask.
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Checks whether a specific player flag is set.
     *
     * @param flag Flag bitmask.
     * @return Whether a specific player flag is set.
     */
    public boolean isPlayerFlagSet(long flag) {
        if (ProtectionMode.isEnabled()) return false;

        return FlagCalculator.isFlagSet(playerFlags, flag);
    }

    /**
     * Checks whether a specific player flag is set.
     *
     * @param flag Flag to check.
     * @return Whether a specific player flag is set.
     */
    public boolean isPlayerFlagSet(@NotNull PlayerFlag flag) {
        return isPlayerFlagSet(flag.getBitmask());
    }

    /**
     * Returns the world flags' bitmask.
     *
     * @return World flags' bitmask.
     */
    public long getWorldFlags() {
        return worldFlags;
    }

    /**
     * Sets the world flags' bitmask.
     *
     * @param worldFlags World flag bitmask.
     */
    public void setWorldFlags(long worldFlags) {
        this.worldFlags = worldFlags;
        update();
    }

    /**
     * Checks whether a specific world flag is set.
     *
     * @param flag Flag bitmask.
     * @return Whether a specific world flag is set.
     */
    public boolean isWorldFlagSet(long flag) {
        if (ProtectionMode.isEnabled()) return false;

        return FlagCalculator.isFlagSet(worldFlags, flag);
    }

    /**
     * Checks whether a specific world flag is set.
     *
     * @param flag Flag to check.
     * @return Whether a specific world flag is set.
     */
    public boolean isWorldFlagSet(@NotNull WorldFlag flag) {
        return isWorldFlagSet(flag.getBitmask());
    }

    /**
     * Returns the accumulated taxes.
     *
     * @return Accumulated taxes.
     */
    public double getTaxes() {
        return taxes;
    }

    /**
     * Sets the accumulated taxes.
     *
     * @param taxes New tax amount.
     */
    public void setTaxes(double taxes) {
        this.taxes = taxes;
        update();
    }

    /**
     * Returns the bank balance.
     *
     * @return Bank balance.
     */
    public double getBank() {
        return bank;
    }

    /**
     * Sets the bank balance.
     *
     * @param bank New bank balance.
     */
    public synchronized void setBank(double bank) {
        this.bank = bank;
        update();
    }

    /**
     * Deposit an amount into the bank.
     *
     * @param amount Amount to deposit.
     */
    public void depositBank(double amount) {
        addToBank(amount, Double.POSITIVE_INFINITY);
    }

    /**
     * Deposit an amount into the bank if the new balance is below the
     * limit and the land are not being deleted.
     *
     * @param amount Amount to deposit.
     * @param limit Balance that must not be reached.
     * @return {@code true} if it was deposited.
     */
    public synchronized boolean addToBank(double amount, double limit) {
        if (bankClosed || !(amount > 0 && bank + amount < limit)) return false;

        setBank(bank + amount);

        return true;
    }

    /**
     * Withdraw an amount from the bank.
     *
     * @param amount Amount to withdraw.
     */
    public synchronized void withdrawBank(double amount) {
        if (amount <= 0 || !Double.isFinite(amount)) return;

        setBank(Math.max(0, bank - amount));
    }

    /**
     * Withdraw exactly an amount from the bank, or nothing.
     *
     * @param amount Amount to withdraw.
     * @return {@code true} if the bank had enough.
     */
    public synchronized boolean payFromBank(double amount) {
        if (!(amount <= bank)) return false;

        withdrawBank(amount);

        return true;
    }

    /**
     * Withdraw what the bank has, at most an amount.
     *
     * @param amount Maximum amount to withdraw.
     * @return Amount that was withdrawn.
     */
    public synchronized double takeFromBank(double amount) {
        final double taken = Math.min(amount, bank);

        if (!Double.isFinite(taken) || taken <= 0) return 0;

        withdrawBank(taken);

        return taken;
    }

    /**
     * Withdraw everything and refuse every later deposit, for a land
     * that is about to be deleted.
     *
     * @return Amount that was withdrawn.
     */
    public synchronized double closeBank() {
        bankClosed = true;

        return takeFromBank(Double.POSITIVE_INFINITY);
    }

    /**
     * Accept deposits again, because the land is not deleted.
     *
     * @param amount What {@link #closeBank()} took.
     */
    public synchronized void reopenBank(double amount) {
        bankClosed = false;

        addToBank(amount, Double.POSITIVE_INFINITY);
    }

    /**
     * @return {@code true} while the land is being deleted.
     */
    public boolean isBankClosed() {
        return bankClosed;
    }

    /**
     * Returns the map color index.
     *
     * @return Map color index.
     */
    public int getMapColor() {
        return mapColor;
    }

    /**
     * Sets the map color index.
     *
     * @param mapColor New map color index.
     */
    public void setMapColor(int mapColor) {
        this.mapColor = mapColor;
        update();
    }

    /**
     * Returns the map icon code.
     *
     * @return Map icon code.
     */
    public @Nullable String getMapIcon() {
        return mapIcon;
    }

    /**
     * Sets the map icon code.
     *
     * @param mapIcon New map icon code.
     */
    public void setMapIcon(@Nullable String mapIcon) {
        this.mapIcon = mapIcon;
        update();
    }

    /**
     * Returns the rent configuration.
     *
     * @return Rent configuration.
     */
    public @NotNull SeRent getRent() {
        if (rent == null) {
            rent = new SeRent();
        }
        return rent;
    }

    /**
     * Sets the rent configuration.
     *
     * @param rent New rent.
     */
    public void setRent(@Nullable SeRent rent) {
        final UUID previous = getRent().getRenterId();

        this.rent = rent != null ? rent : new SeRent();
        update();
        forgetEntry(previous);
        forgetEntry(this.rent.getRenterId());
    }

    /**
     * Starts a rent, unless there is one.
     *
     * @param rent Target rent.
     * @return {@code false} if there is a renter already.
     */
    public synchronized boolean startRent(@NotNull SeRent rent) {
        if (getRent().hasRenter()) return false;

        setRent(rent);

        return true;
    }

    /**
     * Ends the rent and gives the renter the deposit back. Of several calls only the one that removed the renter does.
     *
     * @return {@code true} if there was a renter.
     */
    public boolean endRent() {
        final UUID renter;
        final double deposit;

        synchronized (this) {
            renter = getRent().clearRenter();
            deposit = rent.getSecurityDeposit();
        }

        if (renter == null) return false;

        OwedMoney.pay(renter, deposit);

        update();
        forgetEntry(renter);

        return true;
    }

    /**
     * The next step of the player here is judged again.
     *
     * @param playerId UUID of the player.
     */
    private void forgetEntry(@Nullable UUID playerId) {
        if (playerId != null) PlayerLandEnterAndExitListener.forget(playerId, id);
    }

    /**
     * Returns the weather override.
     *
     * @return Weather override.
     */
    public int getWeather() {
        return weather;
    }

    /**
     * Sets the weather override.
     *
     * @param weather New weather override.
     */
    public void setWeather(int weather) {
        this.weather = weather;
        update();
    }

    /**
     * Returns the time override.
     *
     * @return Time override.
     */
    public int getTime() {
        return time;
    }

    /**
     * Sets the time override.
     *
     * @param time New time override.
     */
    public void setTime(int time) {
        this.time = time;
        update();
    }

    /**
     * Returns the welcome sign location, or {@code null} if not set or its world is not loaded.
     *
     * @return Welcome sign location, or {@code null} if not set or its world is not loaded.
     */
    public @Nullable SeLocation getWelcomeSign() {
        final SeLocation sign = this.welcomeSign;
        return sign == null || sign.getWorld() == null ? null : sign;
    }

    /**
     * Sets the welcome sign location.
     *
     * @param welcomeSign Welcome sign location.
     */
    public void setWelcomeSign(@Nullable SeLocation welcomeSign) {
        this.welcomeSign = welcomeSign;
        update();
    }

    /**
     * Get the welcome sign location, also in a world that is not loaded.
     *
     * @return Sign location, or {@code null} if not set.
     */
    public @Nullable SeLocation getStoredWelcomeSign() {
        return welcomeSign;
    }

    /**
     * Returns the last upkeep timestamp.
     *
     * @return Last upkeep timestamp.
     */
    public long getUpkeepAt() {
        return upkeepAt;
    }

    /**
     * Sets the last upkeep timestamp.
     *
     * @param upkeepAt Upkeep timestamp in epoch milliseconds.
     */
    public void setUpkeepAt(long upkeepAt) {
        this.upkeepAt = upkeepAt;
        update();
    }

    /**
     * Checks if the land is public.
     *
     * @return Whether the land is public.
     */
    public boolean isPublic() {
        return FlagCalculator.isFlagSet(playerFlags, PlayerFlag.PASSTHROUGH.getBitmask()) && FlagCalculator.isFlagSet(playerFlags, PlayerFlag.TELEPORT_SPAWN.getBitmask());
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LAND_CACHE.update(this);
    }
}
