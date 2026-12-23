package me.tayebyassine.homestead.borders.particles;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.threads.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles particle spawning around claimed region chunks for a specific player.
 */
public final class ChunkParticlesSpawner {

    private static final Map<UUID, TaskHandle> ACTIVE_TASKS = new ConcurrentHashMap<>();
    private static final boolean IS_FOLIA = Homestead.isFolia();

    private final Player player;

    /**
     * Creates a new chunk particles spawner for the given player.
     *
     * @param player the player
     */
    public ChunkParticlesSpawner(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null");
        }
        this.player = player;

        if (Resources.<RegionsFile>get(ResourceType.Regions).isBordersEnabled() && !ACTIVE_TASKS.containsKey(player.getUniqueId())) {
            startRepeatingEffect();
        }
    }

    /**
     * Cancels the active particle task for the given player.
     *
     * @param player the player
     */
    public static void cancelTask(Player player) {
        if (player == null) return;
        TaskHandle task = ACTIVE_TASKS.remove(player.getUniqueId());
        if (task != null) task.cancel();
    }

    /**
     * Checks if a particle task is currently running for the given player.
     *
     * @param player the player
     * @return the result
     */
    public static boolean isTaskRunning(Player player) {
        return player != null && ACTIVE_TASKS.containsKey(player.getUniqueId());
    }

    /**
     * Returns the current task handle for a player, if any.
     *
     * @param player the player
     * @return the task
     */
    public static TaskHandle getTask(Player player) {
        return player != null ? ACTIVE_TASKS.get(player.getUniqueId()) : null;
    }

    /**
     * Spawns border particles for all regions in the player's world.
     */
    public void spawnParticles() {
        Homestead.getInstance().runAsyncTask(() -> {
            for (Region region : RegionManager.getAll()) {
                if (!isRegionInPlayerWorld(region)) {
                    continue;
                }

                spawnParticlesForRegionAsync(region);
            }
        });
    }

    /**
     * Checks if a region has chunks in the player's current world.
     *
     * @param region the region
     * @return the result
     */
    private boolean isRegionInPlayerWorld(Region region) {
        List<RegionChunk> chunks = ChunkManager.getChunksOfRegion(region);
        if (chunks.isEmpty()) return false;
        return player.getWorld().getUID().equals(chunks.getFirst().getWorldId());
    }

    /**
     * Spawns particles for a specific region asynchronously.
     *
     * @param region the region
     */
    private void spawnParticlesForRegionAsync(Region region) {
        region = RegionManager.findRegion(region.getUniqueId());
        if (region == null) return;

        List<RegionChunk> chunks = ChunkManager.getChunksOfRegion(region);
        World world = player.getWorld();
        double yOffset = player.getLocation().getY() + 1;
        DustOptions dustOptions = resolveDustOptions(region);

        for (RegionChunk chunk : chunks) {
            if (!world.getUID().equals(chunk.getWorldId())) continue;

            int chunkX = chunk.getX();
            int chunkZ = chunk.getZ();

            if (IS_FOLIA) {
                Region finalRegion = region;
                world.getChunkAtAsync(chunkX, chunkZ, false)
                        .thenAccept(loadedChunk -> {
                            if (loadedChunk == null) return;
                            player.getScheduler().run(
                                    Homestead.getInstance(),
                                    t -> spawnParticlesForChunk(world, finalRegion, chunkX, chunkZ, yOffset, dustOptions),
                                    null
                            );
                        });
            } else {
                if (!world.isChunkLoaded(chunkX, chunkZ)) continue;
                spawnParticlesForChunk(world, region, chunkX, chunkZ, yOffset, dustOptions);
            }
        }
    }

    /**
     * Determines the dust color based on player's relationship to the region.
     *
     * @param region the region
     * @return the result
     */
    private DustOptions resolveDustOptions(Region region) {
        RegionsFile config = Resources.get(ResourceType.Regions);
        float size = config.getDustSize();

        if (region.isOwner(player)) {
            return new DustOptions(config.getDustColor(RegionsFile.DustColorType.OWNER), size);
        } else if (MemberManager.isMemberOfRegion(region, player)) {
            return new DustOptions(config.getDustColor(RegionsFile.DustColorType.MEMBER), size);
        } else {
            return new DustOptions(config.getDustColor(RegionsFile.DustColorType.VISITOR), size);
        }
    }

    /**
     * Spawns particles for all four edges of a chunk.
     *
     * @param world the world
     * @param region the region
     * @param chunkX the chunk x
     * @param chunkZ the chunk z
     * @param yOffset the y offset
     * @param dustOptions the dust options
     */
    private void spawnParticlesForChunk(
            World world, Region region,
            int chunkX, int chunkZ,
            double yOffset, DustOptions dustOptions
    ) {
        int minX = chunkX * 16;
        int minZ = chunkZ * 16;

        checkAndSpawn(world, region, chunkX, chunkZ - 1, minX, minZ, yOffset, dustOptions, Direction.NORTH);
        checkAndSpawn(world, region, chunkX, chunkZ + 1, minX, minZ + 16, yOffset, dustOptions, Direction.SOUTH);
        checkAndSpawn(world, region, chunkX - 1, chunkZ, minX, minZ, yOffset, dustOptions, Direction.WEST);
        checkAndSpawn(world, region, chunkX + 1, chunkZ, minX + 16, minZ, yOffset, dustOptions, Direction.EAST);
    }

    /**
     * Checks if a neighboring chunk border should have particles and spawns them.
     *
     * @param world the world
     * @param region the region
     * @param neighborChunkX the neighbor chunk x
     * @param neighborChunkZ the neighbor chunk z
     * @param minX the min x
     * @param minZ the min z
     * @param yOffset the y offset
     * @param dustOptions the dust options
     * @param direction the direction
     */
    private void checkAndSpawn(
            World world, Region region,
            int neighborChunkX, int neighborChunkZ,
            int minX, int minZ,
            double yOffset, DustOptions dustOptions,
            Direction direction
    ) {
        if (IS_FOLIA) {
            world.getChunkAtAsync(neighborChunkX, neighborChunkZ, false).thenAccept(neighbor -> {
                if (neighbor == null) return;
                if (ChunkManager.isChunkClaimedByRegion(region, neighbor)) return;

                player.getScheduler().run(
                        Homestead.getInstance(),
                        t -> spawnEdgeParticles(minX, minZ, yOffset, dustOptions, direction),
                        null
                );
            });
        } else {
            if (!world.isChunkLoaded(neighborChunkX, neighborChunkZ)) return;

            Chunk neighbor = world.getChunkAt(neighborChunkX, neighborChunkZ);
            if (ChunkManager.isChunkClaimedByRegion(region, neighbor)) return;

            spawnEdgeParticles(minX, minZ, yOffset, dustOptions, direction);
        }
    }

    /**
     * Spawns dust particles along a chunk edge.
     *
     * @param minX the min x
     * @param minZ the min z
     * @param yOffset the y offset
     * @param dustOptions the dust options
     * @param direction the direction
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
        Homestead instance = Homestead.getInstance();
        TaskHandle task;

        if (IS_FOLIA) {
            var foliaTask = player.getScheduler().runAtFixedRate(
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