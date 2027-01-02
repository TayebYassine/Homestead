package me.tayebyassine.homestead.borders.particles;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles particle spawning around claimed land chunks or areas for a specific player.
 */
public final class ClaimParticlesSpawner {

    private static final Map<UUID, TaskHandle> ACTIVE_TASKS = new ConcurrentHashMap<>();
    private static final boolean IS_FOLIA = Homestead.isFolia();

    private final Player player;

    /**
     * Creates a new area particles spawner for the given player.
     *
     * @param player Target player.
     */
    public ClaimParticlesSpawner(@NotNull Player player) {
        this.player = player;

        if (Resources.<LandsFile>get(ResourceType.Lands).isBordersEnabled() && !ACTIVE_TASKS.containsKey(player.getUniqueId())) {
            startRepeatingEffect();
        }
    }

    /**
     * Cancels the active particle task for the given player.
     *
     * @param player Player to check.
     */
    public static void cancelTask(Player player) {
        if (player == null) return;
        final TaskHandle task = ACTIVE_TASKS.remove(player.getUniqueId());
        if (task != null) task.cancel();
    }

    /**
     * Checks if a particle task is currently running for the given player.
     *
     * @param player Player to check.
     * @return Whether a particle task is currently running for the given player.
     */
    public static boolean isTaskRunning(Player player) {
        return player != null && ACTIVE_TASKS.containsKey(player.getUniqueId());
    }

    /**
     * Returns the current task handle for a player, if any.
     *
     * @param player Target player.
     * @return Current task handle for a player, if any.
     */
    public static TaskHandle getTask(Player player) {
        return player != null ? ACTIVE_TASKS.get(player.getUniqueId()) : null;
    }

    /**
     * Spawns border particles for all lands in the player's world.
     */
    public void spawnParticles() {
        Homestead.getInstance().runAsyncTask(() -> {
            for (Land land : LandManager.getAll()) {
                if (!isLandInPlayerWorld(land)) {
                    continue;
                }

                if (land.isArea()) {
                    spawnAreaParticlesAsync(land);
                } else {
                    spawnParticlesForLandAsync(land);
                }
            }
        });
    }

    /**
     * Checks if a land has chunks in the player's current world.
     *
     * @param land Target land.
     * @return Whether a land has chunks in the player's current world.
     */
    private boolean isLandInPlayerWorld(Land land) {
        final UUID worldId = player.getWorld().getUID();

        if (land.isArea()) {
            for (Area area : AreaManager.getAreasOfLand(land)) {
                if (worldId.equals(area.getWorldId())) return true;
            }
            return false;
        }

        final List<Chunk> chunks = ChunkManager.getChunksOfLand(land);
        if (chunks.isEmpty()) return false;
        return worldId.equals(chunks.getFirst().getWorldId());
    }

    /**
     * Spawns particles for every area of a land in the player's world.
     *
     * @param land Target land.
     */
    private void spawnAreaParticlesAsync(Land land) {
        final Land current = LandManager.findLand(land.getUniqueId());
        if (current == null) return;

        final UUID worldId = player.getWorld().getUID();
        final double yOffset = player.getLocation().getY() + 1;
        final DustOptions dustOptions = resolveDustOptions(current);

        for (Area area : AreaManager.getAreasOfLand(current)) {
            if (!worldId.equals(area.getWorldId())) continue;

            final Runnable spawn = () -> spawnAreaParticles(
                    area.getMinX(), area.getMinZ(), area.getMaxX(), area.getMaxZ(), yOffset, dustOptions
            );

            if (IS_FOLIA) {
                player.getScheduler().run(Homestead.getInstance(), t -> spawn.run(), null);
            } else {
                spawn.run();
            }
        }
    }

    /**
     * Spawns dust particles along the four edges of an area.
     *
     * @param minX Minimum X coordinate.
     * @param minZ Minimum Z coordinate.
     * @param maxX Maximum X coordinate.
     * @param maxZ Maximum Z coordinate.
     * @param yOffset Vertical offset.
     * @param dustOptions Dust particle options.
     */
    private void spawnAreaParticles(
            int minX, int minZ, int maxX, int maxZ,
            double yOffset, DustOptions dustOptions
    ) {
        for (int x = minX; x <= maxX; x++) {
            player.spawnParticle(Particle.DUST, x + 0.5, yOffset, minZ + 0.5, 1, dustOptions);
            player.spawnParticle(Particle.DUST, x + 0.5, yOffset, maxZ + 0.5, 1, dustOptions);
        }

        for (int z = minZ + 1; z < maxZ; z++) {
            player.spawnParticle(Particle.DUST, minX + 0.5, yOffset, z + 0.5, 1, dustOptions);
            player.spawnParticle(Particle.DUST, maxX + 0.5, yOffset, z + 0.5, 1, dustOptions);
        }
    }

    /**
     * Spawns particles for a specific land asynchronously.
     *
     * @param land Target land.
     */
    private void spawnParticlesForLandAsync(Land land) {
        land = LandManager.findLand(land.getUniqueId());
        if (land == null) return;

        final List<Chunk> chunks = ChunkManager.getChunksOfLand(land);
        final World world = player.getWorld();
        final double yOffset = player.getLocation().getY() + 1;
        final DustOptions dustOptions = resolveDustOptions(land);

        for (Chunk chunk : chunks) {
            if (!world.getUID().equals(chunk.getWorldId())) continue;

            final int chunkX = chunk.getX();
            final int chunkZ = chunk.getZ();

            if (IS_FOLIA) {
                final Land finalLand = land;
                world.getChunkAtAsync(chunkX, chunkZ, false)
                        .thenAccept(loadedChunk -> {
                            if (loadedChunk == null) return;
                            player.getScheduler().run(
                                    Homestead.getInstance(),
                                    t -> spawnParticlesForChunk(world, finalLand, chunkX, chunkZ, yOffset, dustOptions),
                                    null
                            );
                        });
            } else {
                if (!world.isChunkLoaded(chunkX, chunkZ)) continue;
                spawnParticlesForChunk(world, land, chunkX, chunkZ, yOffset, dustOptions);
            }
        }
    }

    /**
     * Determines the dust color based on player's relationship to the land.
     *
     * @param land Target land.
     * @return Dust color based on player's relationship to the land.
     */
    private DustOptions resolveDustOptions(Land land) {
        final LandsFile config = Resources.get(ResourceType.Lands);
        final float size = config.getDustSize();

        if (land.isOwner(player)) {
            return new DustOptions(config.getDustColor(LandsFile.DustColorType.OWNER), size);
        } else if (MemberManager.isMemberOfLand(land, player)) {
            return new DustOptions(config.getDustColor(LandsFile.DustColorType.MEMBER), size);
        } else {
            return new DustOptions(config.getDustColor(LandsFile.DustColorType.VISITOR), size);
        }
    }

    /**
     * Spawns particles for all four edges of a chunk.
     *
     * @param world Target world.
     * @param land Target land.
     * @param chunkX X coordinate of the chunk.
     * @param chunkZ Z coordinate of the chunk.
     * @param yOffset Vertical offset.
     * @param dustOptions Dust particle options.
     */
    private void spawnParticlesForChunk(
            World world, Land land,
            int chunkX, int chunkZ,
            double yOffset, DustOptions dustOptions
    ) {
        final int minX = chunkX * 16;
        final int minZ = chunkZ * 16;

        checkAndSpawn(world, land, chunkX, chunkZ - 1, minX, minZ, yOffset, dustOptions, Direction.NORTH);
        checkAndSpawn(world, land, chunkX, chunkZ + 1, minX, minZ + 16, yOffset, dustOptions, Direction.SOUTH);
        checkAndSpawn(world, land, chunkX - 1, chunkZ, minX, minZ, yOffset, dustOptions, Direction.WEST);
        checkAndSpawn(world, land, chunkX + 1, chunkZ, minX + 16, minZ, yOffset, dustOptions, Direction.EAST);
    }

    /**
     * Checks if a neighboring chunk border should have particles and spawns them.
     *
     * @param world Target world.
     * @param land Target land.
     * @param neighborChunkX X coordinate of the neighboring chunk.
     * @param neighborChunkZ Z coordinate of the neighboring chunk.
     * @param minX Minimum X coordinate.
     * @param minZ Minimum Z coordinate.
     * @param yOffset Vertical offset.
     * @param dustOptions Dust particle options.
     * @param direction Direction of the edge.
     */
    private void checkAndSpawn(
            World world, Land land,
            int neighborChunkX, int neighborChunkZ,
            int minX, int minZ,
            double yOffset, DustOptions dustOptions,
            Direction direction
    ) {
        if (IS_FOLIA) {
            world.getChunkAtAsync(neighborChunkX, neighborChunkZ, false).thenAccept(neighbor -> {
                if (neighbor == null) return;
                if (ChunkManager.isChunkClaimedByLand(land, neighbor)) return;

                player.getScheduler().run(
                        Homestead.getInstance(),
                        t -> spawnEdgeParticles(minX, minZ, yOffset, dustOptions, direction),
                        null
                );
            });
        } else {
            if (!world.isChunkLoaded(neighborChunkX, neighborChunkZ)) return;

            final org.bukkit.Chunk neighbor = world.getChunkAt(neighborChunkX, neighborChunkZ);
            if (ChunkManager.isChunkClaimedByLand(land, neighbor)) return;

            spawnEdgeParticles(minX, minZ, yOffset, dustOptions, direction);
        }
    }

    /**
     * Spawns dust particles along a chunk edge.
     *
     * @param minX Minimum X coordinate.
     * @param minZ Minimum Z coordinate.
     * @param yOffset Vertical offset.
     * @param dustOptions Dust particle options.
     * @param direction Direction of the edge.
     */
    private void spawnEdgeParticles(int minX, int minZ, double yOffset, DustOptions dustOptions, Direction direction) {
        if (direction == Direction.NORTH || direction == Direction.SOUTH) {
            for (int x = minX; x < minX + 16; x++) {
                player.spawnParticle(Particle.DUST, x + 0.5, yOffset, minZ + 0.5, 1, dustOptions);
            }
        } else {
            for (int z = minZ; z < minZ + 16; z++) {
                player.spawnParticle(Particle.DUST, minX + 0.5, yOffset, z + 0.5, 1, dustOptions);
            }
        }
    }

    /**
     * Starts the repeating particle task with auto-timeout.
     */
    private void startRepeatingEffect() {
        final Homestead instance = Homestead.getInstance();
        final TaskHandle task;

        if (IS_FOLIA) {
            final var foliaTask = player.getScheduler().runAtFixedRate(
                    instance,
                    t -> spawnParticles(),
                    () -> cancelTask(player),
                    1L,
                    20L
            );
            task = foliaTask != null ? new TaskHandle(foliaTask) : null;
        } else {
            task = new TaskHandle(
                    Bukkit.getScheduler().runTaskTimer(instance, this::spawnParticles, 0L, 20L)
            );
        }

        if (task == null) return;

        ACTIVE_TASKS.put(player.getUniqueId(), task);
        instance.runAsyncTaskLater(() -> cancelTask(player), 60 * 3);
    }

    /**
     * Cardinal directions for chunk edges.
     */
    private enum Direction {NORTH, SOUTH, EAST, WEST}
}