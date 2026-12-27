package me.tayebyassine.homestead.borders.blocks;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Registry for managing fake border blocks shown to specific players.
 */
public final class FakeBorderRegistry {

    /**
     * Maps land ID to the set of fake border blocks for that land.
     */
    private static final ConcurrentMap<Long, Set<FakeBorderBlock>> LAND_MAP = new ConcurrentHashMap<>();

    /**
     * Maps location to the fake border block at that location.
     */
    private static final ConcurrentMap<Location, FakeBorderBlock> LOCATION_MAP = new ConcurrentHashMap<>();

    private FakeBorderRegistry() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Registers a fake border block for a specific viewer and land.
     *
     * @param block Target block.
     */
    public static void add(FakeBorderBlock block) {
        LAND_MAP.computeIfAbsent(block.landId(), k -> ConcurrentHashMap.newKeySet())
                .add(block);
        LOCATION_MAP.put(block.loc(), block);
    }

    /**
     * Retrieves all fake border blocks for a given land.
     *
     * @param land Target land.
     * @return All fake border blocks for a given land.
     */
    public static Set<FakeBorderBlock> getLandBlocks(Land land) {
        return getLandBlocks(land.getUniqueId());
    }

    /**
     * Retrieves all fake border blocks for a given land.
     *
     * @param landId ID of the land.
     * @return All fake border blocks for a given land.
     */
    public static Set<FakeBorderBlock> getLandBlocks(long landId) {
        final Set<FakeBorderBlock> blocks = LAND_MAP.get(landId);
        return blocks != null ? Collections.unmodifiableSet(blocks) : Collections.emptySet();
    }

    /**
     * Retrieves the fake border block at a specific location.
     *
     * @param loc Target location.
     * @return Fake border block at a specific location.
     */
    public static FakeBorderBlock getByLocation(Location loc) {
        return LOCATION_MAP.get(loc);
    }

    /**
     * Removes all fake border blocks for a land and sends block restoration packets to the associated
     * viewers.
     *
     * @param land Land to remove.
     * @return Removed fake border blocks.
     */
    public static Set<FakeBorderBlock> removeLand(Land land) {
        return removeLand(land.getUniqueId());
    }

    /**
     * Removes all fake border blocks for a land and sends block restoration packets to the associated
     * viewers.
     *
     * @param landId ID of the land.
     * @return Removed fake border blocks.
     */
    public static Set<FakeBorderBlock> removeLand(long landId) {
        final Set<FakeBorderBlock> set = LAND_MAP.remove(landId);
        if (set != null) {
            set.forEach(b -> LOCATION_MAP.remove(b.loc()));
        }
        return set == null ? Collections.emptySet() : set;
    }

    /**
     * Removes a specific fake border block for a viewer.
     *
     * @param block Target block.
     * @return Whether the removal succeeded.
     */
    public static boolean remove(FakeBorderBlock block) {
        final boolean removed = LOCATION_MAP.remove(block.loc(), block);
        if (removed) {
            final Set<FakeBorderBlock> landBlocks = LAND_MAP.get(block.landId());
            if (landBlocks != null) {
                landBlocks.remove(block);
                if (landBlocks.isEmpty()) {
                    LAND_MAP.remove(block.landId());
                }
            }
        }
        return removed;
    }

    /**
     * Clears all registered fake border blocks.
     */
    public static void clear() {
        LAND_MAP.clear();
        LOCATION_MAP.clear();
    }

    /**
     * Retrieves all fake border blocks for a specific viewer across all lands.
     *
     * @param viewerId UUID of the viewer.
     * @return All fake border blocks for a specific viewer across all lands.
     */
    public static List<FakeBorderBlock> getViewerBlocks(UUID viewerId) {
        final List<FakeBorderBlock> result = new ArrayList<>();
        LAND_MAP.values().forEach(set -> set.forEach(b -> {
            if (b.viewerId().equals(viewerId)) result.add(b);
        }));
        return result;
    }

    /**
     * Record representing a fake border block shown to a specific viewer.
     *
     * @param loc Target location.
     * @param originalData Original block data to restore.
     * @param landId ID of the land.
     * @param viewerId UUID of the viewer.
     */
    public record FakeBorderBlock(
            Location loc,
            BlockData originalData,
            long landId,
            UUID viewerId
    ) {
        /**
         * Creates a location copy to prevent external modification.
         *
         * @return Location copy to prevent external modification.
         */
        public Location loc() {
            return loc.clone();
        }
    }
}