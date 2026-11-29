package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.cache.ChunkPositionKey;
import me.tayebyassine.homestead.integrations.FastAsyncWorldEditAPI;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.models.SubArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.chunks.PersistentChunkTicket;
import org.bukkit.*;
import org.bukkit.entity.Player;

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
     * Creates a chunk entry for a region without any checks, allowing duplicate ownership and a fatal
     * exploit.
     */
    private static RegionChunk createChunk(Region region, Chunk chunk) {
        return createChunk(region.getUniqueId(), chunk);
    }

    /**
     * Creates a chunk entry for a region without any checks, allowing duplicate ownership and a fatal
     * exploit.
     */
    private static RegionChunk createChunk(long regionId, Chunk chunk) {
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
        return regionChunk;
    }

    /**
     * Claims a chunk after checking the world, adjacency, and ownership rules.
     */
    public static Error claimChunk(Region region, Chunk chunk) {
        return claimChunk(region.getUniqueId(), chunk);
    }

    /**
     * Claims a chunk after checking the world, adjacency, and ownership rules.
     */
    public static Error claimChunk(long regionId, Chunk chunk) {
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

        createChunk(regionId, chunk);

        return null;
    }

    /**
     * Unclaims a chunk after protection and split checks.
     */
    public static Error unclaimChunk(Region region, Chunk chunk) {
        return unclaimChunk(region.getUniqueId(), chunk);
    }

    /**
     * Unclaims a chunk after protection and split checks.
     */
    public static Error unclaimChunk(long regionId, Chunk chunk) {
        return unclaimChunkInternal(regionId, chunk, false);
    }

    /**
     * Unclaims a chunk, bypassing split protection and ownership checks.
     */
    public static Error forceUnclaimChunk(Region region, Chunk chunk) {
        return unclaimChunkInternal(region.getUniqueId(), chunk, true);
    }

    /**
     * Unclaims a chunk, bypassing split protection and ownership checks.
     */
    public static Error forceUnclaimChunk(long regionId, Chunk chunk) {
        return unclaimChunkInternal(regionId, chunk, true);
    }

    private static Error unclaimChunkInternal(long regionId, Chunk chunk, boolean force) {
        Region region = RegionManager.findRegion(regionId);

        if (region == null) {
            return Error.REGION_NOT_FOUND;
        }

        if (Resources.<RegionsFile>get(ResourceType.Regions).isAdjacentChunksRuleEnabled()
                && !force && wouldSplitRegion(regionId, chunk)) {
            return Error.CHUNK_WOULD_SPLIT_REGION;
        }

        PersistentChunkTicket.removePersistent(Homestead.getInstance(), chunk);

        for (SubArea subArea : SubAreaManager.getSubAreasOfRegion(regionId)) {
            for (Chunk subAreaChunk : ChunkUtility.getChunksInArea(subArea.getPoint1(), subArea.getPoint2())) {
                if (ChunkUtility.areEqual(subAreaChunk, chunk)) {
                    SubAreaManager.deleteSubArea(subArea.getUniqueId());
                    break;
                }
            }
        }

        if (Resources.<ConfigFile>get(ResourceType.Config).regenerateChunksWithFAWE() && !Homestead.isFolia()) {
            Homestead.getInstance().runAsyncTask(() -> {
                FastAsyncWorldEditAPI.regenerateChunk(chunk.getWorld(), chunk);
            });
        }

        Location location = region.getLocation() != null ? region.getLocation().toBukkit() : null;

        if (location != null && ChunkUtility.areEqual(location.getChunk(), chunk)) {
            region.resetLocation();
        }

        deleteChunk(chunk);

        return null;
    }

    /**
     * Permanently deletes a chunk.
     */
    private static void deleteChunk(Chunk chunk) {
        RegionChunk chunkData = findChunk(chunk);

        if (chunkData != null) {
            deleteChunk(chunkData);
        }
    }

    /**
     * Permanently deletes a chunk.
     */
    private static void deleteChunk(RegionChunk chunk) {
        deleteChunk(chunk.getUniqueId());
    }

    /**
     * Permanently deletes a chunk.
     */
    private static void deleteChunk(long id) {
        RegionChunk r = Homestead.CHUNK_CACHE.remove(id);
        if (r != null) {
            Homestead.REGION_INDEXED_CHUNK_CACHE.remove(r);
            Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(r);
        }
    }

    /**
     * Returns all chunks belonging to a region.
     */
    public static List<RegionChunk> getChunksOfRegion(Region region) {
        return getChunksOfRegion(region.getUniqueId());
    }

    /**
     * Returns all chunks belonging to a region.
     */
    public static List<RegionChunk> getChunksOfRegion(long regionId) {
        return Homestead.REGION_INDEXED_CHUNK_CACHE.get(regionId);
    }

    /**
     * Returns the number of chunks in the server.
     */
    public static int getChunkCount() {
        return getAll().size();
    }

    /**
     * Returns the number of chunks owned by a region.
     */
    public static int getChunkCount(Region region) {
        return getChunkCount(region.getUniqueId());
    }

    /**
     * Returns the number of chunks owned by a region.
     */
    public static int getChunkCount(long regionId) {
        return getChunksOfRegion(regionId).size();
    }

    /**
     * Returns all claimed chunks in a specific world.
     */
    public static List<RegionChunk> getChunksInWorld(World world) {
        return getChunksInWorld(world.getUID());
    }

    /**
     * Returns all claimed chunks in a specific world.
     */
    public static List<RegionChunk> getChunksInWorld(UUID worldId) {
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
     */
    public static List<RegionChunk> getForceLoadedChunks(Region region) {
        return getForceLoadedChunks(region.getUniqueId());
    }

    /**
     * Returns all force-loaded chunks belonging to a region.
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
     */
    public static boolean isChunkClaimed(Chunk chunk) {
        return findChunk(chunk) != null;
    }

    /**
     * Returns the region that owns a given chunk, or null if it is unclaimed.
     */
    public static Region getRegionOwnsTheChunk(Chunk chunk) {
        RegionChunk rc = findChunk(chunk);
        if (rc == null) return null;
        return RegionManager.findRegion(rc.getRegionId());
    }

    /**
     * Returns {@code true} if the region owns a given chunk, {@code false} otherwise.
     */
    public static boolean isChunkClaimedByRegion(Region region, Chunk chunk) {
        return isChunkClaimedByRegion(region.getUniqueId(), chunk);
    }

    /**
     * Returns {@code true} if the region owns a given chunk, {@code false} otherwise.
     */
    public static boolean isChunkClaimedByRegion(long regionId, Chunk chunk) {
        RegionChunk rc = findChunk(chunk);
        return rc != null && rc.getRegionId() == regionId;
    }

    /**
     * Returns true if the provided chunk is adjacent to any chunk owned by the same region.
     */
    public static boolean hasAdjacentOwnedChunk(long regionId, Chunk chunk) {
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
     */
    public static boolean isChunkInDisabledWorld(Chunk chunk) {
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
     */
    public static RegionChunk findChunk(long id) {
        return Homestead.CHUNK_CACHE.get(id);
    }

    /**
     * Finds a chunk by its world and coordinates.
     */
    public static RegionChunk findChunk(UUID worldId, int x, int z) {
        return Homestead.POSITION_INDEXED_CHUNK_CACHE.get(new ChunkPositionKey(worldId, x, z));
    }

    /**
     * Finds a chunk by its Bukkit chunk.
     */
    public static RegionChunk findChunk(Chunk chunk) {
        if (chunk == null) return null;

        return findChunk(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    /**
     * Returns an immutable view of every loaded chunk.
     */
    public static List<RegionChunk> getAll() {
        return Homestead.CHUNK_CACHE.getAll();
    }

    /**
     * Calculates the centroid (average center) of all chunks in a region.
     */
    public static int[] getChunkCentroid(Region region) {
        return getChunkCentroid(region.getUniqueId());
    }

    /**
     * Calculates the centroid (average center) of all chunks in a region.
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
     */
    public static int[] getBoundingChunks(Region region) {
        return getBoundingChunks(region.getUniqueId());
    }

    /**
     * Returns the bounding box of a region's chunks in chunk coordinates.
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
     */
    public static int getRegionChunkArea(Region region) {
        return getRegionChunkArea(region.getUniqueId());
    }

    /**
     * Returns the total chunk area (width * depth) of a region's bounding box.
     */
    public static int getRegionChunkArea(long regionId) {
        int[] bounds = getBoundingChunks(regionId);
        if (bounds == null) return 0;
        return (bounds[2] - bounds[0] + 1) * (bounds[3] - bounds[1] + 1);
    }

    /**
     * Checks if a chunk is on the border (edge) of a region.
     */
    public static boolean isChunkOnBorder(long regionId, RegionChunk chunk) {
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
     */
    public static List<RegionChunk> getBorderChunks(Region region) {
        return getBorderChunks(region.getUniqueId());
    }

    /**
     * Returns all chunks on the border of a region.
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
     */
    public static List<Region> getNeighborsOfRegion(Region region) {
        return getNeighborsOfRegion(region.getUniqueId());
    }

    /**
     * Returns all unique regions that are adjacent (share a chunk border) to the given region.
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
     */
    public static boolean wouldSplitRegion(long regionId, Chunk chunkToRemove) {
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
     */
    public static boolean isRegionSurrounded(Region region) {
        return isRegionSurrounded(region.getUniqueId());
    }

    /**
     * Checks if a region is completely surrounded by other regions (no unclaimed neighbors).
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
     */
    public static boolean transferChunk(Chunk chunk, long fromRegionId, long toRegionId) {
        RegionChunk rc = findChunk(chunk);
        if (rc == null || rc.getRegionId() != fromRegionId) return false;
        if (RegionManager.findRegion(toRegionId) == null) return false;
        rc.setRegionId(toRegionId);
        return true;
    }

    /**
     * Merges all chunks from one region into another.
     */
    public static int mergeRegions(long fromRegionId, long toRegionId) {
        if (RegionManager.findRegion(fromRegionId) == null || RegionManager.findRegion(toRegionId) == null) {
            return 0;
        }

        List<RegionChunk> toTransfer = new ArrayList<>(getChunksOfRegion(fromRegionId));

        for (RegionChunk chunk : toTransfer) {
            chunk.setRegionId(toRegionId);
        }

        return toTransfer.size();
    }

    /**
     * Calculates the Manhattan distance from a chunk to the nearest chunk owned by a region.
     */
    public static int getChunkDistanceToRegion(Chunk chunk, Region region) {
        return getChunkDistanceToRegion(chunk, region.getUniqueId());
    }

    /**
     * Calculates the Manhattan distance from a chunk to the nearest chunk owned by a region.
     */
    public static int getChunkDistanceToRegion(Chunk chunk, long regionId) {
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
     */
    public static int getTotalClaimedChunks() {
        return getAll().size();
    }

    /**
     * Returns the percentage of a world's chunks that are claimed.
     */
    public static double getClaimedPercentage(World world) {
        int claimed = getChunksInWorld(world).size();
        WorldBorder border = world.getWorldBorder();
        double size = border.getSize();
        if (size <= 0) return 0.0;
        long total = (long) ((size / 16.0) * (size / 16.0));
        return total == 0 ? 0.0 : (claimed * 100.0 / total);
    }

    /**
     * Finds a nearby unclaimed chunk around the player's current chunk within a radius up to 30.
     */
    public static Chunk findNearbyUnclaimedChunk(Player player) {
        World world = player.getWorld();
        UUID worldId = world.getUID();
        Chunk start = player.getLocation().getChunk();
        int sx = start.getX(), sz = start.getZ();

        for (int radius = 1; radius <= 30; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    int cx = sx + x, cz = sz + z;
                    if (findChunk(worldId, cx, cz) != null) continue;
                    return world.getChunkAt(cx, cz);
                }
            }
        }
        return null;
    }

    /**
     * Returns true if the player has any neighboring claimed chunks that belong to another region.
     */
    public static boolean hasNeighbor(Player player) {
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
     */
    public static Chunk getFromLocation(World world, int x, int z) {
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
     * Removes a random chunk from the region.
     */
    public static void removeRandomChunk(Region region) {
        removeRandomChunk(region.getUniqueId());
    }

    /**
     * Removes a random chunk from the region.
     */
    public static void removeRandomChunk(long regionId) {
        List<RegionChunk> chunks = getChunksOfRegion(regionId);
        if (chunks.isEmpty()) return;

        int index = RANDOM.nextInt(chunks.size());
        forceUnclaimChunk(regionId, chunks.get(index).toBukkit());
    }

    /**
     * Cleans up force loaded chunks that are not claimed by any region.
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
     * Removes all claimed chunks with invalid references: - Worlds that no longer exist - Regions that no
     * longer exist Also cleans orphaned force-loaded chunks.
     */
    public static int cleanupInvalidChunks() {
        Set<UUID> validWorlds = Bukkit.getWorlds().stream()
                .map(World::getUID)
                .collect(Collectors.toSet());

        List<Long> toRemove = new ArrayList<>();

        for (RegionChunk chunk : getAll()) {
            boolean invalidWorld = !validWorlds.contains(chunk.getWorldId());
            boolean invalidRegion = chunk.getRegion() == null;

            if (invalidWorld || invalidRegion) {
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

    public enum Error {
        REGION_NOT_FOUND,
        CHUNK_NOT_FOUND,
        CHUNK_IN_DISABLED_WORLD,
        CHUNK_NOT_ADJACENT_TO_REGION,
        CHUNK_WOULD_SPLIT_REGION
    }
}
