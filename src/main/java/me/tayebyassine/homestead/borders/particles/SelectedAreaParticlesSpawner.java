package me.tayebyassine.homestead.borders.particles;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles particle spawning around a selected cuboid area for a specific player. Visualizes a
 * selection by spawning dust particles along all twelve edges of the cuboid defined by two corner
 * blocks.
 */
public final class SelectedAreaParticlesSpawner {

    private static final Map<UUID, SelectedAreaParticlesSpawner> ACTIVE_SPAWNERS = new ConcurrentHashMap<>();

    private final Player player;
    private TaskHandle task;
    private volatile SeBlock firstBlock;
    private volatile SeBlock secondBlock;

    /**
     * Creates or updates the particle spawner for the given player using raw {@link Block} corners.
     *
     * @param player Target player.
     * @param firstBlock First corner block.
     * @param secondBlock Second corner block.
     */
    public SelectedAreaParticlesSpawner(@NotNull Player player, Block firstBlock, Block secondBlock) {
        this(player, new SeBlock(firstBlock), new SeBlock(secondBlock));
    }

    /**
     * Creates or updates the particle spawner for the given player using {@link SeBlock} corners
     * (serializable block positions).
     *
     * @param player Target player.
     * @param firstBlock First corner block.
     * @param secondBlock Second corner block.
     */
    public SelectedAreaParticlesSpawner(@NotNull Player player, SeBlock firstBlock, SeBlock secondBlock) {
        this.player = player;
        this.firstBlock = firstBlock;
        this.secondBlock = secondBlock;

        if (Resources.<LandsFile>get(ResourceType.Lands).isBordersEnabled()) {
            final SelectedAreaParticlesSpawner existing = ACTIVE_SPAWNERS.get(player.getUniqueId());

            if (existing != null) {
                existing.firstBlock = firstBlock;
                existing.secondBlock = secondBlock;
            } else {
                ACTIVE_SPAWNERS.put(player.getUniqueId(), this);
                startRepeatingEffect();
            }
        }
    }

    /**
     * Cancels the particle task for the given player.
     *
     * @param player Player to check.
     */
    public static void cancelTask(Player player) {
        if (player == null) return;
        final SelectedAreaParticlesSpawner spawner = ACTIVE_SPAWNERS.remove(player.getUniqueId());
        if (spawner != null && spawner.task != null) {
            spawner.task.cancel();
        }
    }

    /**
     * Checks if a particle task is currently running for the given player.
     *
     * @param player Player to check.
     * @return Whether a particle task is currently running for the given player.
     */
    public static boolean isTaskRunning(Player player) {
        return player != null && ACTIVE_SPAWNERS.containsKey(player.getUniqueId());
    }

    /**
     * Returns the current spawner instance for a player, if any.
     *
     * @param player Target player.
     * @return Current spawner instance for a player, if any.
     */
    public static SelectedAreaParticlesSpawner getSpawner(Player player) {
        return player != null ? ACTIVE_SPAWNERS.get(player.getUniqueId()) : null;
    }

    /**
     * Updates the selection corners for an existing spawner.
     *
     * @param player Target player.
     * @param firstBlock First corner block.
     * @param secondBlock Second corner block.
     */
    public static void updateSelection(Player player, SeBlock firstBlock, SeBlock secondBlock) {
        final SelectedAreaParticlesSpawner spawner = getSpawner(player);
        if (spawner != null) {
            spawner.firstBlock = firstBlock;
            spawner.secondBlock = secondBlock;
        }
    }

    /**
     * Spawns dust particles along all twelve edges of the selected cuboid.
     */
    public void spawnParticles() {
        final SeBlock fb = this.firstBlock;
        final SeBlock sb = this.secondBlock;

        if (fb == null || sb == null) return;
        if (!fb.getWorld().equals(sb.getWorld())) return;

        final int minX = Math.min(fb.getX(), sb.getX());
        final int minY = Math.min(fb.getY(), sb.getY());
        final int minZ = Math.min(fb.getZ(), sb.getZ());
        final int maxX = Math.max(fb.getX(), sb.getX());
        final int maxY = Math.max(fb.getY(), sb.getY());
        final int maxZ = Math.max(fb.getZ(), sb.getZ());

        final DustOptions dustOptions = new DustOptions(
                Resources.<LandsFile>get(ResourceType.Lands).getDustColor(LandsFile.DustColorType.SUBSET_AREA),
                Resources.<LandsFile>get(ResourceType.Lands).getDustSize()
        );

        // Bottom and top edges along X (4 edges)
        for (int x = minX; x <= maxX; x++) {
            spawnDustParticle(x, minY, minZ, dustOptions);
            spawnDustParticle(x, minY, maxZ, dustOptions);
            spawnDustParticle(x, maxY, minZ, dustOptions);
            spawnDustParticle(x, maxY, maxZ, dustOptions);
        }

        // Vertical edges along Y (4 edges)
        for (int y = minY; y <= maxY; y++) {
            spawnDustParticle(minX, y, minZ, dustOptions);
            spawnDustParticle(minX, y, maxZ, dustOptions);
            spawnDustParticle(maxX, y, minZ, dustOptions);
            spawnDustParticle(maxX, y, maxZ, dustOptions);
        }

        // Bottom and top edges along Z (4 edges)
        for (int z = minZ; z <= maxZ; z++) {
            spawnDustParticle(minX, minY, z, dustOptions);
            spawnDustParticle(maxX, minY, z, dustOptions);
            spawnDustParticle(minX, maxY, z, dustOptions);
            spawnDustParticle(maxX, maxY, z, dustOptions);
        }
    }

    /**
     * Spawns a single dust particle at the given block coordinates.
     *
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     * @param dustOptions Dust particle options.
     */
    private void spawnDustParticle(int x, int y, int z, DustOptions dustOptions) {
        final Location location = new Location(player.getWorld(), x + 0.5, y + 0.5, z + 0.5);
        player.spawnParticle(Particle.DUST, location, 1, dustOptions);
    }

    /**
     * Starts the repeating particle task with auto-timeout.
     */
    private void startRepeatingEffect() {
        final Homestead instance = Homestead.getInstance();

        if (Homestead.isFolia()) {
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

        if (task == null) {
            ACTIVE_SPAWNERS.remove(player.getUniqueId());
            return;
        }

        instance.runAsyncTaskLater(() -> cancelTask(player), 60); // 1 minute timeout
    }
}