package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A chunk claimed by a land, indexed by land ID and world position for fast lookups.
 */
public final class Chunk {
    private final long id;
    private final UUID worldId;
    private final int x;
    private final int z;
    private volatile long landId;
    private long claimedAt;
    private boolean forceLoaded;

    /**
     * Creates a chunk claim from a Bukkit chunk.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     */
    public Chunk(long landId, @NotNull org.bukkit.Chunk chunk) {
        this(landId, chunk.getWorld().getUID(), chunk.getX(), chunk.getZ(), System.currentTimeMillis(), false);
    }

    /**
     * Creates a chunk claim from a world and chunk coordinates.
     *
     * @param landId ID of the land.
     * @param world Target world.
     * @param x X coordinate.
     * @param z Z coordinate.
     */
    public Chunk(long landId, @NotNull World world, int x, int z) {
        this(landId, world.getUID(), x, z, System.currentTimeMillis(), false);
    }

    /**
     * Creates a chunk claim with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param worldId UUID of the world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @param claimedAt Claim timestamp in epoch milliseconds.
     * @param forceLoaded {@code true} to keep the chunk force-loaded.
     */
    public Chunk(long landId, @NotNull UUID worldId, int x, int z, long claimedAt, boolean forceLoaded) {
        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.worldId = worldId;
        this.x = x;
        this.z = z;
        this.claimedAt = claimedAt;
        this.forceLoaded = forceLoaded;
    }

    /**
     * Creates a chunk claim from stored data, keeping its existing ID.
     *
     * @param id ID of the chunk.
     * @param landId ID of the land.
     * @param worldId UUID of the world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @param claimedAt Claim timestamp in epoch milliseconds.
     * @param forceLoaded {@code true} to keep the chunk force-loaded.
     */
    public Chunk(long id, long landId, @NotNull UUID worldId, int x, int z, long claimedAt, boolean forceLoaded) {
        this.id = id;
        this.landId = landId;
        this.worldId = worldId;
        this.x = x;
        this.z = z;
        this.claimedAt = claimedAt;
        this.forceLoaded = forceLoaded;
    }

    /**
     * Returns the chunk's snowflake ID.
     *
     * @return Chunk's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the owning land ID.
     *
     * @return Owning land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the owning land ID and updates the land and position indexed caches. Nothing happens if the
     * land is being deleted.
     *
     * @param landId ID of the land.
     */
    public void setLandId(long landId) {
        synchronized (Homestead.CHUNK_CACHE) {
            final long oldLandId = this.landId;

            if (oldLandId == landId) {
                return;
            }

            final Land land = LandManager.findLand(landId);

            // No row is moved into a land that is being deleted.
            if (land != null && land.isBankClosed()) {
                return;
            }

            this.landId = landId;

            // A chunk that was unclaimed in the meantime stays unclaimed.
            if (Homestead.CHUNK_CACHE.get(id) == this) {
                Homestead.LAND_INDEXED_CHUNK_CACHE.removeFromLand(this, oldLandId);
                Homestead.LAND_INDEXED_CHUNK_CACHE.add(this);
            }
        }
    }

    /**
     * Returns the parent land, or {@code null} if not found.
     *
     * @return Parent land, or {@code null} if not found.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the parent land's name, or {@code "?"} if not found.
     *
     * @return Parent land's name, or {@code "?"} if not found.
     */
    public @NotNull String getLandName() {
        final Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the world UUID.
     *
     * @return World UUID.
     */
    public @NotNull UUID getWorldId() {
        return worldId;
    }

    /**
     * Returns the Bukkit world, or {@code null} if it is not loaded.
     *
     * @return Bukkit world, or {@code null} if it is not loaded.
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the chunk x coordinate.
     *
     * @return Chunk x coordinate.
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the chunk z coordinate.
     *
     * @return Chunk z coordinate.
     */
    public int getZ() {
        return z;
    }

    /**
     * Returns the claim timestamp in epoch millis.
     *
     * @return Claim timestamp in epoch millis.
     */
    public long getClaimedAt() {
        return claimedAt;
    }

    /**
     * Sets the claim timestamp.
     *
     * @param claimedAt Claim timestamp in epoch milliseconds.
     */
    public void setClaimedAt(long claimedAt) {
        this.claimedAt = claimedAt;
        update();
    }

    /**
     * Returns whether the chunk is force-loaded.
     *
     * @return Whether the chunk is force-loaded.
     */
    public boolean isForceLoaded() {
        return forceLoaded;
    }

    /**
     * Sets whether the chunk is force-loaded.
     *
     * @param forceLoaded New force-loaded state.
     */
    public void setForceLoaded(boolean forceLoaded) {
        this.forceLoaded = forceLoaded;
        update();
    }

    /**
     * Returns the Bukkit chunk, or {@code null} if the world is not loaded.
     *
     * @return Bukkit chunk, or {@code null} if the world is not loaded.
     */
    public @Nullable org.bukkit.Chunk toBukkit() {
        final World world = getWorld();
        if (world == null) return null;
        return world.getChunkAt(x, z);
    }

    /**
     * Returns a location at the center of the chunk surface, or {@code null} if the world is not loaded.
     *
     * @return Location at the center of the chunk surface, or {@code null} if the world is not loaded.
     */
    public @Nullable Location toBukkitLocation() {
        final World world = getWorld();

        if (world == null) return null;

        final Location location = new Location(world, x * 16 + 8, 64, z * 16 + 8);

        location.setY(world.getHighestBlockYAt(location) + 2);

        return location;
    }

    /**
     * Returns a display location without the highest-block-Y adjustment, or {@code null} if the world is
     * not loaded.
     *
     * @return Display location without the highest-block-Y adjustment, or {@code null} if the world is not loaded.
     */
    public @Nullable Location toBukkitDisplayLocation() {
        final World world = getWorld();

        if (world == null) return null;

        return new Location(world, x * 16 + 8, 64, z * 16 + 8);
    }

    /* Checks whether this object equals another one. */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Chunk other)) return false;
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
