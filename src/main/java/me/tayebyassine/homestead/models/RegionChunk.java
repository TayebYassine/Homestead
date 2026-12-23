package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A chunk claimed by a region, indexed by region ID and world position for fast lookups.
 */
public final class RegionChunk {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final UUID worldId;
    private final int x;
    private final int z;
    private volatile long regionId;
    private long claimedAt;
    private boolean forceLoaded;

    /**
     * Creates a chunk claim from a Bukkit chunk.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionChunk(long regionId, @NotNull Chunk chunk) {
        this(regionId, checkParam(chunk, "chunk").getWorld().getUID(), chunk.getX(), chunk.getZ(), System.currentTimeMillis(), false);
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a chunk claim from a world and chunk coordinates.
     *
     * @param regionId the region id
     * @param world the world
     * @param x the x
     * @param z the z
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionChunk(long regionId, @NotNull World world, int x, int z) {
        this(regionId, checkParam(world, "world").getUID(), x, z, System.currentTimeMillis(), false);
    }

    /**
     * Creates a chunk claim with a generated snowflake ID.
     *
     * @param regionId the region id
     * @param worldId the world id
     * @param x the x
     * @param z the z
     * @param claimedAt the claimed at
     * @param forceLoaded the force loaded
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionChunk(long regionId, @NotNull UUID worldId, int x, int z, long claimedAt, boolean forceLoaded) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.worldId = worldId;
        this.x = x;
        this.z = z;
        this.claimedAt = claimedAt;
        this.forceLoaded = forceLoaded;
    }

    /**
     * Creates a chunk claim from stored data, keeping its existing ID.
     *
     * @param id the id
     * @param regionId the region id
     * @param worldId the world id
     * @param x the x
     * @param z the z
     * @param claimedAt the claimed at
     * @param forceLoaded the force loaded
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionChunk(long id, long regionId, @NotNull UUID worldId, int x, int z, long claimedAt, boolean forceLoaded) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        this.id = id;
        this.regionId = regionId;
        this.worldId = worldId;
        this.x = x;
        this.z = z;
        this.claimedAt = claimedAt;
        this.forceLoaded = forceLoaded;
    }

    /**
     * Returns the chunk's snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the owning region ID.
     *
     * @return the region id
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the owning region ID and updates the region and position indexed caches. Nothing happens if the
     * region is being deleted.
     *
     * @param regionId the region id
     */
    public void setRegionId(long regionId) {
        synchronized (Homestead.CHUNK_CACHE) {
            long oldRegionId = this.regionId;

            if (oldRegionId == regionId) {
                return;
            }

            Region region = RegionManager.findRegion(regionId);

            // No row is moved into a region that is being deleted.
            if (region != null && region.isBankClosed()) {
                return;
            }

            this.regionId = regionId;

            // A chunk that was unclaimed in the meantime stays unclaimed.
            if (Homestead.CHUNK_CACHE.get(id) == this) {
                Homestead.REGION_INDEXED_CHUNK_CACHE.removeFromRegion(this, oldRegionId);
                Homestead.REGION_INDEXED_CHUNK_CACHE.add(this);
            }
        }
    }

    /**
     * Returns the parent region, or {@code null} if not found.
     *
     * @return the region
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name, or {@code "?"} if not found.
     *
     * @return the region name
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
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
     * Returns the Bukkit world, or {@code null} if it is not loaded.
     *
     * @return the world
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the chunk x coordinate.
     *
     * @return the x
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the chunk z coordinate.
     *
     * @return the z
     */
    public int getZ() {
        return z;
    }

    /**
     * Returns the claim timestamp in epoch millis.
     *
     * @return the claimed at
     */
    public long getClaimedAt() {
        return claimedAt;
    }

    /**
     * Sets the claim timestamp.
     *
     * @param claimedAt the claimed at
     */
    public void setClaimedAt(long claimedAt) {
        this.claimedAt = claimedAt;
        update();
    }

    /**
     * Returns whether the chunk is force-loaded.
     *
     * @return the result
     */
    public boolean isForceLoaded() {
        return forceLoaded;
    }

    /**
     * Sets whether the chunk is force-loaded.
     *
     * @param forceLoaded the force loaded
     */
    public void setForceLoaded(boolean forceLoaded) {
        this.forceLoaded = forceLoaded;
        update();
    }

    /**
     * Returns the Bukkit chunk, or {@code null} if the world is not loaded.
     *
     * @return the result
     */
    public @Nullable Chunk toBukkit() {
        World world = getWorld();
        if (world == null) return null;
        return world.getChunkAt(x, z);
    }

    /**
     * Returns a location at the center of the chunk surface, or {@code null} if the world is not loaded.
     *
     * @return the result
     */
    public @Nullable Location toBukkitLocation() {
        World world = getWorld();

        if (world == null) return null;

        Location location = new Location(world, x * 16 + 8, 64, z * 16 + 8);

        location.setY(world.getHighestBlockYAt(location) + 2);

        return location;
    }

    /**
     * Returns a display location without the highest-block-Y adjustment, or {@code null} if the world is
     * not loaded.
     *
     * @return the result
     */
    public @Nullable Location toBukkitDisplayLocation() {
        World world = getWorld();

        if (world == null) return null;

        return new Location(world, x * 16 + 8, 64, z * 16 + 8);
    }

    /* Checks whether this object equals another one. */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof RegionChunk other)) return false;
        return this.x == other.x && this.z == other.z && this.worldId.equals(other.worldId);
    }

    /* Returns the hash code of this object. */
    @Override
    public int hashCode() {
        return java.util.Objects.hash(worldId, x, z);
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.CHUNK_CACHE.update(this);
    }
}
