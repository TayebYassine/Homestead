package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link Area} entries.
 */
public final class AreaManager {
    private AreaManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new area for a land.
     *
     * @param land Target land.
     * @param world Target world.
     * @param x1 X coordinate of the first corner.
     * @param z1 Z coordinate of the first corner.
     * @param x2 X coordinate of the second corner.
     * @param z2 Z coordinate of the second corner.
     * @return New area for a land.
     */
    public static Area createArea(@NotNull Land land, @NotNull World world, int x1, int z1, int x2, int z2) {
        return createArea(land.getUniqueId(), world, x1, z1, x2, z2);
    }

    /**
     * Creates a new area for a land.
     *
     * @param landId ID of the land.
     * @param world Target world.
     * @param x1 X coordinate of the first corner.
     * @param z1 Z coordinate of the first corner.
     * @param x2 X coordinate of the second corner.
     * @param z2 Z coordinate of the second corner.
     * @return New area for a land.
     */
    public static Area createArea(long landId, @NotNull World world, int x1, int z1, int x2, int z2) {
        final Area area = new Area(landId, world, x1, z1, x2, z2);
        Homestead.AREA_CACHE.putOrUpdate(area);
        return area;
    }

    /**
     * Returns an immutable view of every loaded area.
     *
     * @return Immutable view of every loaded area.
     */
    public static List<Area> getAll() {
        return Homestead.AREA_CACHE.getAll();
    }

    /**
     * Returns the number of areas in the server.
     *
     * @return Number of areas in the server.
     */
    public static int getAreaCount() {
        return getAll().size();
    }

    /**
     * Returns the number of areas of a land.
     *
     * @param land Target land.
     * @return Number of areas of a land.
     */
    public static int getAreaCount(@NotNull Land land) {
        return getAreaCount(land.getUniqueId());
    }

    /**
     * Returns the number of areas of a land.
     *
     * @param landId ID of the land.
     * @return Number of areas of a land.
     */
    public static int getAreaCount(long landId) {
        return getAreasOfLand(landId).size();
    }

    /**
     * Retrieves the area with the exact ID, or {@code null} if none exists.
     *
     * @param id ID of the area.
     * @return Area with the exact ID, or {@code null} if none exists.
     */
    @Nullable
    public static Area findArea(long id) {
        return Homestead.AREA_CACHE.get(id);
    }

    /**
     * Returns the areas of a land.
     *
     * @param land Target land.
     * @return Areas of a land.
     */
    public static List<Area> getAreasOfLand(@NotNull Land land) {
        return getAreasOfLand(land.getUniqueId());
    }

    /**
     * Returns the areas of a land.
     *
     * @param landId ID of the land.
     * @return Areas of a land.
     */
    public static List<Area> getAreasOfLand(long landId) {
        final List<Area> areas = new ArrayList<>();
        for (Area area : getAll()) {
            if (area.getLandId() == landId) {
                areas.add(area);
            }
        }
        return areas;
    }

    /**
     * Returns the areas in a world.
     *
     * @param world Target world.
     * @return Areas in a world.
     */
    public static List<Area> getAreasInWorld(@NotNull World world) {
        return getAreasInWorld(world.getUID());
    }

    /**
     * Returns the areas in a world.
     *
     * @param worldId UUID of the world.
     * @return Areas in a world.
     */
    public static List<Area> getAreasInWorld(@NotNull UUID worldId) {
        return getAll().stream()
                .filter(a -> a.getWorldId().equals(worldId))
                .collect(Collectors.toList());
    }

    /**
     * Finds the area that contains the given location.
     *
     * @param location Target location.
     * @return Area that contains the given location, or {@code null} if none exists.
     */
    @Nullable
    public static Area findAreaAt(@NotNull Location location) {
        final World world = location.getWorld();
        if (world == null) return null;

        return findAreaAt(world.getUID(), location.getBlockX(), location.getBlockZ());
    }

    /**
     * Finds the area that contains the given block column.
     *
     * @param world Target world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Area that contains the given block column, or {@code null} if none exists.
     */
    @Nullable
    public static Area findAreaAt(@NotNull World world, int x, int z) {
        return findAreaAt(world.getUID(), x, z);
    }

    /**
     * Finds the area that contains the given block column.
     *
     * @param worldId UUID of the world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Area that contains the given block column, or {@code null} if none exists.
     */
    @Nullable
    public static Area findAreaAt(@NotNull UUID worldId, int x, int z) {
        for (Area area : getAll()) {
            if (area.getWorldId().equals(worldId) && area.contains(x, z)) {
                return area;
            }
        }
        return null;
    }

    /**
     * Returns all areas that intersect the given area.
     *
     * @param area Target area.
     * @return All areas that intersect the given area.
     */
    public static List<Area> getAreasIntersecting(@NotNull Area area) {
        final List<Area> intersecting = new ArrayList<>();
        for (Area other : getAll()) {
            if (other.getUniqueId() == area.getUniqueId()) continue;
            if (other.isIntersecting(area)) {
                intersecting.add(other);
            }
        }
        return intersecting;
    }

    /**
     * Permanently deletes the specified area.
     *
     * @param id ID of the area.
     */
    public static void deleteArea(long id) {
        Homestead.AREA_CACHE.remove(id);
    }

    /**
     * Deletes all areas belonging to a land.
     *
     * @param land Land to remove.
     * @return Number of deleted All areas belongings.
     */
    public static int deleteAreasOfLand(@NotNull Land land) {
        return deleteAreasOfLand(land.getUniqueId());
    }

    /**
     * Deletes all areas belonging to a land.
     *
     * @param landId ID of the land.
     * @return Number of deleted All areas belongings.
     */
    public static int deleteAreasOfLand(long landId) {
        final List<Long> toRemove = getAreasOfLand(landId).stream()
                .map(Area::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteArea(id);
        }

        return toRemove.size();
    }

    /**
     * Removes all areas whose land no longer exists.
     *
     * @return Number of removed All areas whose land no longer exists.
     */
    public static int cleanupInvalidAreas() {
        final List<Long> toRemove = new ArrayList<>();

        for (Area area : Homestead.AREA_CACHE.getAll()) {
            if (area.getLand() == null) {
                toRemove.add(area.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteArea(id);
        }
        return toRemove.size();
    }
}
