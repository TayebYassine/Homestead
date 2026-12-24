package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.util.minecraft.chunks.ProtectionMode;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.plugins.MapColor;
import me.tayebyassine.homestead.util.minecraft.time.RegionTime;
import me.tayebyassine.homestead.util.minecraft.weather.RegionWeather;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A claimable region, the primary territorial unit, with an owner, flags, finances, map options,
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
    private int weather = RegionWeather.SERVER;
    private int time = RegionTime.SERVER;
    private SeLocation welcomeSign;
    private long upkeepAt = 0L;

    /**
     * Creates a new region owned by the given player, with a generated snowflake ID.
     *
     * @param name the name
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public Land(@NotNull String name, @NotNull OfflinePlayer player) {
        this(name, checkParam(player, "player").getUniqueId());
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a new region for the given owner UUID, with a generated snowflake ID.
     *
     * @param name the name
     * @param ownerId the owner id
     * @throws IllegalArgumentException if a parameter is null
     */
    public Land(@NotNull String name, @NotNull UUID ownerId) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (ownerId == null) {
            throw new IllegalArgumentException("Parameter 'ownerId' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.name = name;
        this.ownerId = ownerId;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a new land of the given type for the given owner UUID, with a generated snowflake ID.
     *
     * @param name the name
     * @param ownerId the owner id
     * @param landType the land type
     * @throws IllegalArgumentException if a parameter is null
     */
    public Land(@NotNull String name, @NotNull UUID ownerId, @NotNull LandType landType) {
        this(name, ownerId);
        this.landType = checkParam(landType, "landType");
    }

    /**
     * Restores a land from persisted data with its land type.
     *
     * @param id the id
     * @param name the name
     * @param ownerId the owner id
     * @param createdAt the created at
     * @param landType the land type
     * @throws IllegalArgumentException if a parameter is null
     */
    public Land(long id, @NotNull String name, @NotNull UUID ownerId, long createdAt, @NotNull LandType landType) {
        this(id, name, ownerId, createdAt);
        this.landType = checkParam(landType, "landType");
    }

    /**
     * Restores a land from persisted data.
     *
     * @param id the id
     * @param name the name
     * @param ownerId the owner id
     * @param createdAt the created at
     * @throws IllegalArgumentException if a parameter is null
     */
    public Land(long id, @NotNull String name, @NotNull UUID ownerId, long createdAt) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (ownerId == null) {
            throw new IllegalArgumentException("Parameter 'ownerId' must not be null.");
        }

        this.id = id;
        this.name = name;
        this.ownerId = ownerId;
        this.createdAt = createdAt;
    }

    /**
     * Returns the land type.
     *
     * @return the land type
     */
    public @NotNull LandType getLandType() {
        return landType;
    }

    /**
     * Sets the land type.
     *
     * @param landType the land type
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setLandType(@NotNull LandType landType) {
        this.landType = checkParam(landType, "landType");
        update();
    }

    /**
     * Checks whether the land claims whole chunks.
     *
     * @return the result
     */
    public boolean isChunk() {
        return landType == LandType.CHUNK;
    }

    /**
     * Checks whether the land claims areas.
     *
     * @return the result
     */
    public boolean isArea() {
        return landType == LandType.AREA;
    }

    /**
     * Returns the chunks of this land.
     *
     * @return the chunks
     */
    public @NotNull List<LandChunk> getChunks() {
        return Homestead.LAND_INDEXED_CHUNK_CACHE.get(id);
    }

    /**
     * Returns the areas of this land.
     *
     * @return the areas
     */
    public @NotNull List<LandArea> getAreas() {
        List<LandArea> areas = new ArrayList<>();

        for (LandArea area : Homestead.LAND_AREA_CACHE.values()) {
            if (area.getLandId() == id) {
                areas.add(area);
            }
        }

        return areas;
    }

    /**
     * Returns the groups of this land.
     *
     * @return the groups
     */
    public @NotNull List<Group> getGroups() {
        List<Group> groups = new ArrayList<>();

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
     * @return the members
     */
    public @NotNull List<LandMember> getMembers() {
        return Homestead.LAND_MEMBER_CACHE.getByLand(id);
    }

    /**
     * Returns the region's snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp in epoch millis.
     *
     * @return the created at
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the region name.
     *
     * @return the name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the region name.
     *
     * @param name the name
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setName(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        this.name = name;
        update();
    }

    /**
     * Returns the optional display name.
     *
     * @return the display name
     */
    public @Nullable String getDisplayName() {
        return displayName;
    }

    /**
     * Sets the optional display name.
     *
     * @param displayName the display name
     */
    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName;
        update();
    }

    /**
     * Returns the optional description.
     *
     * @return the description
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * Sets the optional description.
     *
     * @param description the description
     */
    public void setDescription(@Nullable String description) {
        this.description = description;
        update();
    }

    /**
     * Returns the owner UUID.
     *
     * @return the owner id
     */
    public @NotNull UUID getOwnerId() {
        return ownerId;
    }

    /**
     * Sets the owner UUID.
     *
     * @param ownerId the owner id
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setOwnerId(@NotNull UUID ownerId) {
        if (ownerId == null) {
            throw new IllegalArgumentException("Parameter 'ownerId' must not be null.");
        }

        UUID previous = this.ownerId;

        this.ownerId = ownerId;
        update();
        forgetEntry(previous);
    }

    /**
     * Returns the owner as an offline player.
     *
     * @return the owner
     */
    public @Nullable OfflinePlayer getOwner() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(ownerId);
    }

    /**
     * Sets the owner.
     *
     * @param owner the owner
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setOwner(@NotNull OfflinePlayer owner) {
        if (owner == null) {
            throw new IllegalArgumentException("Parameter 'owner' must not be null.");
        }

        setOwnerId(owner.getUniqueId());
    }

    /**
     * Returns the owner's name safely.
     *
     * @return the owner name
     */
    public @NotNull String getOwnerName() {
        OfflinePlayer player = getOwner();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Checks whether the given player is the owner.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isOwner(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isOwner(player.getUniqueId());
    }

    /**
     * Checks whether the given UUID is the owner.
     *
     * @param id the id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isOwner(@NotNull UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Parameter 'id' must not be null.");
        }

        return this.ownerId.equals(id);
    }

    /**
     * Returns the region's set location (spawn/home point), or {@code null} if not set or its world is not loaded.
     *
     * @return the location
     */
    public @Nullable SeLocation getLocation() {
        SeLocation location = this.location;
        return location == null || location.getWorld() == null ? null : location;
    }

    /**
     * Sets the region's location from a Bukkit location.
     *
     * @param location the location
     */
    public void setLocation(@Nullable Location location) {
        this.location = location == null ? null : new SeLocation(location);
        update();
    }

    /**
     * Sets the region's location from a serialisable location.
     *
     * @param location the location
     */
    public void setLocation(@Nullable SeLocation location) {
        this.location = location;
        update();
    }

    /**
     * Get the region's set location, also in a world that is not loaded.
     *
     * @return the location, or {@code null} if not set
     */
    public @Nullable SeLocation getStoredLocation() {
        return location;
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
     *
     * @return the player flags
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask.
     *
     * @param playerFlags the player flags
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Checks whether a specific player flag is set.
     *
     * @param flag the flag
     * @return the result
     */
    public boolean isPlayerFlagSet(long flag) {
        if (ProtectionMode.isEnabled()) return false;

        return FlagCalculator.isFlagSet(playerFlags, flag);
    }

    /**
     * Checks whether a specific player flag is set.
     *
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isPlayerFlagSet(@NotNull PlayerFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return isPlayerFlagSet(flag.getBitmask());
    }

    /**
     * Returns the world flags' bitmask.
     *
     * @return the world flags
     */
    public long getWorldFlags() {
        return worldFlags;
    }

    /**
     * Sets the world flags' bitmask.
     *
     * @param worldFlags the world flags
     */
    public void setWorldFlags(long worldFlags) {
        this.worldFlags = worldFlags;
        update();
    }

    /**
     * Checks whether a specific world flag is set.
     *
     * @param flag the flag
     * @return the result
     */
    public boolean isWorldFlagSet(long flag) {
        if (ProtectionMode.isEnabled()) return false;

        return FlagCalculator.isFlagSet(worldFlags, flag);
    }

    /**
     * Checks whether a specific world flag is set.
     *
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isWorldFlagSet(@NotNull WorldFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return isWorldFlagSet(flag.getBitmask());
    }

    /**
     * Returns the accumulated taxes.
     *
     * @return the taxes
     */
    public double getTaxes() {
        return taxes;
    }

    /**
     * Sets the accumulated taxes.
     *
     * @param taxes the taxes
     */
    public void setTaxes(double taxes) {
        this.taxes = taxes;
        update();
    }

    /**
     * Returns the bank balance.
     *
     * @return the bank
     */
    public double getBank() {
        return bank;
    }

    /**
     * Sets the bank balance.
     *
     * @param bank the bank
     */
    public synchronized void setBank(double bank) {
        this.bank = bank;
        update();
    }

    /**
     * Deposit an amount into the bank.
     *
     * @param amount the amount
     */
    public void depositBank(double amount) {
        addToBank(amount, Double.POSITIVE_INFINITY);
    }

    /**
     * Deposit an amount into the bank if the new balance is below the
     * limit and the region is not being deleted.
     *
     * @param amount the amount to deposit
     * @param limit  the balance that must not be reached
     * @return {@code true} if it was deposited
     */
    public synchronized boolean addToBank(double amount, double limit) {
        if (bankClosed || !(amount > 0 && bank + amount < limit)) return false;

        setBank(bank + amount);

        return true;
    }

    /**
     * Withdraw an amount from the bank.
     *
     * @param amount the amount
     */
    public synchronized void withdrawBank(double amount) {
        if (amount <= 0 || !Double.isFinite(amount)) return;

        setBank(Math.max(0, bank - amount));
    }

    /**
     * Withdraw exactly an amount from the bank, or nothing.
     *
     * @param amount the amount to withdraw
     * @return {@code true} if the bank had enough
     */
    public synchronized boolean payFromBank(double amount) {
        if (!(amount <= bank)) return false;

        withdrawBank(amount);

        return true;
    }

    /**
     * Withdraw what the bank has, at most an amount.
     *
     * @param amount the amount to withdraw at most
     * @return the amount that was withdrawn
     */
    public synchronized double takeFromBank(double amount) {
        double taken = Math.min(amount, bank);

        if (!Double.isFinite(taken) || taken <= 0) return 0;

        withdrawBank(taken);

        return taken;
    }

    /**
     * Withdraw everything and refuse every later deposit, for a region
     * that is about to be deleted.
     *
     * @return the amount that was withdrawn
     */
    public synchronized double closeBank() {
        bankClosed = true;

        return takeFromBank(Double.POSITIVE_INFINITY);
    }

    /**
     * Accept deposits again, because the region is not deleted.
     *
     * @param amount what {@link #closeBank()} took
     */
    public synchronized void reopenBank(double amount) {
        bankClosed = false;

        addToBank(amount, Double.POSITIVE_INFINITY);
    }

    /**
     * @return {@code true} while the region is being deleted
     */
    public boolean isBankClosed() {
        return bankClosed;
    }

    /**
     * Returns the map colour index.
     *
     * @return the map color
     */
    public int getMapColor() {
        return mapColor;
    }

    /**
     * Sets the map colour index.
     *
     * @param mapColor the map color
     */
    public void setMapColor(int mapColor) {
        this.mapColor = mapColor;
        update();
    }

    /**
     * Returns the map icon code.
     *
     * @return the map icon
     */
    public @Nullable String getMapIcon() {
        return mapIcon;
    }

    /**
     * Sets the map icon code.
     *
     * @param mapIcon the map icon
     */
    public void setMapIcon(@Nullable String mapIcon) {
        this.mapIcon = mapIcon;
        update();
    }

    /**
     * Returns the rent configuration.
     *
     * @return the rent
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
     * @param rent the rent
     */
    public void setRent(@Nullable SeRent rent) {
        UUID previous = getRent().getRenterId();

        this.rent = rent != null ? rent : new SeRent();
        update();
        forgetEntry(previous);
        forgetEntry(this.rent.getRenterId());
    }

    /**
     * Starts a rent, unless there is one.
     *
     * @return {@code false} if there is a renter already
     * @param rent the rent
     * @throws IllegalArgumentException if a parameter is null
     */
    public synchronized boolean startRent(@NotNull SeRent rent) {
        if (rent == null) {
            throw new IllegalArgumentException("Parameter 'rent' must not be null.");
        }

        if (getRent().hasRenter()) return false;

        setRent(rent);

        return true;
    }

    /**
     * Ends the rent and gives the renter the deposit back. Of several calls only the one that removed the renter does.
     *
     * @return {@code true} if there was a renter
     */
    public boolean endRent() {
        UUID renter;
        double deposit;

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
     * @param playerId the player id
     */
    private void forgetEntry(@Nullable UUID playerId) {
        if (playerId != null) PlayerRegionEnterAndExitListener.forget(playerId, id);
    }

    /**
     * Returns the weather override.
     *
     * @return the weather
     */
    public int getWeather() {
        return weather;
    }

    /**
     * Sets the weather override.
     *
     * @param weather the weather
     */
    public void setWeather(int weather) {
        this.weather = weather;
        update();
    }

    /**
     * Returns the time override.
     *
     * @return the time
     */
    public int getTime() {
        return time;
    }

    /**
     * Sets the time override.
     *
     * @param time the time
     */
    public void setTime(int time) {
        this.time = time;
        update();
    }

    /**
     * Returns the welcome sign location, or {@code null} if not set or its world is not loaded.
     *
     * @return the welcome sign
     */
    public @Nullable SeLocation getWelcomeSign() {
        SeLocation sign = this.welcomeSign;
        return sign == null || sign.getWorld() == null ? null : sign;
    }

    /**
     * Sets the welcome sign location.
     *
     * @param welcomeSign the welcome sign
     */
    public void setWelcomeSign(@Nullable SeLocation welcomeSign) {
        this.welcomeSign = welcomeSign;
        update();
    }

    /**
     * Get the welcome sign location, also in a world that is not loaded.
     *
     * @return the sign location, or {@code null} if not set
     */
    public @Nullable SeLocation getStoredWelcomeSign() {
        return welcomeSign;
    }

    /**
     * Returns the last upkeep timestamp.
     *
     * @return the upkeep at
     */
    public long getUpkeepAt() {
        return upkeepAt;
    }

    /**
     * Sets the last upkeep timestamp.
     *
     * @param upkeepAt the upkeep at
     */
    public void setUpkeepAt(long upkeepAt) {
        this.upkeepAt = upkeepAt;
        update();
    }

    /**
     * Checks if the region is public.
     *
     * @return the result
     */
    public boolean isPublic() {
        return FlagCalculator.isFlagSet(playerFlags, PlayerFlag.PASSTHROUGH.getBitmask()) && FlagCalculator.isFlagSet(playerFlags, PlayerFlag.TELEPORT_SPAWN.getBitmask());
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LAND_CACHE.update(this);
    }
}
