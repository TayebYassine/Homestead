package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link SubsetArea}.
 */
public final class SubsetAreaManager {
    private SubsetAreaManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new subset-area.
     *
     * @param land Target land.
     * @param name Name to use.
     * @param world Target world.
     * @param point1 First point.
     * @param point2 Second point.
     * @return New subset-area.
     */
    public static SubsetArea createSubsetArea(@NotNull Land land, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2) {
        return createSubsetArea(land.getUniqueId(), name, world, point1, point2, land.getPlayerFlags());
    }

    /**
     * Creates a new subset-area.
     *
     * @param landId ID of the land.
     * @param name Name to use.
     * @param world Target world.
     * @param point1 First point.
     * @param point2 Second point.
     * @param flags Combined flag bitmask.
     * @return New subset-area.
     */
    public static SubsetArea createSubsetArea(long landId, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2, long flags) {
        final SubsetArea subsetArea = new SubsetArea(
                landId,
                name,
                world,
                point1,
                point2,
                flags);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(subsetArea);
        return subsetArea;
    }

    /**
     * Returns an immutable view of every loaded subset-area.
     *
     * @return Immutable view of every loaded subset-area.
     */
    public static List<SubsetArea> getAll() {
        return Homestead.SUBSET_AREA_CACHE.getAll();
    }

    /**
     * Returns the number of subset-areas in the server.
     *
     * @return Number of subset-areas in the server.
     */
    public static int getSubsetAreaCount() {
        return getAll().size();
    }

    /**
     * Returns the number of subset-areas in a land.
     *
     * @param land Target land.
     * @return Number of subset-areas in a land.
     */
    public static int getSubsetAreaCount(@NotNull Land land) {
        return getSubsetAreaCount(land.getUniqueId());
    }

    /**
     * Returns the number of subset-areas in a land.
     *
     * @param landId ID of the land.
     * @return Number of subset-areas in a land.
     */
    public static int getSubsetAreaCount(long landId) {
        return getSubsetAreasOfLand(landId).size();
    }

    /**
     * Checks if a land has any subset-areas.
     *
     * @param land Target land.
     * @return Whether a land has any subset-areas.
     */
    public static boolean hasSubsetAreas(@NotNull Land land) {
        return hasSubsetAreas(land.getUniqueId());
    }

    /**
     * Checks if a land has any subset-areas.
     *
     * @param landId ID of the land.
     * @return Whether a land has any subset-areas.
     */
    public static boolean hasSubsetAreas(long landId) {
        return !getSubsetAreasOfLand(landId).isEmpty();
    }

    /**
     * Returns subset-areas of a land.
     *
     * @param land Target land.
     * @return Subset-areas of a land.
     */
    public static List<SubsetArea> getSubsetAreasOfLand(@NotNull Land land) {
        return getSubsetAreasOfLand(land.getUniqueId());
    }

    /**
     * Returns subset-areas of a land.
     *
     * @param landId ID of the land.
     * @return Subset-areas of a land.
     */
    public static List<SubsetArea> getSubsetAreasOfLand(long landId) {
        final List<SubsetArea> subsetAreas = new ArrayList<>();
        for (SubsetArea area : getAll()) {
            if (area.getLandId() == landId) {
                subsetAreas.add(area);
            }
        }
        return subsetAreas;
    }

    /**
     * Returns all subset-areas in a specific world.
     *
     * @param world Target world.
     * @return All subset-areas in a specific world.
     */
    public static List<SubsetArea> getSubsetAreasInWorld(@NotNull World world) {
        return getSubsetAreasInWorld(world.getUID());
    }

    /**
     * Returns all subset-areas in a specific world.
     *
     * @param worldId UUID of the world.
     * @return All subset-areas in a specific world.
     */
    public static List<SubsetArea> getSubsetAreasInWorld(@NotNull UUID worldId) {
        final List<SubsetArea> result = new ArrayList<>();
        for (SubsetArea area : getAll()) {
            if (area.getWorldId().equals(worldId)) {
                result.add(area);
            }
        }
        return result;
    }

    /**
     * Returns all subset-area names for a land (useful for GUIs).
     *
     * @param land Target land.
     * @return All subset-area names for a land (useful for GUIs).
     */
    public static List<String> getSubsetAreaNames(@NotNull Land land) {
        return getSubsetAreaNames(land.getUniqueId());
    }

    /**
     * Returns all subset-area names for a land.
     *
     * @param landId ID of the land.
     * @return All subset-area names for a land.
     */
    public static List<String> getSubsetAreaNames(long landId) {
        return getSubsetAreasOfLand(landId).stream()
                .map(SubsetArea::getName)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves the subset-area with the exact ID, or null if none exists.
     *
     * @param id ID of the subset-area.
     * @return Subset-area with the exact ID, or null if none exists.
     */
    @Nullable
    public static SubsetArea findSubsetArea(long id) {
        return Homestead.SUBSET_AREA_CACHE.get(id);
    }

    /**
     * Retrieves the subset-area with the exact name (case-insensitive) within a land, or null if none
     * exists.
     *
     * @param landId ID of the land.
     * @param name Name to look up.
     * @return Subset-area with the exact name (case-insensitive) within a land, or null if none exists.
     */
    @Nullable
    public static SubsetArea findSubsetArea(long landId, @NotNull String name) {
        for (SubsetArea area : getAll()) {
            if (area.getLandId() == landId && area.getName().equalsIgnoreCase(name)) {
                return area;
            }
        }
        return null;
    }

    /**
     * Returns all subset-areas a player is a member of.
     *
     * @param player Target player.
     * @return All subset-areas a player is a member of.
     */
    public static List<SubsetArea> getPlayerSubsetAreas(@NotNull Player player) {
        return getPlayerSubsetAreas(player.getUniqueId());
    }

    /**
     * Returns all subset-areas a player is a member of.
     *
     * @param playerId UUID of the player.
     * @return All subset-areas a player is a member of.
     */
    public static List<SubsetArea> getPlayerSubsetAreas(@NotNull UUID playerId) {
        final List<Long> subsetAreaIds = MemberManager.getAllMembersOfPlayer(playerId).stream()
                .map(Member::getSubsetAreaId)
                .filter(subsetAreaId -> subsetAreaId != -1L)
                .distinct()
                .toList();

        final List<SubsetArea> result = new ArrayList<>();
        for (Long id : subsetAreaIds) {
            final SubsetArea area = findSubsetArea(id);
            if (area != null) result.add(area);
        }
        return result;
    }

    /**
     * Finds the subset-area containing the given block.
     *
     * @param block Target block.
     * @return Subset-area containing the given block, or {@code null} if none exists.
     */
    @Nullable
    public static SubsetArea findSubsetAreaHasBlockInside(@NotNull Block block) {
        return findSubsetAreaHasLocationInside(block.getLocation());
    }

    /**
     * Finds the subset-area containing the given location.
     *
     * @param location Target location.
     * @return Subset-area containing the given location, or {@code null} if none exists.
     */
    @Nullable
    public static SubsetArea findSubsetAreaHasLocationInside(@NotNull Location location) {
        for (SubsetArea subsetArea : getAll()) {
            if (subsetArea.isLocationInside(location)) {
                return subsetArea;
            }
        }
        return null;
    }

    /**
     * Finds the subset-area containing the given location, scoped to a specific land.
     *
     * @param location Target location.
     * @param landId ID of the land.
     * @return Subset-area containing the given location, scoped to a specific land, or {@code null} if none exists.
     */
    @Nullable
    public static SubsetArea findSubsetAreaByLocationInLand(@NotNull Location location, long landId) {
        for (SubsetArea subsetArea : getSubsetAreasOfLand(landId)) {
            if (subsetArea.isLocationInside(location)) {
                return subsetArea;
            }
        }
        return null;
    }

    /**
     * Checks if a location is inside any subset-area on the server.
     *
     * @param location Target location.
     * @return Whether a location is inside any subset-area on the server.
     */
    public static boolean isLocationInAnySubsetArea(@NotNull Location location) {
        return findSubsetAreaHasLocationInside(location) != null;
    }

    /**
     * Checks if a block is inside any subset-area on the server.
     *
     * @param block Target block.
     * @return Whether a block is inside any subset-area on the server.
     */
    public static boolean isBlockInAnySubsetArea(@NotNull Block block) {
        return isLocationInAnySubsetArea(block.getLocation());
    }

    /**
     * Checks if a player is currently inside a specific subset-area.
     *
     * @param player Player to check.
     * @param subsetArea Target subset-area.
     * @return Whether a player is currently inside a specific subset-area.
     */
    public static boolean isPlayerInSubsetArea(@NotNull Player player, @NotNull SubsetArea subsetArea) {
        return subsetArea.isLocationInside(player.getLocation());
    }

    /**
     * Returns all subset-areas that intersect (overlap) with the given subset-area.
     *
     * @param subsetArea Target subset-area.
     * @return All subset-areas that intersect (overlap) with the given subset-area.
     */
    public static List<SubsetArea> getSubsetAreasIntersecting(@NotNull SubsetArea subsetArea) {
        final List<SubsetArea> intersecting = new ArrayList<>();
        for (SubsetArea other : getAll()) {
            if (other.getUniqueId() == subsetArea.getUniqueId()) continue;
            if (other.isIntersecting(subsetArea)) {
                intersecting.add(other);
            }
        }
        return intersecting;
    }

    /**
     * Returns all subset-areas in a land that intersect with land chunks.
     *
     * @param land Target land.
     * @return All subset-areas in a land that intersect with land chunks.
     */
    public static List<SubsetArea> getSubsetAreasIntersectingLand(@NotNull Land land) {
        return getSubsetAreasIntersectingLand(land.getUniqueId());
    }

    /**
     * Returns all subset-areas in a land that intersect with land chunks.
     *
     * @param landId ID of the land.
     * @return All subset-areas in a land that intersect with land chunks.
     */
    public static List<SubsetArea> getSubsetAreasIntersectingLand(long landId) {
        final List<SubsetArea> result = new ArrayList<>();
        final List<Chunk> chunks = ChunkManager.getChunksOfLand(landId);

        for (SubsetArea subsetArea : getSubsetAreasOfLand(landId)) {
            final World world = subsetArea.getWorld();
            if (world == null) continue;

            for (Chunk chunk : chunks) {
                if (!chunk.getWorldId().equals(subsetArea.getWorldId())) continue;

                final int minX = subsetArea.getMinX(), maxX = subsetArea.getMaxX();
                final int minZ = subsetArea.getMinZ(), maxZ = subsetArea.getMaxZ();
                final int chunkMinX = chunk.getX() * 16, chunkMaxX = chunkMinX + 15;
                final int chunkMinZ = chunk.getZ() * 16, chunkMaxZ = chunkMinZ + 15;

                if (minX <= chunkMaxX && maxX >= chunkMinX && minZ <= chunkMaxZ && maxZ >= chunkMinZ) {
                    result.add(subsetArea);
                    break;
                }
            }
        }
        return result;
    }

    /**
     * Returns the total volume (in blocks) of all subset-areas in a land.
     *
     * @param land Target land.
     * @return Total volume (in blocks) of all subset-areas in a land.
     */
    public static int getTotalVolume(@NotNull Land land) {
        return getTotalVolume(land.getUniqueId());
    }

    /**
     * Returns the total volume (in blocks) of all subset-areas in a land.
     *
     * @param landId ID of the land.
     * @return Total volume (in blocks) of all subset-areas in a land.
     */
    public static int getTotalVolume(long landId) {
        return getSubsetAreasOfLand(landId).stream()
                .mapToInt(SubsetArea::getVolume)
                .sum();
    }

    /**
     * Returns the largest subset-area in a land by volume.
     *
     * @param land Target land.
     * @return Largest subset-area in a land by volume.
     */
    public static SubsetArea getLargestSubsetArea(@NotNull Land land) {
        return getLargestSubsetArea(land.getUniqueId());
    }

    /**
     * Returns the largest subset-area in a land by volume.
     *
     * @param landId ID of the land.
     * @return Largest subset-area in a land by volume.
     */
    @Nullable
    public static SubsetArea getLargestSubsetArea(long landId) {
        return getSubsetAreasOfLand(landId).stream()
                .max(Comparator.comparingInt(SubsetArea::getVolume))
                .orElse(null);
    }

    /**
     * Returns subset-areas filtered by volume range.
     *
     * @param land Target land.
     * @param minVolume Minimum volume.
     * @param maxVolume Maximum volume.
     * @return Subset-areas filtered by volume range.
     */
    public static List<SubsetArea> getSubsetAreasByVolumeRange(@NotNull Land land, int minVolume, int maxVolume) {
        return getSubsetAreasByVolumeRange(land.getUniqueId(), minVolume, maxVolume);
    }

    /**
     * Returns subset-areas filtered by volume range.
     *
     * @param landId ID of the land.
     * @param minVolume Minimum volume.
     * @param maxVolume Maximum volume.
     * @return Subset-areas filtered by volume range.
     */
    public static List<SubsetArea> getSubsetAreasByVolumeRange(long landId, int minVolume, int maxVolume) {
        return getSubsetAreasOfLand(landId).stream()
                .filter(a -> {
                    final int vol = a.getVolume();
                    return vol >= minVolume && vol <= maxVolume;
                })
                .collect(Collectors.toList());
    }

    /**
     * Calculates the center location of a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @return Subset area center.
     */
    @Nullable
    public static Location getSubsetAreaCenter(@NotNull SubsetArea subsetArea) {
        final World world = subsetArea.getWorld();
        if (world == null) return null;

        final double x = (subsetArea.getMinX() + subsetArea.getMaxX()) / 2.0 + 0.5;
        final double y = (subsetArea.getMinY() + subsetArea.getMaxY()) / 2.0;
        final double z = (subsetArea.getMinZ() + subsetArea.getMaxZ()) / 2.0 + 0.5;
        return new Location(world, x, y, z);
    }

    /**
     * Returns all 8 corner blocks of a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @return All 8 corner blocks of a subset-area.
     */
    public static List<Location> getSubsetAreaCorners(@NotNull SubsetArea subsetArea) {
        final World world = subsetArea.getWorld();
        if (world == null) return Collections.emptyList();

        final List<Location> corners = new ArrayList<>();
        final int[] xs = {subsetArea.getMinX(), subsetArea.getMaxX()};
        final int[] ys = {subsetArea.getMinY(), subsetArea.getMaxY()};
        final int[] zs = {subsetArea.getMinZ(), subsetArea.getMaxZ()};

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
     * Safely renames a subset-area, ensuring uniqueness within the land.
     *
     * @param subsetArea Target subset-area.
     * @param newName New name.
     * @return Whether the rename succeeded.
     */
    public static String renameSubsetArea(@NotNull SubsetArea subsetArea, @NotNull String newName) {
        String actualName = newName;
        int counter = 1;

        while (isNameUsed(subsetArea.getLandId(), actualName) && !actualName.equalsIgnoreCase(subsetArea.getName())) {
            actualName = newName + counter;
            counter++;
        }

        subsetArea.setName(actualName);
        return actualName;
    }

    /**
     * Resizes a subset-area to new corner points.
     *
     * @param subsetArea Target subset-area.
     * @param point1 First point.
     * @param point2 Second point.
     */
    public static void resizeSubsetArea(@NotNull SubsetArea subsetArea, @NotNull Block point1, @NotNull Block point2) {
        subsetArea.setPoint1(point1);
        subsetArea.setPoint2(point2);
    }

    /**
     * Expands a subset-area by the given amount in all directions.
     *
     * @param subsetArea Target subset-area.
     * @param amount Amount to apply.
     */
    public static void expandSubsetArea(@NotNull SubsetArea subsetArea, int amount) {
        if (amount <= 0) return;

        final World world = subsetArea.getWorld();
        if (world == null) return;

        final Block p1 = world.getBlockAt(subsetArea.getMinX() - amount, Math.max(0, subsetArea.getMinY() - amount), subsetArea.getMinZ() - amount);
        final Block p2 = world.getBlockAt(subsetArea.getMaxX() + amount, Math.min(world.getMaxHeight(), subsetArea.getMaxY() + amount), subsetArea.getMaxZ() + amount);

        subsetArea.setPoint1(p1);
        subsetArea.setPoint2(p2);
    }

    /**
     * Permanently deletes the specified subset-area and its related members.
     *
     * @param id ID of the subset-area.
     */
    public static void deleteSubsetArea(long id) {
        final SubsetArea subsetArea = Homestead.SUBSET_AREA_CACHE.remove(id);

        // The renter gets the deposit back.
        if (subsetArea != null) {
            subsetArea.endRent();
        }
    }

    /**
     * Deletes all subset-areas belonging to a land.
     *
     * @param land Land to remove.
     * @return Number of deleted All subset-areas belongings.
     */
    public static int deleteSubsetAreasOfLand(@NotNull Land land) {
        return deleteSubsetAreasOfLand(land.getUniqueId());
    }

    /**
     * Deletes all subset-areas belonging to a land.
     *
     * @param landId ID of the land.
     * @return Number of deleted All subset-areas belongings.
     */
    public static int deleteSubsetAreasOfLand(long landId) {
        final List<Long> toRemove = getSubsetAreasOfLand(landId).stream()
                .map(SubsetArea::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            MemberManager.removeAllMembersOfSubsetArea(id);

            deleteSubsetArea(id);
        }

        return toRemove.size();
    }

    /**
     * Checks whether any subset-area in the land already carries the supplied name, ignoring case.
     *
     * @param landId ID of the land.
     * @param name Name to use.
     * @return Whether any subset-area in the land already carries the supplied name, ignoring case.
     */
    public static boolean isNameUsed(long landId, @NotNull String name) {
        return getAll().stream()
                .anyMatch(a -> a.getLandId() == landId && a.getName().equalsIgnoreCase(name));
    }

    /* Checks whether the subset area name is valid. */
    public static boolean isValidSubsetAreaName(String name) {
        if (name.length() < 2 || name.length() > 16) {
            return false;
        }

        final String regex = "^[a-zA-Z0-9-_]+$";

        return name.matches(regex);
    }

    /**
     * Removes all subset-areas whose land no longer exists. A world that is not loaded now may be loaded later:
     * its subset-areas stay.
     *
     * @return Number of removed All subset-areas whose land no longer exists.
     */
    public static int cleanupInvalidSubsetAreas() {
        final List<Long> toRemove = new ArrayList<>();

        for (SubsetArea subsetArea : Homestead.SUBSET_AREA_CACHE.getAll()) {
            if (subsetArea.getLand() == null) {
                toRemove.add(subsetArea.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteSubsetArea(id);
        }
        return toRemove.size();
    }
}
