package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.serialize.SeBlock;
import me.tayebyassine.homestead.models.serialize.SeLocation;
import me.tayebyassine.homestead.models.serialize.SeRent;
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
public final class SubArea {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final long createdAt;
    private long regionId;
    private String name;
    private UUID worldId;
    private SeBlock point1;
    private SeBlock point2;
    private long playerFlags = 0L;
    private SeRent rent;

    /**
     * Creates a new sub-area with a generated snowflake ID.
     */
    public SubArea(long regionId, String name, World world, Block point1, Block point2, long playerFlags) {
        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.name = name;
        this.worldId = world.getUID();
        this.point1 = new SeBlock(point1);
        this.point2 = new SeBlock(point2);
        this.playerFlags = playerFlags;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a sub-area from Bukkit blocks with deserialised rent data.
     */
    public SubArea(long id, long regionId, String name, UUID worldId, Block point1, Block point2, long playerFlags, SeRent rent, long createdAt) {
        this(id, regionId, name, worldId, new SeBlock(point1), new SeBlock(point2), playerFlags, rent, createdAt);
    }

    /**
     * Creates a sub-area from pre-existing data (deserialization).
     */
    public SubArea(long id, long regionId, String name, UUID worldId, SeBlock point1, SeBlock point2, long playerFlags, SeRent rent, long createdAt) {
        this.id = id;
        this.regionId = regionId;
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
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the parent region ID.
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the parent region ID.
     */
    public void setRegionId(long regionId) {
        this.regionId = regionId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name safely.
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the sub-area name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the sub-area name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the world UUID.
     */
    public @NotNull UUID getWorldId() {
        return worldId;
    }

    /**
     * Sets the world UUID.
     */
    public void setWorldId(@NotNull UUID worldId) {
        this.worldId = worldId;
        update();
    }

    /**
     * Returns the Bukkit world.
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the first corner block.
     */
    public @NotNull SeBlock getPoint1() {
        return point1;
    }

    /**
     * Sets the first corner from a serialisable block.
     */
    public void setPoint1(@NotNull SeBlock point1) {
        this.point1 = point1;
        update();
    }

    /**
     * Sets the first corner from a Bukkit block.
     */
    public void setPoint1(@NotNull Block block) {
        this.point1 = new SeBlock(block);
        update();
    }

    /**
     * Returns the second corner block.
     */
    public @NotNull SeBlock getPoint2() {
        return point2;
    }

    /**
     * Sets the second corner from a serialisable block.
     */
    public void setPoint2(@NotNull SeBlock point2) {
        this.point2 = point2;
        update();
    }

    /**
     * Sets the second corner from a Bukkit block.
     */
    public void setPoint2(@NotNull Block block) {
        this.point2 = new SeBlock(block);
        update();
    }

    /**
     * Returns the minimum x coordinate.
     */
    public int getMinX() {
        return Math.min(point1.getX(), point2.getX());
    }

    /**
     * Returns the maximum x coordinate.
     */
    public int getMaxX() {
        return Math.max(point1.getX(), point2.getX());
    }

    /**
     * Returns the minimum y coordinate.
     */
    public int getMinY() {
        return Math.min(point1.getY(), point2.getY());
    }

    /**
     * Returns the maximum y coordinate.
     */
    public int getMaxY() {
        return Math.max(point1.getY(), point2.getY());
    }

    /**
     * Returns the minimum z coordinate.
     */
    public int getMinZ() {
        return Math.min(point1.getZ(), point2.getZ());
    }

    /**
     * Returns the maximum z coordinate.
     */
    public int getMaxZ() {
        return Math.max(point1.getZ(), point2.getZ());
    }

    /**
     * Returns the total block volume.
     */
    public int getVolume() {
        int width = getMaxX() - getMinX() + 1;
        int height = getMaxY() - getMinY() + 1;
        int depth = getMaxZ() - getMinZ() + 1;
        return width * height * depth;
    }

    /**
     * Checks whether a serialisable block is inside this sub-area.
     */
    public boolean isBlockInside(SeBlock block) {
        if (block == null) return false;

        return isBlockInside(block.toBukkit());
    }

    /**
     * Checks whether a Bukkit block is inside this sub-area.
     */
    public boolean isBlockInside(Block block) {
        if (block == null) return false;

        return block.getX() >= getMinX() && block.getX() <= getMaxX()
                && block.getY() >= getMinY() && block.getY() <= getMaxY()
                && block.getZ() >= getMinZ() && block.getZ() <= getMaxZ();
    }

    /**
     * Checks whether a serializable location is inside this sub-area.
     */
    public boolean isLocationInside(SeLocation location) {
        if (location == null || location.getWorld() == null) return false;

        return isLocationInside(location.toBukkit());
    }

    /**
     * Checks whether a Bukkit location is inside this sub-area.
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
     */
    public boolean isIntersecting(SubArea other) {
        if (other == null) return false;
        if (!this.worldId.equals(other.worldId)) return false;

        return (this.getMinX() <= other.getMaxX() && this.getMaxX() >= other.getMinX())
                && (this.getMinY() <= other.getMaxY() && this.getMaxY() >= other.getMinY())
                && (this.getMinZ() <= other.getMaxZ() && this.getMaxZ() >= other.getMinZ());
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
     */
    public synchronized boolean startRent(SeRent rent) {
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
     */
    private void forgetEntry(@Nullable UUID playerId) {
        if (playerId != null) PlayerRegionEnterAndExitListener.forget(playerId, regionId);
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.SUBAREA_CACHE.update(this);
    }
}
