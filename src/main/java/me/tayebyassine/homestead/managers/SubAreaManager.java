package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandChunk;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.database.models.SubsetArea;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link SubsetArea}.
 */
public final class SubAreaManager {
    private SubAreaManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new sub-area.
     *
     * @param region the region
     * @param name the name
     * @param world the world
     * @param point1 the point1
     * @param point2 the point2
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea createSubArea(@NotNull Land region, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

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

        return createSubArea(region.getUniqueId(), name, world, point1, point2, region.getPlayerFlags());
    }

    /**
     * Creates a new sub-area.
     *
     * @param landId the region id
     * @param name the name
     * @param world the world
     * @param point1 the point1
     * @param point2 the point2
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea createSubArea(long landId, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2, long flags) {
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

        SubsetArea subArea = new SubsetArea(
                landId,
                name,
                world,
                point1,
                point2,
                flags);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(subArea);
        return subArea;
    }

    /**
     * Returns an immutable view of every loaded sub-area.
     *
     * @return the all
     */
    public static List<SubsetArea> getAll() {
        return Homestead.SUBSET_AREA_CACHE.getAll();
    }

    /**
     * Returns the number of sub-areas in the server.
     *
     * @return the sub area count
     */
    public static int getSubAreaCount() {
        return getAll().size();
    }

    /**
     * Returns the number of sub-areas in a region.
     *
     * @param region the region
     * @return the sub area count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getSubAreaCount(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreaCount(region.getUniqueId());
    }

    /**
     * Returns the number of sub-areas in a region.
     *
     * @param landId the region id
     * @return the sub area count
     */
    public static int getSubAreaCount(long landId) {
        return getSubAreasOfRegion(landId).size();
    }

    /**
     * Checks if a region has any sub-areas.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasSubAreas(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return hasSubAreas(region.getUniqueId());
    }

    /**
     * Checks if a region has any sub-areas.
     *
     * @param landId the region id
     * @return the result
     */
    public static boolean hasSubAreas(long landId) {
        return !getSubAreasOfRegion(landId).isEmpty();
    }

    /**
     * Returns sub-areas of a region.
     *
     * @param region the region
     * @return the sub areas of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getSubAreasOfRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreasOfRegion(region.getUniqueId());
    }

    /**
     * Returns sub-areas of a region.
     *
     * @param landId the region id
     * @return the sub areas of region
     */
    public static List<SubsetArea> getSubAreasOfRegion(long landId) {
        List<SubsetArea> subAreas = new ArrayList<>();
        for (SubsetArea area : getAll()) {
            if (area.getLandId() == landId) {
                subAreas.add(area);
            }
        }
        return subAreas;
    }

    /**
     * Returns all sub-areas in a specific world.
     *
     * @param world the world
     * @return the sub areas in world
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getSubAreasInWorld(@NotNull World world) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        return getSubAreasInWorld(world.getUID());
    }

    /**
     * Returns all sub-areas in a specific world.
     *
     * @param worldId the world id
     * @return the sub areas in world
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getSubAreasInWorld(@NotNull UUID worldId) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        List<SubsetArea> result = new ArrayList<>();
        for (SubsetArea area : getAll()) {
            if (area.getWorldId().equals(worldId)) {
                result.add(area);
            }
        }
        return result;
    }

    /**
     * Returns all sub-area names for a region (useful for GUIs).
     *
     * @param region the region
     * @return the sub area names
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<String> getSubAreaNames(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreaNames(region.getUniqueId());
    }

    /**
     * Returns all sub-area names for a region.
     *
     * @param landId the region id
     * @return the sub area names
     */
    public static List<String> getSubAreaNames(long landId) {
        return getSubAreasOfRegion(landId).stream()
                .map(SubsetArea::getName)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves the sub-area with the exact ID, or null if none exists.
     *
     * @param id the id
     * @return the result
     */
    public static SubsetArea findSubArea(long id) {
        return Homestead.SUBSET_AREA_CACHE.get(id);
    }

    /**
     * Retrieves the sub-area with the exact name (case-insensitive) within a region, or null if none
     * exists.
     *
     * @param landId the region id
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea findSubArea(long landId, @NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        for (SubsetArea area : getAll()) {
            if (area.getLandId() == landId && area.getName().equalsIgnoreCase(name)) {
                return area;
            }
        }
        return null;
    }

    /**
     * Returns all sub-areas a player is a member of.
     *
     * @param player the player
     * @return the player sub areas
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getPlayerSubAreas(@NotNull Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getPlayerSubAreas(player.getUniqueId());
    }

    /**
     * Returns all sub-areas a player is a member of.
     *
     * @param playerId the player id
     * @return the player sub areas
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getPlayerSubAreas(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        List<Long> subAreaIds = MemberManager.getAllMembersOfPlayer(playerId).stream()
                .map(LandMember::getSubsetAreaId)
                .filter(subsetAreaId -> subsetAreaId != -1L)
                .distinct()
                .toList();

        List<SubsetArea> result = new ArrayList<>();
        for (Long id : subAreaIds) {
            SubsetArea area = findSubArea(id);
            if (area != null) result.add(area);
        }
        return result;
    }

    /**
     * Finds the sub-area containing the given block.
     *
     * @param block the block
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea findSubAreaHasBlockInside(@NotNull Block block) {
        if (block == null) {
            throw new IllegalArgumentException("Parameter 'block' must not be null.");
        }

        return findSubAreaHasLocationInside(block.getLocation());
    }

    /**
     * Finds the sub-area containing the given location.
     *
     * @param location the location
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea findSubAreaHasLocationInside(@NotNull Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        for (SubsetArea subArea : getAll()) {
            if (subArea.isLocationInside(location)) {
                return subArea;
            }
        }
        return null;
    }

    /**
     * Finds the sub-area containing the given location, scoped to a specific region.
     *
     * @param location the location
     * @param landId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea findSubAreaByLocationInRegion(@NotNull Location location, long landId) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        for (SubsetArea subArea : getSubAreasOfRegion(landId)) {
            if (subArea.isLocationInside(location)) {
                return subArea;
            }
        }
        return null;
    }

    /**
     * Checks if a location is inside any sub-area on the server.
     *
     * @param location the location
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isLocationInAnySubArea(@NotNull Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        return findSubAreaHasLocationInside(location) != null;
    }

    /**
     * Checks if a block is inside any sub-area on the server.
     *
     * @param block the block
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isBlockInAnySubArea(@NotNull Block block) {
        if (block == null) {
            throw new IllegalArgumentException("Parameter 'block' must not be null.");
        }

        return isLocationInAnySubArea(block.getLocation());
    }

    /**
     * Checks if a player is currently inside a specific sub-area.
     *
     * @param player the player
     * @param subArea the sub area
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isPlayerInSubArea(@NotNull Player player, @NotNull SubsetArea subArea) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return subArea.isLocationInside(player.getLocation());
    }

    /**
     * Returns all sub-areas that intersect (overlap) with the given sub-area.
     *
     * @param subArea the sub area
     * @return the sub areas intersecting
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getSubAreasIntersecting(@NotNull SubsetArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        List<SubsetArea> intersecting = new ArrayList<>();
        for (SubsetArea other : getAll()) {
            if (other.getUniqueId() == subArea.getUniqueId()) continue;
            if (other.isIntersecting(subArea)) {
                intersecting.add(other);
            }
        }
        return intersecting;
    }

    /**
     * Returns all sub-areas in a region that intersect with region chunks.
     *
     * @param region the region
     * @return the sub areas intersecting region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getSubAreasIntersectingRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreasIntersectingRegion(region.getUniqueId());
    }

    /**
     * Returns all sub-areas in a region that intersect with region chunks.
     *
     * @param landId the region id
     * @return the sub areas intersecting region
     */
    public static List<SubsetArea> getSubAreasIntersectingRegion(long landId) {
        List<SubsetArea> result = new ArrayList<>();
        List<LandChunk> chunks = ChunkManager.getChunksOfRegion(landId);

        for (SubsetArea subArea : getSubAreasOfRegion(landId)) {
            World world = subArea.getWorld();
            if (world == null) continue;

            for (LandChunk chunk : chunks) {
                if (!chunk.getWorldId().equals(subArea.getWorldId())) continue;

                int minX = subArea.getMinX(), maxX = subArea.getMaxX();
                int minZ = subArea.getMinZ(), maxZ = subArea.getMaxZ();
                int chunkMinX = chunk.getX() * 16, chunkMaxX = chunkMinX + 15;
                int chunkMinZ = chunk.getZ() * 16, chunkMaxZ = chunkMinZ + 15;

                if (minX <= chunkMaxX && maxX >= chunkMinX && minZ <= chunkMaxZ && maxZ >= chunkMinZ) {
                    result.add(subArea);
                    break;
                }
            }
        }
        return result;
    }

    /**
     * Returns the total volume (in blocks) of all sub-areas in a region.
     *
     * @param region the region
     * @return the total volume
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getTotalVolume(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getTotalVolume(region.getUniqueId());
    }

    /**
     * Returns the total volume (in blocks) of all sub-areas in a region.
     *
     * @param landId the region id
     * @return the total volume
     */
    public static int getTotalVolume(long landId) {
        return getSubAreasOfRegion(landId).stream()
                .mapToInt(SubsetArea::getVolume)
                .sum();
    }

    /**
     * Returns the largest sub-area in a region by volume.
     *
     * @param region the region
     * @return the largest sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubsetArea getLargestSubArea(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLargestSubArea(region.getUniqueId());
    }

    /**
     * Returns the largest sub-area in a region by volume.
     *
     * @param landId the region id
     * @return the largest sub area
     */
    public static SubsetArea getLargestSubArea(long landId) {
        return getSubAreasOfRegion(landId).stream()
                .max(Comparator.comparingInt(SubsetArea::getVolume))
                .orElse(null);
    }

    /**
     * Returns sub-areas filtered by volume range.
     *
     * @param region the region
     * @param minVolume the min volume
     * @param maxVolume the max volume
     * @return the sub areas by volume range
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubsetArea> getSubAreasByVolumeRange(@NotNull Land region, int minVolume, int maxVolume) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreasByVolumeRange(region.getUniqueId(), minVolume, maxVolume);
    }

    /**
     * Returns sub-areas filtered by volume range.
     *
     * @param landId the region id
     * @param minVolume the min volume
     * @param maxVolume the max volume
     * @return the sub areas by volume range
     */
    public static List<SubsetArea> getSubAreasByVolumeRange(long landId, int minVolume, int maxVolume) {
        return getSubAreasOfRegion(landId).stream()
                .filter(a -> {
                    int vol = a.getVolume();
                    return vol >= minVolume && vol <= maxVolume;
                })
                .collect(Collectors.toList());
    }

    /**
     * Calculates the center location of a sub-area.
     *
     * @param subArea the sub area
     * @return the sub area center
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Location getSubAreaCenter(@NotNull SubsetArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        World world = subArea.getWorld();
        if (world == null) return null;

        double x = (subArea.getMinX() + subArea.getMaxX()) / 2.0 + 0.5;
        double y = (subArea.getMinY() + subArea.getMaxY()) / 2.0;
        double z = (subArea.getMinZ() + subArea.getMaxZ()) / 2.0 + 0.5;
        return new Location(world, x, y, z);
    }

    /**
     * Returns all 8 corner blocks of a sub-area.
     *
     * @param subArea the sub area
     * @return the sub area corners
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Location> getSubAreaCorners(@NotNull SubsetArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        World world = subArea.getWorld();
        if (world == null) return Collections.emptyList();

        List<Location> corners = new ArrayList<>();
        int[] xs = {subArea.getMinX(), subArea.getMaxX()};
        int[] ys = {subArea.getMinY(), subArea.getMaxY()};
        int[] zs = {subArea.getMinZ(), subArea.getMaxZ()};

        for (int x : xs) {
            for (int y : ys) {
                for (int z : zs) {
                    corners.add(new Location(world, x + 0.5, y, z + 0.5));
                }
            }
        }
        return corners;
    }

    /**
     * Safely renames a sub-area, ensuring uniqueness within the region.
     *
     * @param subArea the sub area
     * @param newName the new name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static String renameSubArea(@NotNull SubsetArea subArea, @NotNull String newName) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (newName == null) {
            throw new IllegalArgumentException("Parameter 'newName' must not be null.");
        }

        String actualName = newName;
        int counter = 1;

        while (isNameUsed(subArea.getLandId(), actualName) && !actualName.equalsIgnoreCase(subArea.getName())) {
            actualName = newName + counter;
            counter++;
        }

        subArea.setName(actualName);
        return actualName;
    }

    /**
     * Resizes a sub-area to new corner points.
     *
     * @param subArea the sub area
     * @param point1 the point1
     * @param point2 the point2
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void resizeSubArea(@NotNull SubsetArea subArea, @NotNull Block point1, @NotNull Block point2) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (point1 == null) {
            throw new IllegalArgumentException("Parameter 'point1' must not be null.");
        }

        if (point2 == null) {
            throw new IllegalArgumentException("Parameter 'point2' must not be null.");
        }

        subArea.setPoint1(point1);
        subArea.setPoint2(point2);
    }

    /**
     * Expands a sub-area by the given amount in all directions.
     *
     * @param subArea the sub area
     * @param amount the amount
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void expandSubArea(@NotNull SubsetArea subArea, int amount) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (amount <= 0) return;

        World world = subArea.getWorld();
        if (world == null) return;

        Block p1 = world.getBlockAt(subArea.getMinX() - amount, Math.max(0, subArea.getMinY() - amount), subArea.getMinZ() - amount);
        Block p2 = world.getBlockAt(subArea.getMaxX() + amount, Math.min(world.getMaxHeight(), subArea.getMaxY() + amount), subArea.getMaxZ() + amount);

        subArea.setPoint1(p1);
        subArea.setPoint2(p2);
    }

    /**
     * Permanently deletes the specified sub-area and its related members.
     *
     * @param id the id
     */
    public static void deleteSubArea(long id) {
        SubsetArea subArea = Homestead.SUBSET_AREA_CACHE.remove(id);

        // The renter gets the deposit back.
        if (subArea != null) {
            subArea.endRent();
        }
    }

    /**
     * Deletes all sub-areas belonging to a region.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int deleteSubAreasOfRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return deleteSubAreasOfRegion(region.getUniqueId());
    }

    /**
     * Deletes all sub-areas belonging to a region.
     *
     * @param landId the region id
     * @return the result
     */
    public static int deleteSubAreasOfRegion(long landId) {
        List<Long> toRemove = getSubAreasOfRegion(landId).stream()
                .map(SubsetArea::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            MemberManager.removeAllMembersOfSubArea(id);

            deleteSubArea(id);
        }

        return toRemove.size();
    }

    /**
     * Checks whether any sub-area in the region already carries the supplied name, ignoring case.
     *
     * @param landId the region id
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isNameUsed(long landId, @NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return getAll().stream()
                .anyMatch(a -> a.getLandId() == landId && a.getName().equalsIgnoreCase(name));
    }

    /**
     * Removes all sub-areas whose region no longer exists. A world that is not loaded now may be loaded later:
     * its sub-areas stay.
     *
     * @return the result
     */
    public static int cleanupInvalidSubAreas() {
        List<Long> toRemove = new ArrayList<>();

        for (SubsetArea subArea : Homestead.SUBSET_AREA_CACHE.getAll()) {
            if (subArea.getLand() == null) {
                toRemove.add(subArea.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteSubArea(id);
        }
        return toRemove.size();
    }
}
