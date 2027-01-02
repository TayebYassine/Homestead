package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.cache.ChunkPositionKey;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.integrations.FastAsyncWorldEditAPI;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.chunk.PersistentChunkTicket;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/**
 * Manages chunk claims and the caches that index them by land and position.
 */
public final class ChunkManager {
    private static final Random RANDOM = new Random();

    private ChunkManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new chunk entry for a land, unless the chunk is claimed or the land is gone. One position never has
     * two entries, whichever threads claim it.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @throws ChunkException If the land does not exist or the chunk is already claimed.
     */
    private static void createChunk(long landId, org.bukkit.Chunk chunk) {
        synchronized (Homestead.CHUNK_CACHE) {
            final Land land = LandManager.findLand(landId);

            // A closed bank: it is being deleted.
            if (land == null || land.isBankClosed()) {
                throw new ChunkException(ChunkException.Reason.LAND_NOT_FOUND);
            }

            if (isChunkClaimed(chunk)) {
                throw new ChunkException(ChunkException.Reason.CHUNK_ALREADY_CLAIMED);
            }

            final Chunk landChunk = new Chunk(
                    Homestead.getSnowflake().nextId(),
                    landId,
                    chunk.getWorld().getUID(),
                    chunk.getX(),
                    chunk.getZ(),
                    System.currentTimeMillis(),
                    false
            );
            Homestead.CHUNK_CACHE.putOrUpdate(landChunk);
            Homestead.LAND_INDEXED_CHUNK_CACHE.add(landChunk);
            Homestead.POSITION_INDEXED_CHUNK_CACHE.add(landChunk);
        }
    }

    /**
     * Claims a chunk after checking the world, adjacency, and ownership rules.
     *
     * @param land Target land.
     * @param chunk Target chunk.
     * @throws ChunkException If the chunk cannot be claimed.
     */
    public static void claimChunk(@NotNull Land land, @NotNull org.bukkit.Chunk chunk) {
        claimChunk(land.getUniqueId(), chunk);
    }

    /**
     * Claims a chunk after checking the world, adjacency, and ownership rules.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @throws ChunkException If the chunk cannot be claimed.
     */
    public static void claimChunk(long landId, @NotNull org.bukkit.Chunk chunk) {
        final Land land = LandManager.findLand(landId);

        if (land == null) {
            throw new ChunkException(ChunkException.Reason.LAND_NOT_FOUND);
        }

        if (isChunkInDisabledWorld(chunk)) {
            throw new ChunkException(ChunkException.Reason.CHUNK_IN_DISABLED_WORLD);
        }

        if (Resources.<LandsFile>get(ResourceType.Lands).isAdjacentChunksRuleEnabled()
                && !getChunksOfLand(landId).isEmpty()
                && !hasAdjacentOwnedChunk(landId, chunk)) {
            throw new ChunkException(ChunkException.Reason.CHUNK_NOT_ADJACENT_TO_LAND);
        }

        createChunk(landId, chunk);
    }

    /**
     * Unclaims a chunk after protection and split checks.
     *
     * @param land Target land.
     * @param chunk Target chunk.
     * @throws ChunkException If the chunk cannot be unclaimed.
     */
    public static void unclaimChunk(@NotNull Land land, @NotNull org.bukkit.Chunk chunk) {
        unclaimChunk(land.getUniqueId(), chunk);
    }

    /**
     * Unclaims a chunk after protection and split checks.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @throws ChunkException If the chunk cannot be unclaimed.
     */
    public static void unclaimChunk(long landId, @NotNull org.bukkit.Chunk chunk) {
        unclaimChunkInternal(landId, chunk, false);
    }

    /**
     * Unclaims a chunk, bypassing split protection and ownership checks.
     *
     * @param land Target land.
     * @param chunk Target chunk.
     * @throws ChunkException If the chunk cannot be unclaimed.
     */
    public static void forceUnclaimChunk(@NotNull Land land, @NotNull org.bukkit.Chunk chunk) {
        unclaimChunkInternal(land.getUniqueId(), chunk, true);
    }

    /**
     * Unclaims a chunk, bypassing split protection and ownership checks.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @throws ChunkException If the chunk cannot be unclaimed.
     */
    public static void forceUnclaimChunk(long landId, @NotNull org.bukkit.Chunk chunk) {
        unclaimChunkInternal(landId, chunk, true);
    }

    /* Unclaims a chunk without extra checks. */
    private static void unclaimChunkInternal(long landId, org.bukkit.Chunk chunk, boolean force) {
        final Land land = LandManager.findLand(landId);

        if (land == null) {
            throw new ChunkException(ChunkException.Reason.LAND_NOT_FOUND);
        }

        if (Resources.<LandsFile>get(ResourceType.Lands).isAdjacentChunksRuleEnabled()
                && !force && wouldSplitLand(landId, chunk)) {
            throw new ChunkException(ChunkException.Reason.CHUNK_WOULD_SPLIT_LAND);
        }

        if (!undoClaim(landId, chunk)) {
            throw new ChunkException(ChunkException.Reason.CHUNK_NOT_FOUND);
        }

        releaseChunk(land, chunk.getWorld(), chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    /**
     * Deletes the claim of a chunk and nothing else: what stands in it stays as it is.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @return {@code false} if the land has no claim on the chunk, or another thread deleted it.
     */
    public static boolean undoClaim(long landId, @NotNull org.bukkit.Chunk chunk) {
        final Chunk row = findChunk(chunk);

        return row != null && undoClaim(landId, row);
    }

    /* Undoes a chunk claim. */
    private static boolean undoClaim(long landId, Chunk row) {
        synchronized (Homestead.CHUNK_CACHE) {
            return row.getLandId() == landId && deleteChunk(row);
        }
    }

    /**
     * Unclaims a chunk of a land by its row, also while its world is not loaded.
     *
     * @param land Target land.
     * @param row Chunk to unclaim.
     */
    static void forceUnclaimChunk(Land land, Chunk row) {
        if (undoClaim(land.getUniqueId(), row)) {
            releaseChunk(land, row.getWorld(), row.getWorldId(), row.getX(), row.getZ());
        }
    }

    /**
     * Ends what depends on the claim of a chunk. Loads no chunk.
     *
     * @param land Target land.
     * @param world World, or {@code null} if it is not loaded.
     * @param worldId UUID of the world.
     * @param x X position of the chunk.
     * @param z Z position of the chunk.
     */
    private static void releaseChunk(Land land, World world, UUID worldId, int x, int z) {
        if (world != null) {
            onServerThread(world, x, z, () -> {
                // Unless somebody claimed it again.
                if (findChunk(worldId, x, z) == null) {
                    PersistentChunkTicket.removePersistent(Homestead.getInstance(), world, x, z);
                }
            });
        }

        for (SubsetArea subsetArea : SubsetAreaManager.getSubsetAreasOfLand(land.getUniqueId())) {
            if (subsetArea.getWorldId().equals(worldId)
                    && subsetArea.getMinX() >> 4 <= x && x <= subsetArea.getMaxX() >> 4
                    && subsetArea.getMinZ() >> 4 <= z && z <= subsetArea.getMaxZ() >> 4) {
                SubsetAreaManager.deleteSubsetArea(subsetArea.getUniqueId());
            }
        }

        final ConfigFile config = Resources.<ConfigFile>get(ResourceType.Config);

        if (world != null && !Homestead.isFolia()
                && config.regenerateChunksWithFAWE()
                && config.getChunkRegenerationWorlds().contains(world.getName())) {
            onServerThread(world, x, z, () -> {
                if (findChunk(worldId, x, z) != null) {
                    return;
                }

                final int maxRegenerations = config.getChunkRegenerationMaxPerWorld();
                final int regenerations = FastAsyncWorldEditAPI.getRegenerationCount(world);

                if (maxRegenerations <= 0 || regenerations >= maxRegenerations) {
                    return;
                }

                FastAsyncWorldEditAPI.setRegenerationCount(world, regenerations + 1);

                Homestead.getInstance().runAsyncTask(() -> {
                    if (findChunk(worldId, x, z) == null) {
                        FastAsyncWorldEditAPI.regenerateChunk(world, x, z);
                    }
                });
            });
        }

        final SeLocation location = land.getStoredLocation();

        if (location != null && worldId.equals(location.getWorldId())
                && (int) Math.floor(location.getX()) >> 4 == x && (int) Math.floor(location.getZ()) >> 4 == z) {
            land.resetLocation();
        }
    }

    /**
     * Runs a task on the thread of the chunk, now if it is this one.
     *
     * @param world Target world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @param task Task to run.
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
     * @param chunk Target chunk.
     * @return Whether the deletion succeeded.
     */
    private static boolean deleteChunk(Chunk chunk) {
        return deleteChunk(chunk.getUniqueId());
    }

    /**
     * Permanently deletes a chunk.
     * Returns {@code false} if it was gone already.
     *
     * @param id ID of the chunk.
     * @return Whether the deletion succeeded.
     */
    private static boolean deleteChunk(long id) {
        synchronized (Homestead.CHUNK_CACHE) {
            final Chunk r = Homestead.CHUNK_CACHE.remove(id);
            if (r != null) {
                Homestead.LAND_INDEXED_CHUNK_CACHE.remove(r);
                Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(r);
            }

            return r != null;
        }
    }

    /**
     * Returns all chunks belonging to a land.
     *
     * @param land Target land.
     * @return All chunks belonging to a land.
     */
    public static List<Chunk> getChunksOfLand(@NotNull Land land) {
        return getChunksOfLand(land.getUniqueId());
    }

    /**
     * Returns all chunks belonging to a land.
     *
     * @param landId ID of the land.
     * @return All chunks belonging to a land.
     */
    public static List<Chunk> getChunksOfLand(long landId) {
        return Homestead.LAND_INDEXED_CHUNK_CACHE.get(landId);
    }

    /**
     * Returns the number of chunks in the server.
     *
     * @return Number of chunks in the server.
     */
    public static int getChunkCount() {
        return getAll().size();
    }

    /**
     * Returns the number of chunks owned by a land.
     *
     * @param land Target land.
     * @return Number of chunks owned by a land.
     */
    public static int getChunkCount(@NotNull Land land) {
        return getChunkCount(land.getUniqueId());
    }

    /**
     * Returns the number of chunks owned by a land.
     *
     * @param landId ID of the land.
     * @return Number of chunks owned by a land.
     */
    public static int getChunkCount(long landId) {
        return getChunksOfLand(landId).size();
    }

    /**
     * Returns all claimed chunks in a specific world.
     *
     * @param world Target world.
     * @return All claimed chunks in a specific world.
     */
    public static List<Chunk> getChunksInWorld(@NotNull World world) {
        return getChunksInWorld(world.getUID());
    }

    /**
     * Returns all claimed chunks in a specific world.
     *
     * @param worldId UUID of the world.
     * @return All claimed chunks in a specific world.
     */
    public static List<Chunk> getChunksInWorld(@NotNull UUID worldId) {
        final List<Chunk> result = new ArrayList<>();
        for (Chunk chunk : getAll()) {
            if (chunk.getWorldId().equals(worldId)) {
                result.add(chunk);
            }
        }
        return result;
    }

    /**
     * Returns all force-loaded chunks belonging to a land.
     *
     * @param land Target land.
     * @return All force-loaded chunks belonging to a land.
     */
    public static List<Chunk> getForceLoadedChunks(@NotNull Land land) {
        return getForceLoadedChunks(land.getUniqueId());
    }


    /**
     * Returns all force-loaded chunks belonging to a land.
     *
     * @param landId ID of the land.
     * @return All force-loaded chunks belonging to a land.
     */
    public static List<Chunk> getForceLoadedChunks(long landId) {
        final List<Chunk> result = new ArrayList<>();
        for (Chunk chunk : getChunksOfLand(landId)) {
            if (chunk.isForceLoaded()) {
                result.add(chunk);
            }
        }
        return result;
    }

    /**
     * Returns whether a given chunk is already claimed by any land.
     *
     * @param chunk Target chunk.
     * @return Whether a given chunk is already claimed by any land.
     */
    public static boolean isChunkClaimed(@NotNull org.bukkit.Chunk chunk) {
        return findChunk(chunk) != null;
    }

    /**
     * Returns the land that owns a given chunk, or null if it is unclaimed.
     *
     * @param chunk Target chunk.
     * @return Land that owns a given chunk, or null if it is unclaimed.
     */
    @Nullable
    public static Land getLandOwnsTheChunk(@NotNull org.bukkit.Chunk chunk) {
        final Chunk rc = findChunk(chunk);
        if (rc == null) return null;
        return LandManager.findLand(rc.getLandId());
    }

    /**
     * Returns {@code true} if the land owns a given chunk, {@code false} otherwise.
     *
     * @param land Target land.
     * @param chunk Target chunk.
     * @return {@code true} if the land owns a given chunk, {@code false} otherwise.
     */
    public static boolean isChunkClaimedByLand(@NotNull Land land, @NotNull org.bukkit.Chunk chunk) {
        return isChunkClaimedByLand(land.getUniqueId(), chunk);
    }

    /**
     * Returns {@code true} if the land owns a given chunk, {@code false} otherwise.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @return {@code true} if the land owns a given chunk, {@code false} otherwise.
     */
    public static boolean isChunkClaimedByLand(long landId, @NotNull org.bukkit.Chunk chunk) {
        final Chunk rc = findChunk(chunk);
        return rc != null && rc.getLandId() == landId;
    }

    /**
     * Returns true if the provided chunk is adjacent to any chunk owned by the same land.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @return {@code true} if the provided chunk is adjacent to any chunk owned by the same land.
     */
    public static boolean hasAdjacentOwnedChunk(long landId, @NotNull org.bukkit.Chunk chunk) {
        final UUID worldId = chunk.getWorld().getUID();
        final int x = chunk.getX();
        final int z = chunk.getZ();

        final int[][] dirs = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
        for (int[] dir : dirs) {
            final Chunk neighbor = findChunk(worldId, dir[0], dir[1]);
            if (neighbor != null && neighbor.getLandId() == landId) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true if the chunk's world is blocked by the per-world toggle.
     * <p>
     * In {@code disallow} mode, a listed world is blocked. In {@code allow} mode, a world that is not listed is blocked.
     * Each entry is an exact world name or a pattern using * and ?.
     *
     * @param chunk Target chunk.
     * @return {@code true} if claiming is blocked in the chunk's world.
     */
    public static boolean isChunkInDisabledWorld(@NotNull org.bukkit.Chunk chunk) {
        final String worldName = chunk.getWorld().getName();

        final LandsFile landsFile = Resources.<LandsFile>get(ResourceType.Lands);
        final boolean allowMode = landsFile.isPerWorldToggleAllowMode();
        boolean listed = false;

        for (String entry : landsFile.getPerWorldToggleWorlds()) {
            if (matchesWorld(entry, worldName)) {
                listed = true;
                break;
            }
        }

        return allowMode != listed;
    }

    /* Checks if a world name matches an exact name or a pattern with * and ?. */
    private static boolean matchesWorld(String entry, String worldName) {
        if (!entry.contains("*") && !entry.contains("?")) {
            return entry.equals(worldName);
        }

        final String regex = "\\Q" + entry.replace("*", "\\E.*\\Q")
                .replace("?", "\\E.\\Q") + "\\E";

        return worldName.matches(regex);
    }

    /**
     * Retrieves the chunk with the exact ID, or null if none exists.
     *
     * @param id ID of the chunk.
     * @return Chunk with the exact ID, or null if none exists.
     */
    @Nullable
    public static Chunk findChunk(long id) {
        return Homestead.CHUNK_CACHE.get(id);
    }

    /**
     * Finds a chunk by its world and coordinates.
     *
     * @param worldId UUID of the world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Chunk by its world and coordinates, or {@code null} if none exists.
     */
    @Nullable
    public static Chunk findChunk(@NotNull UUID worldId, int x, int z) {
        return Homestead.POSITION_INDEXED_CHUNK_CACHE.get(new ChunkPositionKey(worldId, x, z));
    }

    /**
     * Finds a chunk by its Bukkit chunk.
     *
     * @param chunk Target chunk.
     * @return Chunk by its Bukkit chunk, or {@code null} if none exists.
     */
    @Nullable
    public static Chunk findChunk(org.bukkit.Chunk chunk) {
        if (chunk == null) return null;

        return findChunk(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    /**
     * Returns an immutable view of every loaded chunk.
     *
     * @return Immutable view of every loaded chunk.
     */
    public static List<Chunk> getAll() {
        return Homestead.CHUNK_CACHE.getAll();
    }

    /**
     * Calculates the centroid (average center) of all chunks in a land.
     *
     * @param land Target land.
     * @return Chunk centroid.
     */
    public static int[] getChunkCentroid(@NotNull Land land) {
        return getChunkCentroid(land.getUniqueId());
    }

    /**
     * Calculates the centroid (average center) of all chunks in a land.
     *
     * @param landId ID of the land.
     * @return Chunk centroid.
     */
    @Nullable
    public static int[] getChunkCentroid(long landId) {
        final List<Chunk> chunks = getChunksOfLand(landId);
        if (chunks.isEmpty()) return null;

        long sumX = 0, sumZ = 0;
        for (Chunk chunk : chunks) {
            sumX += chunk.getX();
            sumZ += chunk.getZ();
        }
        return new int[]{(int) (sumX / chunks.size()), (int) (sumZ / chunks.size())};
    }

    /**
     * Returns the bounding box of a land's chunks in chunk coordinates.
     *
     * @param land Target land.
     * @return Bounding box of a land's chunks in chunk coordinates.
     */
    public static int[] getBoundingChunks(@NotNull Land land) {
        return getBoundingChunks(land.getUniqueId());
    }

    /**
     * Returns the bounding box of a land's chunks in chunk coordinates.
     *
     * @param landId ID of the land.
     * @return Bounding box of a land's chunks in chunk coordinates.
     */
    @Nullable
    public static int[] getBoundingChunks(long landId) {
        final List<Chunk> chunks = getChunksOfLand(landId);
        if (chunks.isEmpty()) return null;

        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (Chunk chunk : chunks) {
            minX = Math.min(minX, chunk.getX());
            minZ = Math.min(minZ, chunk.getZ());
            maxX = Math.max(maxX, chunk.getX());
            maxZ = Math.max(maxZ, chunk.getZ());
        }
        return new int[]{minX, minZ, maxX, maxZ};
    }

    /**
     * Returns the total chunk area (width * depth) of a land's bounding box.
     *
     * @param land Target land.
     * @return Total chunk area (width * depth) of a land's bounding box.
     */
    public static int getLandChunkArea(@NotNull Land land) {
        return getLandChunkArea(land.getUniqueId());
    }

    /**
     * Returns the total chunk area (width * depth) of a land's bounding box.
     *
     * @param landId ID of the land.
     * @return Total chunk area (width * depth) of a land's bounding box.
     */
    public static int getLandChunkArea(long landId) {
        final int[] bounds = getBoundingChunks(landId);
        if (bounds == null) return 0;
        return (bounds[2] - bounds[0] + 1) * (bounds[3] - bounds[1] + 1);
    }

    /**
     * Checks if a chunk is on the border (edge) of a land.
     *
     * @param landId ID of the land.
     * @param chunk Target chunk.
     * @return Whether a chunk is on the border (edge) of a land.
     */
    public static boolean isChunkOnBorder(long landId, @NotNull Chunk chunk) {
        final int x = chunk.getX(), z = chunk.getZ();
        final Chunk rc = findChunk(chunk.getWorldId(), x, z);
        if (rc == null || rc.getLandId() != landId) return false;

        final int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : dirs) {
            final Chunk neighbor = findChunk(chunk.getWorldId(), x + dir[0], z + dir[1]);
            if (neighbor == null || neighbor.getLandId() != landId) return true;
        }
        return false;
    }

    /**
     * Returns all chunks on the border of a land.
     *
     * @param land Target land.
     * @return All chunks on the border of a land.
     */
    public static List<Chunk> getBorderChunks(@NotNull Land land) {
        return getBorderChunks(land.getUniqueId());
    }

    /**
     * Returns all chunks on the border of a land.
     *
     * @param landId ID of the land.
     * @return All chunks on the border of a land.
     */
    public static List<Chunk> getBorderChunks(long landId) {
        final List<Chunk> border = new ArrayList<>();
        for (Chunk chunk : getChunksOfLand(landId)) {
            if (isChunkOnBorder(landId, chunk)) {
                border.add(chunk);
            }
        }
        return border;
    }

    /**
     * Returns all unique lands that are adjacent (share a chunk border) to the given land.
     *
     * @param land Target land.
     * @return All unique lands that are adjacent (share a chunk border) to the given land.
     */
    public static List<Land> getNeighborsOfLand(@NotNull Land land) {
        return getNeighborsOfLand(land.getUniqueId());
    }

    /**
     * Returns all unique lands that are adjacent (share a chunk border) to the given land.
     *
     * @param landId ID of the land.
     * @return All unique lands that are adjacent (share a chunk border) to the given land.
     */
    public static List<Land> getNeighborsOfLand(long landId) {
        final Set<Long> neighborIds = new HashSet<>();
        final List<Chunk> chunks = getChunksOfLand(landId);

        for (Chunk chunk : chunks) {
            final World world = chunk.getWorld();
            if (world == null) continue;

            final int x = chunk.getX(), z = chunk.getZ();
            final int[][] dirs = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};

            for (int[] dir : dirs) {
                final Chunk neighbor = findChunk(world.getUID(), dir[0], dir[1]);
                if (neighbor != null && neighbor.getLandId() != landId) {
                    neighborIds.add(neighbor.getLandId());
                }
            }
        }

        final List<Land> neighbors = new ArrayList<>();
        for (Long id : neighborIds) {
            final Land r = LandManager.findLand(id);
            if (r != null) neighbors.add(r);
        }
        return neighbors;
    }

    /**
     * Determines whether removing the specified chunk would split the land into multiple disconnected
     * areas.
     *
     * @param landId ID of the land.
     * @param chunkToRemove Chunk to remove.
     * @return Whether removing the specified chunk would split the land into multiple disconnected areas.
     */
    public static boolean wouldSplitLand(long landId, @NotNull org.bukkit.Chunk chunkToRemove) {
        final List<Chunk> chunks = getChunksOfLand(landId);
        if (chunks.isEmpty()) return false;

        final UUID removeWorldId = chunkToRemove.getWorld().getUID();
        final int rx = chunkToRemove.getX(), rz = chunkToRemove.getZ();

        final List<Chunk> remaining = new ArrayList<>(chunks);
        remaining.removeIf(c -> c.getWorldId().equals(removeWorldId) && c.getX() == rx && c.getZ() == rz);
        if (remaining.isEmpty()) return false;

        final Set<Long> globalVisited = new HashSet<>();
        final Map<UUID, List<Chunk>> byWorld = remaining.stream()
                .collect(Collectors.groupingBy(Chunk::getWorldId));

        for (Map.Entry<UUID, List<Chunk>> entry : byWorld.entrySet()) {
            final List<Chunk> worldChunks = entry.getValue();
            final Set<Long> worldVisited = new HashSet<>();
            final Queue<Chunk> queue = new LinkedList<>();

            queue.add(worldChunks.getFirst());
            worldVisited.add(worldChunks.getFirst().getUniqueId());

            while (!queue.isEmpty()) {
                final Chunk current = queue.poll();
                final int cx = current.getX(), cz = current.getZ();
                final int[][] dirs = {{cx + 1, cz}, {cx - 1, cz}, {cx, cz + 1}, {cx, cz - 1}};

                for (int[] dir : dirs) {
                    final Chunk neighbor = findChunk(entry.getKey(), dir[0], dir[1]);
                    if (neighbor == null || neighbor.getLandId() != landId) continue;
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
     * Checks if a land is completely surrounded by other lands (no unclaimed neighbors).
     *
     * @param land Target land.
     * @return Whether a land is completely surrounded by other lands (no unclaimed neighbors).
     */
    public static boolean isLandSurrounded(@NotNull Land land) {
        return isLandSurrounded(land.getUniqueId());
    }

    /**
     * Checks if a land is completely surrounded by other lands (no unclaimed neighbors).
     *
     * @param landId ID of the land.
     * @return Whether a land is completely surrounded by other lands (no unclaimed neighbors).
     */
    public static boolean isLandSurrounded(long landId) {
        for (Chunk borderChunk : getBorderChunks(landId)) {
            final World world = borderChunk.getWorld();
            if (world == null) continue;

            final int x = borderChunk.getX(), z = borderChunk.getZ();
            final int[][] dirs = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};

            for (int[] dir : dirs) {
                final Chunk neighbor = findChunk(world.getUID(), dir[0], dir[1]);
                if (neighbor == null || neighbor.getLandId() == landId) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Transfers a chunk from one land to another.
     *
     * @param chunk Target chunk.
     * @param fromLandId ID of the source land.
     * @param toLandId ID of the target land.
     * @return Whether the chunk was transferred.
     */
    public static boolean transferChunk(@NotNull org.bukkit.Chunk chunk, long fromLandId, long toLandId) {
        final Chunk rc = findChunk(chunk);
        if (rc == null || rc.getLandId() != fromLandId) return false;
        if (LandManager.findLand(toLandId) == null) return false;
        rc.setLandId(toLandId);
        return rc.getLandId() == toLandId;
    }

    /**
     * Merges all chunks from one land into another.
     *
     * @param fromLandId ID of the source land.
     * @param toLandId ID of the target land.
     * @return Number of moved chunks.
     */
    public static int mergeLands(long fromLandId, long toLandId) {
        if (LandManager.findLand(fromLandId) == null || LandManager.findLand(toLandId) == null) {
            return 0;
        }

        final List<Chunk> toTransfer = new ArrayList<>(getChunksOfLand(fromLandId));

        toTransfer.removeIf(chunk -> {
            chunk.setLandId(toLandId);
            return chunk.getLandId() != toLandId;
        });

        return toTransfer.size();
    }

    /**
     * Calculates the Manhattan distance from a chunk to the nearest chunk owned by a land.
     *
     * @param chunk Target chunk.
     * @param land Target land.
     * @return Chunk distance to land.
     */
    public static int getChunkDistanceToLand(@NotNull org.bukkit.Chunk chunk, @NotNull Land land) {
        return getChunkDistanceToLand(chunk, land.getUniqueId());
    }

    /**
     * Calculates the Manhattan distance from a chunk to the nearest chunk owned by a land.
     *
     * @param chunk Target chunk.
     * @param landId ID of the land.
     * @return Chunk distance to land.
     */
    public static int getChunkDistanceToLand(@NotNull org.bukkit.Chunk chunk, long landId) {
        final List<Chunk> landChunks = getChunksOfLand(landId);
        if (landChunks.isEmpty()) return -1;

        int minDist = Integer.MAX_VALUE;
        for (Chunk rc : landChunks) {
            if (!rc.getWorldId().equals(chunk.getWorld().getUID())) continue;
            final int dist = Math.abs(rc.getX() - chunk.getX()) + Math.abs(rc.getZ() - chunk.getZ());
            minDist = Math.min(minDist, dist);
        }
        return minDist == Integer.MAX_VALUE ? -1 : minDist;
    }

    /**
     * Returns the total number of claimed chunks across all lands.
     *
     * @return Total number of claimed chunks across all lands.
     */
    public static int getTotalClaimedChunks() {
        return getAll().size();
    }

    /**
     * Returns the percentage of a world's chunks that are claimed.
     *
     * @param world Target world.
     * @return Percentage of a world's chunks that are claimed.
     */
    public static double getClaimedPercentage(@NotNull World world) {
        final int claimed = getChunksInWorld(world).size();
        final WorldBorder border = world.getWorldBorder();
        final double size = border.getSize();
        if (size <= 0) return 0.0;
        final long total = (long) ((size / 16.0) * (size / 16.0));
        return total == 0 ? 0.0 : (claimed * 100.0 / total);
    }

    /**
     * Finds a nearby unclaimed chunk around the player's current chunk within a radius up to 30.
     * Nothing is loaded; returns a place in an unclaimed chunk, or {@code null}.
     *
     * @param player Target player.
     * @return Nearby unclaimed chunk around the player's current chunk within a radius up to 30. Nothing is loaded; returns a place in an unclaimed chunk, or {@code null}.
     */
    @Nullable
    public static Location findNearbyUnclaimedPlace(@NotNull Player player) {
        final World world = player.getWorld();
        final UUID worldId = world.getUID();
        final Location start = player.getLocation();
        final int sx = start.getBlockX() >> 4, sz = start.getBlockZ() >> 4;

        for (int radius = 1; radius <= 30; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    final int cx = sx + x, cz = sz + z;
                    if (findChunk(worldId, cx, cz) != null) continue;
                    return new Location(world, cx * 16 + 8, start.getY(), cz * 16 + 8);
                }
            }
        }
        return null;
    }

    /**
     * Returns true if the player has any neighboring claimed chunks that belong to another land.
     *
     * @param player Player to check.
     * @return {@code true} if the player has any neighboring claimed chunks that belong to another land.
     */
    public static boolean hasNeighbor(@NotNull Player player) {
        final org.bukkit.Chunk chunk = player.getLocation().getChunk();
        final UUID worldId = chunk.getWorld().getUID();
        final int x = chunk.getX();
        final int z = chunk.getZ();

        final int[][] dirs = {{x, z - 1}, {x, z + 1}, {x - 1, z}, {x + 1, z}};
        for (int[] dir : dirs) {
            final Chunk rc = findChunk(worldId, dir[0], dir[1]);
            if (rc != null) {
                final Land r = LandManager.findLand(rc.getLandId());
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
     * @param world Target world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Chunk object for the given world and chunk coordinates.
     */
    public static org.bukkit.Chunk getFromLocation(@NotNull World world, int x, int z) {
        final Location location = new Location(world, x * 16 + 8, 64, z * 16 + 8);
        return location.getChunk();
    }

    /**
     * Re-registers force-loaded chunks after a server restart.
     */
    public static void reregisterForceLoadedChunks() {
        for (Chunk chunk : getAll()) {
            if (chunk.isForceLoaded()) {
                final World world = Bukkit.getWorld(chunk.getWorldId());
                if (world != null) {
                    PersistentChunkTicket.addPersistent(Homestead.getInstance(), world, chunk.getX(), chunk.getZ());
                }
            }
        }
    }

    /**
     * Deletes the rows of every chunk of a land.
     *
     * @param landId ID of the land.
     */
    static void deleteChunksOfLand(long landId) {
        synchronized (Homestead.CHUNK_CACHE) {
            for (Chunk chunk : getAll()) {
                if (chunk.getLandId() == landId) {
                    deleteChunk(chunk);
                }
            }
        }
    }

    /**
     * Removes a random chunk from the land.
     *
     * @param land Land to remove.
     */
    public static void removeRandomChunk(@NotNull Land land) {
        removeRandomChunk(land.getUniqueId());
    }

    /**
     * Removes a random chunk from the land.
     *
     * @param landId ID of the land.
     */
    public static void removeRandomChunk(long landId) {
        final List<Chunk> chunks = getChunksOfLand(landId);
        if (chunks.isEmpty()) return;

        final int index = RANDOM.nextInt(chunks.size());
        final Land land = LandManager.findLand(landId);

        if (land != null) {
            forceUnclaimChunk(land, chunks.get(index));
        }
    }

    /**
     * Cleans up force loaded chunks that are not claimed by any land.
     *
     * @return Number of removed items.
     */
    public static int cleanupOrphanedForceLoadedChunks() {
        int count = 0;
        for (org.bukkit.Chunk chunk : PersistentChunkTicket.getAllForceLoadedChunks()) {
            if (!isChunkClaimed(chunk)) {
                PersistentChunkTicket.removePersistent(Homestead.getInstance(), chunk);
                count++;
            }
        }
        return count;
    }

    /**
     * Removes all claimed chunks whose land no longer exists. A world that is not loaded now may be loaded
     * later: its chunks stay.
     *
     * @return Number of removed All claimed chunks whose land no longer exists.
     */
    public static int cleanupInvalidChunks() {
        final List<Long> toRemove = new ArrayList<>();

        for (Chunk chunk : getAll()) {
            if (chunk.getLand() == null) {
                final World world = chunk.getWorld();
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

}
