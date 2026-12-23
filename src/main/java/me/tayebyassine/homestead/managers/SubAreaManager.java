package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.models.RegionMember;
import me.tayebyassine.homestead.models.SubArea;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link SubArea}.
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
    public static SubArea createSubArea(@NotNull Region region, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2) {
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
     * @param regionId the region id
     * @param name the name
     * @param world the world
     * @param point1 the point1
     * @param point2 the point2
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubArea createSubArea(long regionId, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2, long flags) {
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

        SubArea subArea = new SubArea(
                regionId,
                name,
                world,
                point1,
                point2,
                flags);
        Homestead.SUBAREA_CACHE.putOrUpdate(subArea);
        return subArea;
    }

    /**
     * Returns an immutable view of every loaded sub-area.
     *
     * @return the all
     */
    public static List<SubArea> getAll() {
        return Homestead.SUBAREA_CACHE.getAll();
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
    public static int getSubAreaCount(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreaCount(region.getUniqueId());
    }

    /**
     * Returns the number of sub-areas in a region.
     *
     * @param regionId the region id
     * @return the sub area count
     */
    public static int getSubAreaCount(long regionId) {
        return getSubAreasOfRegion(regionId).size();
    }

    /**
     * Checks if a region has any sub-areas.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasSubAreas(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return hasSubAreas(region.getUniqueId());
    }

    /**
     * Checks if a region has any sub-areas.
     *
     * @param regionId the region id
     * @return the result
     */
    public static boolean hasSubAreas(long regionId) {
        return !getSubAreasOfRegion(regionId).isEmpty();
    }

    /**
     * Returns sub-areas of a region.
     *
     * @param region the region
     * @return the sub areas of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<SubArea> getSubAreasOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreasOfRegion(region.getUniqueId());
    }

    /**
     * Returns sub-areas of a region.
     *
     * @param regionId the region id
     * @return the sub areas of region
     */
    public static List<SubArea> getSubAreasOfRegion(long regionId) {
        List<SubArea> subAreas = new ArrayList<>();
        for (SubArea area : getAll()) {
            if (area.getRegionId() == regionId) {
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
    public static List<SubArea> getSubAreasInWorld(@NotNull World world) {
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
    public static List<SubArea> getSubAreasInWorld(@NotNull UUID worldId) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        List<SubArea> result = new ArrayList<>();
        for (SubArea area : getAll()) {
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
    public static List<String> getSubAreaNames(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreaNames(region.getUniqueId());
    }

    /**
     * Returns all sub-area names for a region.
     *
     * @param regionId the region id
     * @return the sub area names
     */
    public static List<String> getSubAreaNames(long regionId) {
        return getSubAreasOfRegion(regionId).stream()
                .map(SubArea::getName)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves the sub-area with the exact ID, or null if none exists.
     *
     * @param id the id
     * @return the result
     */
    public static SubArea findSubArea(long id) {
        return Homestead.SUBAREA_CACHE.get(id);
    }

    /**
     * Retrieves the sub-area with the exact name (case-insensitive) within a region, or null if none
     * exists.
     *
     * @param regionId the region id
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubArea findSubArea(long regionId, @NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        for (SubArea area : getAll()) {
            if (area.getRegionId() == regionId && area.getName().equalsIgnoreCase(name)) {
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
    public static List<SubArea> getPlayerSubAreas(@NotNull Player player) {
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
    public static List<SubArea> getPlayerSubAreas(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        List<Long> subAreaIds = MemberManager.getAllMembersOfPlayer(playerId).stream()
                .map(RegionMember::getSubAreaId)
                .filter(subAreaId -> subAreaId != -1L)
                .distinct()
                .toList();

        List<SubArea> result = new ArrayList<>();
        for (Long id : subAreaIds) {
            SubArea area = findSubArea(id);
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
    public static SubArea findSubAreaHasBlockInside(@NotNull Block block) {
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
    public static SubArea findSubAreaHasLocationInside(@NotNull Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        for (SubArea subArea : getAll()) {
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
     * @param regionId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubArea findSubAreaByLocationInRegion(@NotNull Location location, long regionId) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        for (SubArea subArea : getSubAreasOfRegion(regionId)) {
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
    public static boolean isPlayerInSubArea(@NotNull Player player, @NotNull SubArea subArea) {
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
    public static List<SubArea> getSubAreasIntersecting(@NotNull SubArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        List<SubArea> intersecting = new ArrayList<>();
        for (SubArea other : getAll()) {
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
    public static List<SubArea> getSubAreasIntersectingRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreasIntersectingRegion(region.getUniqueId());
    }

    /**
     * Returns all sub-areas in a region that intersect with region chunks.
     *
     * @param regionId the region id
     * @return the sub areas intersecting region
     */
    public static List<SubArea> getSubAreasIntersectingRegion(long regionId) {
        List<SubArea> result = new ArrayList<>();
        List<RegionChunk> chunks = ChunkManager.getChunksOfRegion(regionId);

        for (SubArea subArea : getSubAreasOfRegion(regionId)) {
            World world = subArea.getWorld();
            if (world == null) continue;

            for (RegionChunk chunk : chunks) {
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
    public static int getTotalVolume(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getTotalVolume(region.getUniqueId());
    }

    /**
     * Returns the total volume (in blocks) of all sub-areas in a region.
     *
     * @param regionId the region id
     * @return the total volume
     */
    public static int getTotalVolume(long regionId) {
        return getSubAreasOfRegion(regionId).stream()
                .mapToInt(SubArea::getVolume)
                .sum();
    }

    /**
     * Returns the largest sub-area in a region by volume.
     *
     * @param region the region
     * @return the largest sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SubArea getLargestSubArea(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLargestSubArea(region.getUniqueId());
    }

    /**
     * Returns the largest sub-area in a region by volume.
     *
     * @param regionId the region id
     * @return the largest sub area
     */
    public static SubArea getLargestSubArea(long regionId) {
        return getSubAreasOfRegion(regionId).stream()
                .max(Comparator.comparingInt(SubArea::getVolume))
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
    public static List<SubArea> getSubAreasByVolumeRange(@NotNull Region region, int minVolume, int maxVolume) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getSubAreasByVolumeRange(region.getUniqueId(), minVolume, maxVolume);
    }

    /**
     * Returns sub-areas filtered by volume range.
     *
     * @param regionId the region id
     * @param minVolume the min volume
     * @param maxVolume the max volume
     * @return the sub areas by volume range
     */
    public static List<SubArea> getSubAreasByVolumeRange(long regionId, int minVolume, int maxVolume) {
        return getSubAreasOfRegion(regionId).stream()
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
    public static Location getSubAreaCenter(@NotNull SubArea subArea) {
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
    public static List<Location> getSubAreaCorners(@NotNull SubArea subArea) {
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
    public static String renameSubArea(@NotNull SubArea subArea, @NotNull String newName) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (newName == null) {
            throw new IllegalArgumentException("Parameter 'newName' must not be null.");
        }

        String actualName = newName;
        int counter = 1;

        while (isNameUsed(subArea.getRegionId(), actualName) && !actualName.equalsIgnoreCase(subArea.getName())) {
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
    public static void resizeSubArea(@NotNull SubArea subArea, @NotNull Block point1, @NotNull Block point2) {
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
    public static void expandSubArea(@NotNull SubArea subArea, int amount) {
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
        SubArea subArea = Homestead.SUBAREA_CACHE.remove(id);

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
    public static int deleteSubAreasOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return deleteSubAreasOfRegion(region.getUniqueId());
    }

    /**
     * Deletes all sub-areas belonging to a region.
     *
     * @param regionId the region id
     * @return the result
     */
    public static int deleteSubAreasOfRegion(long regionId) {
        List<Long> toRemove = getSubAreasOfRegion(regionId).stream()
                .map(SubArea::getUniqueId)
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
     * @param regionId the region id
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isNameUsed(long regionId, @NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return getAll().stream()
                .anyMatch(a -> a.getRegionId() == regionId && a.getName().equalsIgnoreCase(name));
    }

    /**
     * Removes all sub-areas whose region no longer exists. A world that is not loaded now may be loaded later:
     * its sub-areas stay.
     *
     * @return the result
     */
    public static int cleanupInvalidSubAreas() {
        List<Long> toRemove = new ArrayList<>();

        for (SubArea subArea : Homestead.SUBAREA_CACHE.getAll()) {
            if (subArea.getRegion() == null) {
                toRemove.add(subArea.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteSubArea(id);
        }
        return toRemove.size();
    }
}
