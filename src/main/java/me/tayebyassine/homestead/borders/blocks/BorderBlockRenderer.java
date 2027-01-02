package me.tayebyassine.homestead.borders.blocks;

import com.google.common.collect.Sets;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Renders land borders using fake block changes sent to individual players.
 */
public final class BorderBlockRenderer {

    private BorderBlockRenderer() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Shows land borders to a player by sending fake block changes.
     *
     * @param player Target player.
     * @param land Target land.
     */
    public static void show(@NotNull Player player, @NotNull Land land) {
        removeAll(player);

        final Set<FakeBorderRegistry.FakeBorderBlock> batch = Sets.newConcurrentHashSet();
        final World world = player.getWorld();
        final Material borderMat = ChunkBorder.getBlockType();

        if (land.isArea()) {
            for (Area area : AreaManager.getAreasOfLand(land)) {
                if (!world.getUID().equals(area.getWorldId())) continue;

                final int minX = area.getMinX();
                final int minZ = area.getMinZ();
                final int maxX = area.getMaxX();
                final int maxZ = area.getMaxZ();

                for (int x = minX; x <= maxX; x++) {
                    addBorderBlock(batch, player, land, world, x, minZ, borderMat);
                    addBorderBlock(batch, player, land, world, x, maxZ, borderMat);
                }

                for (int z = minZ + 1; z < maxZ; z++) {
                    addBorderBlock(batch, player, land, world, minX, z, borderMat);
                    addBorderBlock(batch, player, land, world, maxX, z, borderMat);
                }
            }

            batch.forEach(FakeBorderRegistry::add);
            return;
        }

        for (Chunk sc : ChunkManager.getChunksOfLand(land)) {
            if (!world.getUID().equals(sc.getWorldId())) continue;

            final int cx = sc.getX();
            final int cz = sc.getZ();

            if (isChunkNotInLand(land, world, cx, cz - 1)) {
                addBorderColumn(batch, player, land, world, cx, cz, Direction.NORTH, borderMat);
            }
            if (isChunkNotInLand(land, world, cx, cz + 1)) {
                addBorderColumn(batch, player, land, world, cx, cz, Direction.SOUTH, borderMat);
            }
            if (isChunkNotInLand(land, world, cx - 1, cz)) {
                addBorderColumn(batch, player, land, world, cx, cz, Direction.WEST, borderMat);
            }
            if (isChunkNotInLand(land, world, cx + 1, cz)) {
                addBorderColumn(batch, player, land, world, cx, cz, Direction.EAST, borderMat);
            }
        }

        batch.forEach(FakeBorderRegistry::add);
    }

    /**
     * Removes all fake border blocks shown to a specific player.
     *
     * @param player Player to remove.
     */
    public static void removeAll(Player player) {
        if (player == null) return;

        final UUID viewer = player.getUniqueId();
        final List<FakeBorderRegistry.FakeBorderBlock> toRemove = FakeBorderRegistry.getViewerBlocks(viewer);

        toRemove.forEach(b -> player.sendBlockChange(b.loc(), b.originalData()));

        toRemove.forEach(FakeBorderRegistry::remove);
    }

    /**
     * Removes all fake border blocks for a specific land.
     *
     * @param land Land to remove.
     */
    public static void removeLand(Land land) {
        removeLand(land.getUniqueId());
    }

    /**
     * Removes all fake border blocks for a specific land.
     *
     * @param landId ID of the land.
     */
    public static void removeLand(long landId) {
        final Set<FakeBorderRegistry.FakeBorderBlock> blocks = FakeBorderRegistry.removeLand(landId);
        blocks.forEach(b -> {
            final Player viewer = Bukkit.getPlayer(b.viewerId());
            if (viewer != null && viewer.isOnline()) {
                viewer.sendBlockChange(b.loc(), b.originalData());
            }
        });
    }

    /**
     * Checks if a chunk at the given coordinates is NOT claimed by the specified land.
     *
     * @param land Target land.
     * @param world Target world.
     * @param cx Chunk X coordinate.
     * @param cz Chunk Z coordinate.
     * @return Whether a chunk at the given coordinates is NOT claimed by the specified land.
     */
    private static boolean isChunkNotInLand(Land land, World world, int cx, int cz) {
        return !ChunkManager.isChunkClaimedByLand(
                land.getUniqueId(),
                ChunkManager.getFromLocation(world, cx, cz)
        );
    }

    /**
     * Adds a single border block at the highest surface of the given block column.
     *
     * @param batch Batch that receives the border blocks.
     * @param player Player to add.
     * @param land Target land.
     * @param world Target world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @param borderMat Border material.
     */
    private static void addBorderBlock(
            Set<FakeBorderRegistry.FakeBorderBlock> batch,
            Player player,
            Land land,
            World world,
            int x, int z,
            Material borderMat
    ) {
        final BlockData fakeData = borderMat.createBlockData();
        final int y = world.getHighestBlockYAt(x, z);
        final Location loc = new Location(world, x, y, z);
        final BlockData original = loc.getBlock().getBlockData();

        player.sendBlockChange(loc, fakeData);

        batch.add(new FakeBorderRegistry.FakeBorderBlock(
                loc, original, land.getUniqueId(), player.getUniqueId()
        ));
    }

    /**
     * Adds a vertical column of border blocks along a chunk edge.
     *
     * @param batch Batch that receives the border blocks.
     * @param player Player to add.
     * @param land Target land.
     * @param world Target world.
     * @param cx Chunk X coordinate.
     * @param cz Chunk Z coordinate.
     * @param dir Direction of the edge.
     * @param borderMat Border material.
     */
    private static void addBorderColumn(
            Set<FakeBorderRegistry.FakeBorderBlock> batch,
            Player player,
            Land land,
            World world,
            int cx, int cz,
            Direction dir,
            Material borderMat
    ) {
        final int baseX = cx << 4;
        final int baseZ = cz << 4;

        final int startX, startZ, stepX, stepZ;

        switch (dir) {
            case NORTH -> {
                startX = baseX;
                startZ = baseZ;
                stepX = 1;
                stepZ = 0;
            }
            case SOUTH -> {
                startX = baseX;
                startZ = baseZ + 15;
                stepX = 1;
                stepZ = 0;
            }
            case WEST -> {
                startX = baseX;
                startZ = baseZ;
                stepX = 0;
                stepZ = 1;
            }
            case EAST -> {
                startX = baseX + 15;
                startZ = baseZ;
                stepX = 0;
                stepZ = 1;
            }
            default -> throw new IllegalStateException("Unexpected direction: " + dir);
        }

        final BlockData fakeData = borderMat.createBlockData();

        for (int i = 0; i < 16; i++) {
            final int x = startX + i * stepX;
            final int z = startZ + i * stepZ;
            final int y = world.getHighestBlockYAt(x, z);

            final Location loc = new Location(world, x, y, z);
            final BlockData original = loc.getBlock().getBlockData();

            player.sendBlockChange(loc, fakeData);

            batch.add(new FakeBorderRegistry.FakeBorderBlock(
                    loc, original, land.getUniqueId(), player.getUniqueId()
            ));
        }
    }

    /**
     * Cardinal directions for chunk border rendering.
     */
    private enum Direction {NORTH, SOUTH, EAST, WEST}
}