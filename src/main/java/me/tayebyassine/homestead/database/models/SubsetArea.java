package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A rectangular sub-area within a parent region. Sub-areas allow regions to be partitioned into
 * smaller parcels that can have independent flags and optionally be rented out.
 */
public final class SubsetArea {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final long createdAt;
    private long landId;
    private String name;
    private UUID worldId;
    private SeBlock point1;
    private SeBlock point2;
    private long playerFlags = 0L;
    private SeRent rent;

    /**
     * Creates a new sub-area with a generated snowflake ID.
     *
     * @param landId the region id
     * @param name the name
     * @param world the world
     * @param point1 the point1
     * @param point2 the point2
     * @param playerFlags the player flags
     * @throws IllegalArgumentException if a parameter is null
     */
    public SubsetArea(long landId, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2, long playerFlags) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        if (point1 == null) {
            throw new IllegalArgumentException("Parameter 'point1' must not be null.");
        }

        if (point2 == null) {
            throw new IllegalArgumentException("Parameter 'point2' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.name = name;
        this.worldId = world.getUID();
        this.point1 = new SeBlock(point1);
        this.point2 = new SeBlock(point2);
        this.playerFlags = playerFlags;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a sub-area from Bukkit blocks with deserialised rent data.
     *
     * @param id the id
     * @param landId the region id
     * @param name the name
     * @param worldId the world id
     * @param point1 the point1
     * @param point2 the point2
     * @param playerFlags the player flags
     * @param rent the rent
     * @param createdAt the created at
     * @throws IllegalArgumentException if a parameter is null
     */
    public SubsetArea(long id, long landId, @NotNull String name, @NotNull UUID worldId, @NotNull Block point1, @NotNull Block point2, long playerFlags, SeRent rent, long createdAt) {
        this(id, landId, name, worldId, new SeBlock(checkParam(point1, "point1")), new SeBlock(checkParam(point2, "point2")), playerFlags, rent, createdAt);
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a sub-area from pre-existing data (deserialization).
     *
     * @param id the id
     * @param landId the region id
     * @param name the name
     * @param worldId the world id
     * @param point1 the point1
     * @param point2 the point2
     * @param playerFlags the player flags
     * @param rent the rent
     * @param createdAt the created at
     * @throws IllegalArgumentException if a parameter is null
     */
    public SubsetArea(long id, long landId, @NotNull String name, @NotNull UUID worldId, @NotNull SeBlock point1, @NotNull SeBlock point2, long playerFlags, SeRent rent, long createdAt) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        if (point1 == null) {
            throw new IllegalArgumentException("Parameter 'point1' must not be null.");
        }

        if (point2 == null) {
            throw new IllegalArgumentException("Parameter 'point2' must not be null.");
        }

        this.id = id;
        this.landId = landId;
        this.name = name;
        this.worldId = worldId;
        this.point1 = point1;
        this.point2 = point2;
        this.playerFlags = playerFlags;
        this.rent = rent;
        this.createdAt = createdAt;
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
     * Returns the creation timestamp.
     *
     * @return the created at
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the parent region ID.
     *
     * @return the region id
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the parent region ID.
     *
     * @param landId the region id
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     *
     * @return the region
     */
    public @Nullable Land getLand() {
        return RegionManager.findRegion(landId);
    }

    /**
     * Returns the parent region's name safely.
     *
     * @return the region name
     */
    public @NotNull String getLandName() {
        Land region = getLand();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the sub-area name.
     *
     * @return the name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the sub-area name.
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
     * Returns the world UUID.
     *
     * @return the world id
     */
    public @NotNull UUID getWorldId() {
        return worldId;
    }

    /**
     * Sets the world UUID.
     *
     * @param worldId the world id
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setWorldId(@NotNull UUID worldId) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        this.worldId = worldId;
        update();
    }

    /**
     * Returns the Bukkit world.
     *
     * @return the world
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the first corner block.
     *
     * @return the point1
     */
    public @NotNull SeBlock getPoint1() {
        return point1;
    }

    /**
     * Sets the first corner from a serialisable block.
     *
     * @param point1 the point1
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPoint1(@NotNull SeBlock point1) {
        if (point1 == null) {
            throw new IllegalArgumentException("Parameter 'point1' must not be null.");
        }

        this.point1 = point1;
        update();
    }

    /**
     * Sets the first corner from a Bukkit block.
     *
     * @param block the block
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPoint1(@NotNull Block block) {
        if (block == null) {
            throw new IllegalArgumentException("Parameter 'block' must not be null.");
        }

        this.point1 = new SeBlock(block);
        update();
    }

    /**
     * Returns the second corner block.
     *
     * @return the point2
     */
    public @NotNull SeBlock getPoint2() {
        return point2;
    }

    /**
     * Sets the second corner from a serialisable block.
     *
     * @param point2 the point2
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPoint2(@NotNull SeBlock point2) {
        if (point2 == null) {
            throw new IllegalArgumentException("Parameter 'point2' must not be null.");
        }

        this.point2 = point2;
        update();
    }

    /**
     * Sets the second corner from a Bukkit block.
     *
     * @param block the block
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPoint2(@NotNull Block block) {
        if (block == null) {
            throw new IllegalArgumentException("Parameter 'block' must not be null.");
        }

        this.point2 = new SeBlock(block);
        update();
    }

    /**
     * Returns the minimum x coordinate.
     *
     * @return the min x
     */
    public int getMinX() {
        return Math.min(point1.getX(), point2.getX());
    }

    /**
     * Returns the maximum x coordinate.
     *
     * @return the max x
     */
    public int getMaxX() {
        return Math.max(point1.getX(), point2.getX());
    }

    /**
     * Returns the minimum y coordinate.
     *
     * @return the min y
     */
    public int getMinY() {
        return Math.min(point1.getY(), point2.getY());
    }

    /**
     * Returns the maximum y coordinate.
     *
     * @return the max y
     */
    public int getMaxY() {
        return Math.max(point1.getY(), point2.getY());
    }

    /**
     * Returns the minimum z coordinate.
     *
     * @return the min z
     */
    public int getMinZ() {
        return Math.min(point1.getZ(), point2.getZ());
    }

    /**
     * Returns the maximum z coordinate.
     *
     * @return the max z
     */
    public int getMaxZ() {
        return Math.max(point1.getZ(), point2.getZ());
    }

    /**
     * Returns the total block volume.
     *
     * @return the volume
     */
    public int getVolume() {
        int width = getMaxX() - getMinX() + 1;
        int height = getMaxY() - getMinY() + 1;
        int depth = getMaxZ() - getMinZ() + 1;
        return width * height * depth;
    }

    /**
     * Checks whether a serialisable block is inside this sub-area.
     *
     * @param block the block
     * @return the result
     */
    public boolean isBlockInside(SeBlock block) {
        if (block == null) return false;

        return isBlockInside(block.toBukkit());
    }

    /**
     * Checks whether a Bukkit block is inside this sub-area.
     *
     * @param block the block
     * @return the result
     */
    public boolean isBlockInside(Block block) {
        if (block == null) return false;

        return block.getX() >= getMinX() && block.getX() <= getMaxX()
                && block.getY() >= getMinY() && block.getY() <= getMaxY()
                && block.getZ() >= getMinZ() && block.getZ() <= getMaxZ();
    }

    /**
     * Checks whether a serializable location is inside this sub-area.
     *
     * @param location the location
     * @return the result
     */
    public boolean isLocationInside(SeLocation location) {
        if (location == null || location.getWorld() == null) return false;

        return isLocationInside(location.toBukkit());
    }

    /**
     * Checks whether a Bukkit location is inside this sub-area.
     *
     * @param location the location
     * @return the result
     */
    public boolean isLocationInside(org.bukkit.Location location) {
        if (location == null || location.getWorld() == null) return false;
        World subAreaWorld = getWorld();
        if (subAreaWorld == null || !location.getWorld().equals(subAreaWorld)) return false;

        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();

        return x >= getMinX() && x <= getMaxX()
                && y >= getMinY() && y <= getMaxY()
                && z >= getMinZ() && z <= getMaxZ();
    }

    /**
     * Checks whether this sub-area intersects another.
     *
     * @param other the other
     * @return the result
     */
    public boolean isIntersecting(SubsetArea other) {
        if (other == null) return false;
        if (!this.worldId.equals(other.worldId)) return false;

        return (this.getMinX() <= other.getMaxX() && this.getMaxX() >= other.getMinX())
                && (this.getMinY() <= other.getMaxY() && this.getMaxY() >= other.getMinY())
                && (this.getMinZ() <= other.getMaxZ() && this.getMaxZ() >= other.getMinZ());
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
     * The next step of the player in the region is judged again.
     *
     * @param playerId the player id
     */
    private void forgetEntry(@Nullable UUID playerId) {
        if (playerId != null) PlayerRegionEnterAndExitListener.forget(playerId, landId);
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.SUBSET_AREA_CACHE.update(this);
    }
}
