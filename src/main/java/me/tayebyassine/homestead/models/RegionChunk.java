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
     */
    public RegionChunk(long regionId, Chunk chunk) {
        this(regionId, chunk.getWorld().getUID(), chunk.getX(), chunk.getZ(), System.currentTimeMillis(), false);
    }

    /**
     * Creates a chunk claim from a world and chunk coordinates.
     */
    public RegionChunk(long regionId, World world, int x, int z) {
        this(regionId, world.getUID(), x, z, System.currentTimeMillis(), false);
    }

    /**
     * Creates a chunk claim with a generated snowflake ID.
     */
    public RegionChunk(long regionId, UUID worldId, int x, int z, long claimedAt, boolean forceLoaded) {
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
     */
    public RegionChunk(long id, long regionId, UUID worldId, int x, int z, long claimedAt, boolean forceLoaded) {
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
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the owning region ID.
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the owning region ID and updates the region and position indexed caches. Nothing happens if the
     * region is being deleted.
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
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name, or {@code "?"} if not found.
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the world UUID.
     */
    public @NotNull UUID getWorldId() {
        return worldId;
    }

    /**
     * Returns the Bukkit world, or {@code null} if it is not loaded.
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the chunk x coordinate.
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the chunk z coordinate.
     */
    public int getZ() {
        return z;
    }

    /**
     * Returns the claim timestamp in epoch millis.
     */
    public long getClaimedAt() {
        return claimedAt;
    }

    /**
     * Sets the claim timestamp.
     */
    public void setClaimedAt(long claimedAt) {
        this.claimedAt = claimedAt;
        update();
    }

    /**
     * Returns whether the chunk is force-loaded.
     */
    public boolean isForceLoaded() {
        return forceLoaded;
    }

    /**
     * Sets whether the chunk is force-loaded.
     */
    public void setForceLoaded(boolean forceLoaded) {
        this.forceLoaded = forceLoaded;
        update();
    }

    /**
     * Returns the Bukkit chunk, or {@code null} if the world is not loaded.
     */
    public @Nullable Chunk toBukkit() {
        World world = getWorld();
        if (world == null) return null;
        return world.getChunkAt(x, z);
    }

    /**
     * Returns a location at the center of the chunk surface, or {@code null} if the world is not loaded.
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
