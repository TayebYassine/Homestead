package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.cache.ChunkPositionKey;
import me.tayebyassine.homestead.integrations.FastAsyncWorldEditAPI;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.models.SubArea;
import me.tayebyassine.homestead.models.serialize.SeLocation;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.chunks.PersistentChunkTicket;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages chunk claims and the caches that index them by region and position.
 */
public final class ChunkManager {
    private static final Random RANDOM = new Random();

    private ChunkManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new chunk entry for a region, unless the chunk is claimed or the region is gone. One position never has
     * two entries, whichever threads claim it. Returns {@code null} if it was created, the reason otherwise.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     */
    private static Error createChunk(long regionId, Chunk chunk) {
        synchronized (Homestead.CHUNK_CACHE) {
            Region region = RegionManager.findRegion(regionId);

            // A closed bank: it is being deleted.
            if (region == null || region.isBankClosed()) {
                return Error.REGION_NOT_FOUND;
            }

            if (isChunkClaimed(chunk)) {
                return Error.CHUNK_ALREADY_CLAIMED;
            }

            RegionChunk regionChunk = new RegionChunk(
                    Homestead.getSnowflake().nextId(),
                    regionId,
                    chunk.getWorld().getUID(),
                    chunk.getX(),
                    chunk.getZ(),
                    System.currentTimeMillis(),
                    false
            );
            Homestead.CHUNK_CACHE.putOrUpdate(regionChunk);
            Homestead.REGION_INDEXED_CHUNK_CACHE.add(regionChunk);
            Homestead.POSITION_INDEXED_CHUNK_CACHE.add(regionChunk);
            return null;
        }
    }

    /**
     * Claims a chunk after checking the world, adjacency, and ownership rules.
     *
     * @param region the region
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Error claimChunk(@NotNull Region region, @NotNull Chunk chunk) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return claimChunk(region.getUniqueId(), chunk);
    }

    /**
     * Claims a chunk after checking the world, adjacency, and ownership rules.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Error claimChunk(long regionId, @NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        Region region = RegionManager.findRegion(regionId);

        if (region == null) {
            return Error.REGION_NOT_FOUND;
        }

        if (isChunkInDisabledWorld(chunk)) {
            return Error.CHUNK_IN_DISABLED_WORLD;
        }

        if (Resources.<RegionsFile>get(ResourceType.Regions).isAdjacentChunksRuleEnabled()
                && !getChunksOfRegion(regionId).isEmpty()
                && !hasAdjacentOwnedChunk(regionId, chunk)) {
            return Error.CHUNK_NOT_ADJACENT_TO_REGION;
        }

        return createChunk(regionId, chunk);
    }

    /**
     * Unclaims a chunk after protection and split checks.
     *
     * @param region the region
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Error unclaimChunk(@NotNull Region region, @NotNull Chunk chunk) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return unclaimChunk(region.getUniqueId(), chunk);
    }

    /**
     * Unclaims a chunk after protection and split checks.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Error unclaimChunk(long regionId, @NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return unclaimChunkInternal(regionId, chunk, false);
    }

    /**
     * Unclaims a chunk, bypassing split protection and ownership checks.
     *
     * @param region the region
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Error forceUnclaimChunk(@NotNull Region region, @NotNull Chunk chunk) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return unclaimChunkInternal(region.getUniqueId(), chunk, true);
    }

    /**
     * Unclaims a chunk, bypassing split protection and ownership checks.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Error forceUnclaimChunk(long regionId, @NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return unclaimChunkInternal(regionId, chunk, true);
    }

    /* Unclaims a chunk without extra checks. */
    private static Error unclaimChunkInternal(long regionId, Chunk chunk, boolean force) {
        Region region = RegionManager.findRegion(regionId);

        if (region == null) {
            return Error.REGION_NOT_FOUND;
        }

        if (Resources.<RegionsFile>get(ResourceType.Regions).isAdjacentChunksRuleEnabled()
                && !force && wouldSplitRegion(regionId, chunk)) {
            return Error.CHUNK_WOULD_SPLIT_REGION;
        }

        if (!undoClaim(regionId, chunk)) {
            return Error.CHUNK_NOT_FOUND;
        }

        releaseChunk(region, chunk.getWorld(), chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());

        return null;
    }

    /**
     * Deletes the claim of a chunk and nothing else: what stands in it stays as it is.
     *
     * @param regionId the region ID
     * @param chunk    the chunk
     * @return {@code false} if the region has no claim on the chunk, or another thread deleted it
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean undoClaim(long regionId, @NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        RegionChunk row = findChunk(chunk);

        return row != null && undoClaim(regionId, row);
    }

    /* Undoes a chunk claim. */
    private static boolean undoClaim(long regionId, RegionChunk row) {
        synchronized (Homestead.CHUNK_CACHE) {
            return row.getRegionId() == regionId && deleteChunk(row);
        }
    }

    /**
     * Unclaims a chunk of a region by its row, also while its world is not loaded.
     *
     * @param region the region
     * @param row    the chunk
     */
    static void forceUnclaimChunk(Region region, RegionChunk row) {
        if (undoClaim(region.getUniqueId(), row)) {
            releaseChunk(region, row.getWorld(), row.getWorldId(), row.getX(), row.getZ());
        }
    }

    /**
     * Ends what depends on the claim of a chunk. Loads no chunk.
     *
     * @param region  the region
     * @param world   the world, or {@code null} if it is not loaded
     * @param worldId the world ID
     * @param x       the X position of the chunk
     * @param z       the Z position of the chunk
     */
    private static void releaseChunk(Region region, World world, UUID worldId, int x, int z) {
        if (world != null) {
            onServerThread(world, x, z, () -> {
                // Unless somebody claimed it again.
                if (findChunk(worldId, x, z) == null) {
                    PersistentChunkTicket.removePersistent(Homestead.getInstance(), world, x, z);
                }
            });
        }

        for (SubArea subArea : SubAreaManager.getSubAreasOfRegion(region.getUniqueId())) {
            if (subArea.getWorldId().equals(worldId)
                    && subArea.getMinX() >> 4 <= x && x <= subArea.getMaxX() >> 4
                    && subArea.getMinZ() >> 4 <= z && z <= subArea.getMaxZ() >> 4) {
                SubAreaManager.deleteSubArea(subArea.getUniqueId());
            }
        }

        if (world != null && Resources.<ConfigFile>get(ResourceType.Config).regenerateChunksWithFAWE() && !Homestead.isFolia()) {
            Homestead.getInstance().runAsyncTask(() -> {
                if (findChunk(worldId, x, z) == null) {
                    FastAsyncWorldEditAPI.regenerateChunk(world, x, z);
                }
            });
        }

        SeLocation location = region.getStoredLocation();

        if (location != null && worldId.equals(location.getWorldId())
                && (int) Math.floor(location.getX()) >> 4 == x && (int) Math.floor(location.getZ()) >> 4 == z) {
            region.resetLocation();
        }
    }

    /**
     * Runs a task on the thread of the chunk, now if it is this one.
     *
     * @param world the world
     * @param x the x
     * @param z the z
     * @param task the task
     */
    private static void onServerThread(World world, int x, int z, Runnable task) {
        if (Homestead.isFolia() ? Bukkit.isOwnedByCurrentRegion(world, x, z) : Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            Homestead.getInstance().runLocationTask(new Location(world, x << 4, 0, z << 4), task);
        }
    }

    /**
     * Permanently deletes a chunk.
     *
     * @param chunk the chunk
     * @return the result
     */
    private static boolean deleteChunk(RegionChunk chunk) {
        return deleteChunk(chunk.getUniqueId());
    }

    /**
     * Permanently deletes a chunk.
     * Returns {@code false} if it was gone already.
     *
     * @param id the id
     * @return the result
     */
    private static boolean deleteChunk(long id) {
        synchronized (Homestead.CHUNK_CACHE) {
            RegionChunk r = Homestead.CHUNK_CACHE.remove(id);
            if (r != null) {
                Homestead.REGION_INDEXED_CHUNK_CACHE.remove(r);
                Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(r);
            }

            return r != null;
        }
    }

    /**
     * Returns all chunks belonging to a region.
     *
     * @param region the region
     * @return the chunks of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionChunk> getChunksOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getChunksOfRegion(region.getUniqueId());
    }

    /**
     * Returns all chunks belonging to a region.
     *
     * @param regionId the region id
     * @return the chunks of region
     */
    public static List<RegionChunk> getChunksOfRegion(long regionId) {
        return Homestead.REGION_INDEXED_CHUNK_CACHE.get(regionId);
    }

    /**
     * Returns the number of chunks in the server.
     *
     * @return the chunk count
     */
    public static int getChunkCount() {
        return getAll().size();
    }

    /**
     * Returns the number of chunks owned by a region.
     *
     * @param region the region
     * @return the chunk count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getChunkCount(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getChunkCount(region.getUniqueId());
    }

    /**
     * Returns the number of chunks owned by a region.
     *
     * @param regionId the region id
     * @return the chunk count
     */
    public static int getChunkCount(long regionId) {
        return getChunksOfRegion(regionId).size();
    }

    /**
     * Returns all claimed chunks in a specific world.
     *
     * @param world the world
     * @return the chunks in world
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionChunk> getChunksInWorld(@NotNull World world) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        return getChunksInWorld(world.getUID());
    }

    /**
     * Returns all claimed chunks in a specific world.
     *
     * @param worldId the world id
     * @return the chunks in world
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionChunk> getChunksInWorld(@NotNull UUID worldId) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        List<RegionChunk> result = new ArrayList<>();
        for (RegionChunk chunk : getAll()) {
            if (chunk.getWorldId().equals(worldId)) {
                result.add(chunk);
            }
        }
        return result;
    }

    /**
     * Returns all force-loaded chunks belonging to a region.
     *
     * @param region the region
     * @return the force loaded chunks
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionChunk> getForceLoadedChunks(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getForceLoadedChunks(region.getUniqueId());
    }

    /**
     * Returns all force-loaded chunks belonging to a region.
     *
     * @param regionId the region id
     * @return the force loaded chunks
     */
    public static List<RegionChunk> getForceLoadedChunks(long regionId) {
        List<RegionChunk> result = new ArrayList<>();
        for (RegionChunk chunk : getChunksOfRegion(regionId)) {
            if (chunk.isForceLoaded()) {
                result.add(chunk);
            }
        }
        return result;
    }

    /**
     * Returns whether a given chunk is already claimed by any region.
     *
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isChunkClaimed(@NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return findChunk(chunk) != null;
    }

    /**
     * Returns the region that owns a given chunk, or null if it is unclaimed.
     *
     * @param chunk the chunk
     * @return the region owns the chunk
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Region getRegionOwnsTheChunk(@NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        RegionChunk rc = findChunk(chunk);
        if (rc == null) return null;
        return RegionManager.findRegion(rc.getRegionId());
    }

    /**
     * Returns {@code true} if the region owns a given chunk, {@code false} otherwise.
     *
     * @param region the region
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isChunkClaimedByRegion(@NotNull Region region, @NotNull Chunk chunk) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        return isChunkClaimedByRegion(region.getUniqueId(), chunk);
    }

    /**
     * Returns {@code true} if the region owns a given chunk, {@code false} otherwise.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isChunkClaimedByRegion(long regionId, @NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        RegionChunk rc = findChunk(chunk);
        return rc != null && rc.getRegionId() == regionId;
    }

    /**
     * Returns true if the provided chunk is adjacent to any chunk owned by the same region.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasAdjacentOwnedChunk(long regionId, @NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        UUID worldId = chunk.getWorld().getUID();
        int x = chunk.getX();
        int z = chunk.getZ();

        int[][] dirs = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
        for (int[] dir : dirs) {
            RegionChunk neighbor = findChunk(worldId, dir[0], dir[1]);
            if (neighbor != null && neighbor.getRegionId() == regionId) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true if the chunk's world is on the exact list OR matches any configured glob-style pattern
     * (supports * and ?).
     *
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isChunkInDisabledWorld(@NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        String worldName = chunk.getWorld().getName();

        List<String> exact = Resources.<RegionsFile>get(ResourceType.Regions).getDisabledWorldsExact();
        if (exact.contains(worldName)) {
            return true;
        }

        List<String> patterns = Resources.<RegionsFile>get(ResourceType.Regions).getDisabledWorldsPattern();
        for (String pat : patterns) {
            if (!pat.contains("*") && !pat.contains("?")) {
                if (pat.equals(worldName)) return true;
                continue;
            }
            String regex = "\\Q" + pat.replace("*", "\\E.*\\Q")
                    .replace("?", "\\E.\\Q") + "\\E";
            if (worldName.matches(regex)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Retrieves the chunk with the exact ID, or null if none exists.
     *
     * @param id the id
     * @return the result
     */
    public static RegionChunk findChunk(long id) {
        return Homestead.CHUNK_CACHE.get(id);
    }

    /**
     * Finds a chunk by its world and coordinates.
     *
     * @param worldId the world id
     * @param x the x
     * @param z the z
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionChunk findChunk(@NotNull UUID worldId, int x, int z) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        return Homestead.POSITION_INDEXED_CHUNK_CACHE.get(new ChunkPositionKey(worldId, x, z));
    }

    /**
     * Finds a chunk by its Bukkit chunk.
     *
     * @param chunk the chunk
     * @return the result
     */
    public static RegionChunk findChunk(Chunk chunk) {
        if (chunk == null) return null;

        return findChunk(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    /**
     * Returns an immutable view of every loaded chunk.
     *
     * @return the all
     */
    public static List<RegionChunk> getAll() {
        return Homestead.CHUNK_CACHE.getAll();
    }

    /**
     * Calculates the centroid (average center) of all chunks in a region.
     *
     * @param region the region
     * @return the chunk centroid
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int[] getChunkCentroid(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getChunkCentroid(region.getUniqueId());
    }

    /**
     * Calculates the centroid (average center) of all chunks in a region.
     *
     * @param regionId the region id
     * @return the chunk centroid
     */
    public static int[] getChunkCentroid(long regionId) {
        List<RegionChunk> chunks = getChunksOfRegion(regionId);
        if (chunks.isEmpty()) return null;

        long sumX = 0, sumZ = 0;
        for (RegionChunk chunk : chunks) {
            sumX += chunk.getX();
            sumZ += chunk.getZ();
        }
        return new int[]{(int) (sumX / chunks.size()), (int) (sumZ / chunks.size())};
    }

    /**
     * Returns the bounding box of a region's chunks in chunk coordinates.
     *
     * @param region the region
     * @return the bounding chunks
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int[] getBoundingChunks(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getBoundingChunks(region.getUniqueId());
    }

    /**
     * Returns the bounding box of a region's chunks in chunk coordinates.
     *
     * @param regionId the region id
     * @return the bounding chunks
     */
    public static int[] getBoundingChunks(long regionId) {
        List<RegionChunk> chunks = getChunksOfRegion(regionId);
        if (chunks.isEmpty()) return null;

        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (RegionChunk chunk : chunks) {
            minX = Math.min(minX, chunk.getX());
            minZ = Math.min(minZ, chunk.getZ());
            maxX = Math.max(maxX, chunk.getX());
            maxZ = Math.max(maxZ, chunk.getZ());
        }
        return new int[]{minX, minZ, maxX, maxZ};
    }

    /**
     * Returns the total chunk area (width * depth) of a region's bounding box.
     *
     * @param region the region
     * @return the region chunk area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getRegionChunkArea(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRegionChunkArea(region.getUniqueId());
    }

    /**
     * Returns the total chunk area (width * depth) of a region's bounding box.
     *
     * @param regionId the region id
     * @return the region chunk area
     */
    public static int getRegionChunkArea(long regionId) {
        int[] bounds = getBoundingChunks(regionId);
        if (bounds == null) return 0;
        return (bounds[2] - bounds[0] + 1) * (bounds[3] - bounds[1] + 1);
    }

    /**
     * Checks if a chunk is on the border (edge) of a region.
     *
     * @param regionId the region id
     * @param chunk the chunk
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isChunkOnBorder(long regionId, @NotNull RegionChunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        int x = chunk.getX(), z = chunk.getZ();
        RegionChunk rc = findChunk(chunk.getWorldId(), x, z);
        if (rc == null || rc.getRegionId() != regionId) return false;

        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : dirs) {
            RegionChunk neighbor = findChunk(chunk.getWorldId(), x + dir[0], z + dir[1]);
            if (neighbor == null || neighbor.getRegionId() != regionId) return true;
        }
        return false;
    }

    /**
     * Returns all chunks on the border of a region.
     *
     * @param region the region
     * @return the border chunks
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionChunk> getBorderChunks(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getBorderChunks(region.getUniqueId());
    }

    /**
     * Returns all chunks on the border of a region.
     *
     * @param regionId the region id
     * @return the border chunks
     */
    public static List<RegionChunk> getBorderChunks(long regionId) {
        List<RegionChunk> border = new ArrayList<>();
        for (RegionChunk chunk : getChunksOfRegion(regionId)) {
            if (isChunkOnBorder(regionId, chunk)) {
                border.add(chunk);
            }
        }
        return border;
    }

    /**
     * Returns all unique regions that are adjacent (share a chunk border) to the given region.
     *
     * @param region the region
     * @return the neighbors of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getNeighborsOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getNeighborsOfRegion(region.getUniqueId());
    }

    /**
     * Returns all unique regions that are adjacent (share a chunk border) to the given region.
     *
     * @param regionId the region id
     * @return the neighbors of region
     */
    public static List<Region> getNeighborsOfRegion(long regionId) {
        Set<Long> neighborIds = new HashSet<>();
        List<RegionChunk> chunks = getChunksOfRegion(regionId);

        for (RegionChunk chunk : chunks) {
            World world = chunk.getWorld();
            if (world == null) continue;

            int x = chunk.getX(), z = chunk.getZ();
            int[][] dirs = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};

            for (int[] dir : dirs) {
                RegionChunk neighbor = findChunk(world.getUID(), dir[0], dir[1]);
                if (neighbor != null && neighbor.getRegionId() != regionId) {
                    neighborIds.add(neighbor.getRegionId());
                }
            }
        }

        List<Region> neighbors = new ArrayList<>();
        for (Long id : neighborIds) {
            Region r = RegionManager.findRegion(id);
            if (r != null) neighbors.add(r);
        }
        return neighbors;
    }

    /**
     * Determines whether removing the specified chunk would split the region into multiple disconnected
     * areas.
     *
     * @param regionId the region id
     * @param chunkToRemove the chunk to remove
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean wouldSplitRegion(long regionId, @NotNull Chunk chunkToRemove) {
        if (chunkToRemove == null) {
            throw new IllegalArgumentException("Parameter 'chunkToRemove' must not be null.");
        }

        List<RegionChunk> chunks = getChunksOfRegion(regionId);
        if (chunks.isEmpty()) return false;

        UUID removeWorldId = chunkToRemove.getWorld().getUID();
        int rx = chunkToRemove.getX(), rz = chunkToRemove.getZ();

        List<RegionChunk> remaining = new ArrayList<>(chunks);
        remaining.removeIf(c -> c.getWorldId().equals(removeWorldId) && c.getX() == rx && c.getZ() == rz);
        if (remaining.isEmpty()) return false;

        Set<Long> globalVisited = new HashSet<>();
        Map<UUID, List<RegionChunk>> byWorld = remaining.stream()
                .collect(Collectors.groupingBy(RegionChunk::getWorldId));

        for (Map.Entry<UUID, List<RegionChunk>> entry : byWorld.entrySet()) {
            List<RegionChunk> worldChunks = entry.getValue();
            Set<Long> worldVisited = new HashSet<>();
            Queue<RegionChunk> queue = new LinkedList<>();

            queue.add(worldChunks.getFirst());
            worldVisited.add(worldChunks.getFirst().getUniqueId());

            while (!queue.isEmpty()) {
                RegionChunk current = queue.poll();
                int cx = current.getX(), cz = current.getZ();
                int[][] dirs = {{cx + 1, cz}, {cx - 1, cz}, {cx, cz + 1}, {cx, cz - 1}};

                for (int[] dir : dirs) {
                    RegionChunk neighbor = findChunk(entry.getKey(), dir[0], dir[1]);
                    if (neighbor == null || neighbor.getRegionId() != regionId) continue;
                    if (neighbor.getX() == rx && neighbor.getZ() == rz) continue;
                    if (worldVisited.add(neighbor.getUniqueId())) {
                        queue.add(neighbor);
                    }
                }
            }

            globalVisited.addAll(worldVisited);
            if (worldVisited.size() != worldChunks.size()) return true;
        }

        return globalVisited.size() != remaining.size();
    }

    /**
     * Checks if a region is completely surrounded by other regions (no unclaimed neighbors).
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isRegionSurrounded(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return isRegionSurrounded(region.getUniqueId());
    }

    /**
     * Checks if a region is completely surrounded by other regions (no unclaimed neighbors).
     *
     * @param regionId the region id
     * @return the result
     */
    public static boolean isRegionSurrounded(long regionId) {
        for (RegionChunk borderChunk : getBorderChunks(regionId)) {
            World world = borderChunk.getWorld();
            if (world == null) continue;

            int x = borderChunk.getX(), z = borderChunk.getZ();
            int[][] dirs = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};

            for (int[] dir : dirs) {
                RegionChunk neighbor = findChunk(world.getUID(), dir[0], dir[1]);
                if (neighbor == null || neighbor.getRegionId() == regionId) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Transfers a chunk from one region to another.
     *
     * @param chunk the chunk
     * @param fromRegionId the from region id
     * @param toRegionId the to region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean transferChunk(@NotNull Chunk chunk, long fromRegionId, long toRegionId) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        RegionChunk rc = findChunk(chunk);
        if (rc == null || rc.getRegionId() != fromRegionId) return false;
        if (RegionManager.findRegion(toRegionId) == null) return false;
        rc.setRegionId(toRegionId);
        return rc.getRegionId() == toRegionId;
    }

    /**
     * Merges all chunks from one region into another.
     *
     * @param fromRegionId the from region id
     * @param toRegionId the to region id
     * @return the result
     */
    public static int mergeRegions(long fromRegionId, long toRegionId) {
        if (RegionManager.findRegion(fromRegionId) == null || RegionManager.findRegion(toRegionId) == null) {
            return 0;
        }

        List<RegionChunk> toTransfer = new ArrayList<>(getChunksOfRegion(fromRegionId));

        toTransfer.removeIf(chunk -> {
            chunk.setRegionId(toRegionId);
            return chunk.getRegionId() != toRegionId;
        });

        return toTransfer.size();
    }

    /**
     * Calculates the Manhattan distance from a chunk to the nearest chunk owned by a region.
     *
     * @param chunk the chunk
     * @param region the region
     * @return the chunk distance to region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getChunkDistanceToRegion(@NotNull Chunk chunk, @NotNull Region region) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getChunkDistanceToRegion(chunk, region.getUniqueId());
    }

    /**
     * Calculates the Manhattan distance from a chunk to the nearest chunk owned by a region.
     *
     * @param chunk the chunk
     * @param regionId the region id
     * @return the chunk distance to region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getChunkDistanceToRegion(@NotNull Chunk chunk, long regionId) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        List<RegionChunk> regionChunks = getChunksOfRegion(regionId);
        if (regionChunks.isEmpty()) return -1;

        int minDist = Integer.MAX_VALUE;
        for (RegionChunk rc : regionChunks) {
            if (!rc.getWorldId().equals(chunk.getWorld().getUID())) continue;
            int dist = Math.abs(rc.getX() - chunk.getX()) + Math.abs(rc.getZ() - chunk.getZ());
            minDist = Math.min(minDist, dist);
        }
        return minDist == Integer.MAX_VALUE ? -1 : minDist;
    }

    /**
     * Returns the total number of claimed chunks across all regions.
     *
     * @return the total claimed chunks
     */
    public static int getTotalClaimedChunks() {
        return getAll().size();
    }

    /**
     * Returns the percentage of a world's chunks that are claimed.
     *
     * @param world the world
     * @return the claimed percentage
     * @throws IllegalArgumentException if a parameter is null
     */
    public static double getClaimedPercentage(@NotNull World world) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        int claimed = getChunksInWorld(world).size();
        WorldBorder border = world.getWorldBorder();
        double size = border.getSize();
        if (size <= 0) return 0.0;
        long total = (long) ((size / 16.0) * (size / 16.0));
        return total == 0 ? 0.0 : (claimed * 100.0 / total);
    }

    /**
     * Finds a nearby unclaimed chunk around the player's current chunk within a radius up to 30.
     * Nothing is loaded; returns a place in an unclaimed chunk, or {@code null}.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Location findNearbyUnclaimedPlace(@NotNull Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        World world = player.getWorld();
        UUID worldId = world.getUID();
        Location start = player.getLocation();
        int sx = start.getBlockX() >> 4, sz = start.getBlockZ() >> 4;

        for (int radius = 1; radius <= 30; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    int cx = sx + x, cz = sz + z;
                    if (findChunk(worldId, cx, cz) != null) continue;
                    return new Location(world, cx * 16 + 8, start.getY(), cz * 16 + 8);
                }
            }
        }
        return null;
    }

    /**
     * Returns true if the player has any neighboring claimed chunks that belong to another region.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasNeighbor(@NotNull Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        Chunk chunk = player.getLocation().getChunk();
        UUID worldId = chunk.getWorld().getUID();
        int x = chunk.getX();
        int z = chunk.getZ();

        int[][] dirs = {{x, z - 1}, {x, z + 1}, {x - 1, z}, {x + 1, z}};
        for (int[] dir : dirs) {
            RegionChunk rc = findChunk(worldId, dir[0], dir[1]);
            if (rc != null) {
                Region r = RegionManager.findRegion(rc.getRegionId());
                if (r != null && !r.isOwner(player)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns the chunk object for the given world and chunk coordinates.
     *
     * @param world the world
     * @param x the x
     * @param z the z
     * @return the from location
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Chunk getFromLocation(@NotNull World world, int x, int z) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        Location location = new Location(world, x * 16 + 8, 64, z * 16 + 8);
        return location.getChunk();
    }

    /**
     * Re-registers force-loaded chunks after a server restart.
     */
    public static void reregisterForceLoadedChunks() {
        for (RegionChunk chunk : getAll()) {
            if (chunk.isForceLoaded()) {
                World world = Bukkit.getWorld(chunk.getWorldId());
                if (world != null) {
                    PersistentChunkTicket.addPersistent(Homestead.getInstance(), world, chunk.getX(), chunk.getZ());
                }
            }
        }
    }

    /**
     * Deletes the rows of every chunk of a region.
     *
     * @param regionId the region ID
     */
    static void deleteChunksOfRegion(long regionId) {
        synchronized (Homestead.CHUNK_CACHE) {
            for (RegionChunk chunk : getAll()) {
                if (chunk.getRegionId() == regionId) {
                    deleteChunk(chunk);
                }
            }
        }
    }

    /**
     * Removes a random chunk from the region.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeRandomChunk(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        removeRandomChunk(region.getUniqueId());
    }

    /**
     * Removes a random chunk from the region.
     *
     * @param regionId the region id
     */
    public static void removeRandomChunk(long regionId) {
        List<RegionChunk> chunks = getChunksOfRegion(regionId);
        if (chunks.isEmpty()) return;

        int index = RANDOM.nextInt(chunks.size());
        Region region = RegionManager.findRegion(regionId);

        if (region != null) {
            forceUnclaimChunk(region, chunks.get(index));
        }
    }

    /**
     * Cleans up force loaded chunks that are not claimed by any region.
     *
     * @return the result
     */
    public static int cleanupOrphanedForceLoadedChunks() {
        int count = 0;
        for (Chunk chunk : PersistentChunkTicket.getAllForceLoadedChunks()) {
            if (!isChunkClaimed(chunk)) {
                PersistentChunkTicket.removePersistent(Homestead.getInstance(), chunk);
                count++;
            }
        }
        return count;
    }

    /**
     * Removes all claimed chunks whose region no longer exists. A world that is not loaded now may be loaded
     * later: its chunks stay.
     *
     * @return the result
     */
    public static int cleanupInvalidChunks() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionChunk chunk : getAll()) {
            if (chunk.getRegion() == null) {
                World world = chunk.getWorld();
                if (world != null) {
                    PersistentChunkTicket.removePersistent(Homestead.getInstance(), world, chunk.getX(), chunk.getZ());
                }
                toRemove.add(chunk.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteChunk(id);
        }
        return toRemove.size();
    }

    /* Reasons why a chunk claim can fail. */
    public enum Error {
        REGION_NOT_FOUND,
        CHUNK_NOT_FOUND,
        CHUNK_IN_DISABLED_WORLD,
        CHUNK_NOT_ADJACENT_TO_REGION,
        CHUNK_WOULD_SPLIT_REGION,
        CHUNK_ALREADY_CLAIMED;

        /**
         * Returns the sentence of the language file for a claim that ended with this error.
         *
         * @param single whether one chunk was to be claimed
         * @return the claim message
         */
        public String getClaimMessage(boolean single) {
            return switch (this) {
                case CHUNK_IN_DISABLED_WORLD -> single ? "commands.claim.14" : "commands.claim.1";
                case CHUNK_ALREADY_CLAIMED -> single ? "commands.claim.16" : "commands.claim.3";
                case CHUNK_NOT_ADJACENT_TO_REGION -> "commands.claim.10";
                default -> "commands.claim.9";
            };
        }
    }
}
