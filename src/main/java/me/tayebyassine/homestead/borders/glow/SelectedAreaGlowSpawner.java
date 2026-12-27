package me.tayebyassine.homestead.borders.glow;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Spawns glowing border particles around a player-selected cuboid area.
 */
public final class SelectedAreaGlowSpawner {

    private static final Map<UUID, SelectedAreaGlowSpawner> ACTIVE_SPAWNERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<Entity>> PLAYER_ENTITIES = new ConcurrentHashMap<>();
    private static final ConcurrentMap<UUID, String> LAST_SELECTION_HASH = new ConcurrentHashMap<>();

    private static final boolean IS_FOLIA = Homestead.isFolia();

    private static final String ENTITY_TAG = "homestead_border_glow";
    private static final BlockData CHAIN_X;
    private static final BlockData CHAIN_Y;
    private static final BlockData CHAIN_Z;
    private static final BlockData CORNER_BLOCK;

    static {
        CHAIN_X = Bukkit.createBlockData("minecraft:iron_chain[axis=x]");
        CHAIN_Y = Bukkit.createBlockData("minecraft:iron_chain[axis=y]");
        CHAIN_Z = Bukkit.createBlockData("minecraft:iron_chain[axis=z]");
        CORNER_BLOCK = Bukkit.createBlockData("minecraft:copper_grate");
    }

    private final Player player;
    private TaskHandle task;
    private volatile SeBlock firstBlock;
    private volatile SeBlock secondBlock;

    /**
     * Creates a new selection area glow spawner using Bukkit blocks.
     *
     * @param player Target player.
     * @param firstBlock First corner block.
     * @param secondBlock Second corner block.
     */
    public SelectedAreaGlowSpawner(Player player, org.bukkit.block.Block firstBlock, org.bukkit.block.Block secondBlock) {
        this(player, new SeBlock(firstBlock), new SeBlock(secondBlock));
    }

    /**
     * Creates a new selection area glow spawner.
     *
     * @param player Target player.
     * @param firstBlock First corner block.
     * @param secondBlock Second corner block.
     */
    public SelectedAreaGlowSpawner(@NotNull Player player, SeBlock firstBlock, SeBlock secondBlock) {
        this.player = player;
        this.firstBlock = firstBlock;
        this.secondBlock = secondBlock;

        if (Resources.<LandsFile>get(ResourceType.Lands).isBordersEnabled()) {
            final SelectedAreaGlowSpawner existing = ACTIVE_SPAWNERS.get(player.getUniqueId());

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
     * Cancels the glow task and removes all spawned entities for the given player.
     *
     * @param player Player to check.
     */
    public static void cancelTask(Player player) {
        if (player == null) return;
        final SelectedAreaGlowSpawner spawner = ACTIVE_SPAWNERS.remove(player.getUniqueId());
        if (spawner != null && spawner.task != null) {
            spawner.task.cancel();
        }
        removePlayerEntities(player.getUniqueId());
        LAST_SELECTION_HASH.remove(player.getUniqueId());
    }

    /**
     * Cancels every running glow task and removes all tracked entities synchronously.
     */
    public static void shutdownAll() {
        for (SelectedAreaGlowSpawner spawner : new ArrayList<>(ACTIVE_SPAWNERS.values())) {
            if (spawner.task != null) {
                spawner.task.cancel();
            }
        }
        ACTIVE_SPAWNERS.clear();

        for (UUID playerId : new ArrayList<>(PLAYER_ENTITIES.keySet())) {
            LAST_SELECTION_HASH.remove(playerId);
            GlowEntityCleanup.removeTagged(PLAYER_ENTITIES.remove(playerId));
        }
    }

    /**
     * Checks if a glow task is currently running for the given player.
     *
     * @param player Player to check.
     * @return Whether a glow task is currently running for the given player.
     */
    public static boolean isTaskRunning(Player player) {
        return player != null && ACTIVE_SPAWNERS.containsKey(player.getUniqueId());
    }

    /**
     * Hides every other player's border markers from the given viewer.
     *
     * @param viewer Player who views the border.
     */
    public static void hideForeignTo(Player viewer) {
        if (viewer == null || Homestead.getInstance() == null) return;

        for (Map.Entry<UUID, Set<Entity>> entry : PLAYER_ENTITIES.entrySet()) {
            if (entry.getKey().equals(viewer.getUniqueId())) continue;

            for (Entity entity : entry.getValue()) {
                try {
                    if (entity != null && entity.isValid()) {
                        viewer.hideEntity(Homestead.getInstance(), entity);
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }

    /**
     * Returns the active spawner for the given player, if any.
     *
     * @param player Target player.
     * @return Active spawner for the given player, if any.
     */
    public static SelectedAreaGlowSpawner getSpawner(Player player) {
        return player != null ? ACTIVE_SPAWNERS.get(player.getUniqueId()) : null;
    }

    /**
     * Updates the selection bounds for an existing spawner.
     *
     * @param player Target player.
     * @param firstBlock First corner block.
     * @param secondBlock Second corner block.
     */
    public static void updateSelection(Player player, SeBlock firstBlock, SeBlock secondBlock) {
        final SelectedAreaGlowSpawner spawner = getSpawner(player);
        if (spawner != null) {
            spawner.firstBlock = firstBlock;
            spawner.secondBlock = secondBlock;
        }
    }

    /**
     * Maps a RGB color to the closest Minecraft ChatColor.
     *
     * @param color Color to use.
     * @return Closest chat color.
     */
    private static org.bukkit.ChatColor getClosestChatColor(Color color) {
        final int r = color.getRed();
        final int g = color.getGreen();
        final int b = color.getBlue();

        if (r > 200 && g < 100 && b < 100) return org.bukkit.ChatColor.RED;
        if (r < 100 && g > 200 && b < 100) return org.bukkit.ChatColor.GREEN;
        if (r < 100 && g < 100 && b > 200) return org.bukkit.ChatColor.BLUE;
        if (r > 200 && g > 200 && b < 100) return org.bukkit.ChatColor.YELLOW;
        if (r > 200 && g < 100 && b > 200) return org.bukkit.ChatColor.LIGHT_PURPLE;
        if (r < 100 && g > 200 && b > 200) return org.bukkit.ChatColor.AQUA;
        if (r > 200 && g > 100 && b < 100) return org.bukkit.ChatColor.GOLD;
        if (r > 200 && g > 200 && b > 200) return org.bukkit.ChatColor.WHITE;
        if (r < 100 && g < 100 && b < 100) return org.bukkit.ChatColor.BLACK;

        return org.bukkit.ChatColor.WHITE;
    }

    /**
     * Removes all border entities for a player.
     *
     * @param playerId UUID of the player.
     */
    private static void removePlayerEntities(UUID playerId) {
        final Set<Entity> entities = PLAYER_ENTITIES.remove(playerId);
        if (entities != null && !entities.isEmpty()) {
            final Runnable removeTask = () -> {
                for (Entity e : entities) {
                    if (e != null && e.isValid()) {
                        e.remove();
                    }
                }
            };

            if (IS_FOLIA) {
                final Player target = Bukkit.getOnlinePlayers().stream()
                        .filter(p -> p.getUniqueId().equals(playerId))
                        .findFirst()
                        .orElse(null);

                if (target != null) {
                    target.getScheduler().run(Homestead.getInstance(), t -> removeTask.run(), null);
                } else {
                    for (Entity e : entities) {
                        if (e == null) continue;

                        e.getScheduler().run(Homestead.getInstance(), t -> {
                            if (e.isValid()) e.remove();
                        }, null);
                    }
                }
            } else {
                Bukkit.getScheduler().runTask(Homestead.getInstance(), removeTask);
            }
        }
    }

    /**
     * Spawns or refreshes the glowing cuboid border for the current selection.
     */
    public void spawnGlow() {
        final SeBlock fb = this.firstBlock;
        final SeBlock sb = this.secondBlock;

        if (fb == null || sb == null) return;
        if (!fb.getWorld().equals(sb.getWorld())) return;

        final String selectionHash = fb.getX() + "," + fb.getY() + "," + fb.getZ() + "|" +
                sb.getX() + "," + sb.getY() + "," + sb.getZ();
        final String lastHash = LAST_SELECTION_HASH.get(player.getUniqueId());

        if (lastHash != null && lastHash.equals(selectionHash)) {
            refreshExistingEntities();
            return;
        }
        LAST_SELECTION_HASH.put(player.getUniqueId(), selectionHash);

        final List<MarkerData> markers = new ArrayList<>();

        removePlayerEntities(player.getUniqueId());

        final int minX = Math.min(fb.getX(), sb.getX());
        final int minY = Math.min(fb.getY(), sb.getY());
        final int minZ = Math.min(fb.getZ(), sb.getZ());
        final int maxX = Math.max(fb.getX(), sb.getX());
        final int maxY = Math.max(fb.getY(), sb.getY());
        final int maxZ = Math.max(fb.getZ(), sb.getZ());

        final Color color = Resources.<LandsFile>get(ResourceType.Lands).getDustColor(LandsFile.DustColorType.SUBSET_AREA);

        addCuboidEdges(minX, minY, minZ, maxX, maxY, maxZ, color, markers);
        addCuboidCorners(minX, minY, minZ, maxX, maxY, maxZ, color, markers);

        if (!markers.isEmpty()) {
            scheduleMarkerSpawn(markers);
        }
    }

    /**
     * Adds chain markers for all 12 edges of a cuboid to the marker list.
     *
     * @param minX Minimum X coordinate.
     * @param minY Minimum Y coordinate.
     * @param minZ Minimum Z coordinate.
     * @param maxX Maximum X coordinate.
     * @param maxY Maximum Y coordinate.
     * @param maxZ Maximum Z coordinate.
     * @param color Color to use.
     * @param markers List that receives the markers.
     */
    private void addCuboidEdges(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Color color, List<MarkerData> markers) {
        for (int x = minX + 1; x < maxX; x++) {
            markers.add(new MarkerData(x, minY, minZ, color, CHAIN_X));
            markers.add(new MarkerData(x, minY, maxZ, color, CHAIN_X));
            markers.add(new MarkerData(x, maxY, minZ, color, CHAIN_X));
            markers.add(new MarkerData(x, maxY, maxZ, color, CHAIN_X));
        }

        for (int y = minY + 1; y < maxY; y++) {
            markers.add(new MarkerData(minX, y, minZ, color, CHAIN_Y));
            markers.add(new MarkerData(minX, y, maxZ, color, CHAIN_Y));
            markers.add(new MarkerData(maxX, y, minZ, color, CHAIN_Y));
            markers.add(new MarkerData(maxX, y, maxZ, color, CHAIN_Y));
        }

        for (int z = minZ + 1; z < maxZ; z++) {
            markers.add(new MarkerData(minX, minY, z, color, CHAIN_Z));
            markers.add(new MarkerData(maxX, minY, z, color, CHAIN_Z));
            markers.add(new MarkerData(minX, maxY, z, color, CHAIN_Z));
            markers.add(new MarkerData(maxX, maxY, z, color, CHAIN_Z));
        }
    }

    /**
     * Adds corner markers for all 8 corners of a cuboid to the marker list.
     *
     * @param minX Minimum X coordinate.
     * @param minY Minimum Y coordinate.
     * @param minZ Minimum Z coordinate.
     * @param maxX Maximum X coordinate.
     * @param maxY Maximum Y coordinate.
     * @param maxZ Maximum Z coordinate.
     * @param color Color to use.
     * @param markers List that receives the markers.
     */
    private void addCuboidCorners(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Color color, List<MarkerData> markers) {
        markers.add(new MarkerData(minX, minY, minZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(minX, minY, maxZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(maxX, minY, minZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(maxX, minY, maxZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(minX, maxY, minZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(minX, maxY, maxZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(maxX, maxY, minZ, color, CORNER_BLOCK));
        markers.add(new MarkerData(maxX, maxY, maxZ, color, CORNER_BLOCK));
    }

    /**
     * Refreshes the glowing effect on all existing border entities for this player.
     */
    private void refreshExistingEntities() {
        final Set<Entity> entities = PLAYER_ENTITIES.get(player.getUniqueId());
        if (entities == null) return;

        final Runnable refreshTask = () -> {
            boolean missing = false;

            for (Entity entity : entities) {
                if (entity != null && entity.isValid()) {
                    entity.setGlowing(true);
                } else {
                    missing = true;
                }
            }

            if (missing) {
                LAST_SELECTION_HASH.remove(player.getUniqueId());
            }
        };

        if (IS_FOLIA) {
            player.getScheduler().run(Homestead.getInstance(), t -> refreshTask.run(), null);
        } else {
            Bukkit.getScheduler().runTask(Homestead.getInstance(), refreshTask);
        }
    }

    /**
     * Schedules spawning of all border markers on the main thread.
     *
     * @param markers List that receives the markers.
     */
    private void scheduleMarkerSpawn(List<MarkerData> markers) {
        removePlayerEntities(player.getUniqueId());

        final Runnable spawnTask = () -> {
            for (MarkerData data : markers) {
                spawnMarker(player.getWorld(), data.x, data.y, data.z, data.color, data.blockData);
            }
        };

        if (IS_FOLIA) {
            player.getScheduler().run(Homestead.getInstance(), t -> spawnTask.run(), null);
        } else {
            Bukkit.getScheduler().runTask(Homestead.getInstance(), spawnTask);
        }
    }

    /**
     * Spawns a single glowing block display marker at the given position.
     *
     * @param world Target world.
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     * @param color Color to use.
     * @param blockData Block data to apply.
     */
    private void spawnMarker(World world, double x, double y, double z, Color color, BlockData blockData) {
        final Location loc = new Location(world, x, y, z);
        final BlockDisplay display = world.spawn(loc, BlockDisplay.class, entity -> {
            final BlockDisplay bd = entity;
            bd.setBlock(blockData);
            bd.setInvisible(true);
            bd.setInvulnerable(true);
            bd.setGravity(false);
            bd.setSilent(true);
            bd.setGlowing(true);
            bd.setPersistent(false);

            bd.getPersistentDataContainer().set(
                    new org.bukkit.NamespacedKey(Homestead.getInstance(), ENTITY_TAG),
                    PersistentDataType.BYTE, (byte) 1
            );
            GlowEntityCleanup.tagViewer(bd, player.getUniqueId());

            applyGlowColor(bd, color);
        });

        GlowEntityCleanup.hideFromEveryoneBut(display, player.getUniqueId());

        PLAYER_ENTITIES.computeIfAbsent(player.getUniqueId(), k -> ConcurrentHashMap.newKeySet())
                .add(display);
    }

    /**
     * Applies a glow color to an entity using scoreboard teams.
     *
     * @param entity Target entity.
     * @param color Color to use.
     */
    private void applyGlowColor(Entity entity, Color color) {
        final org.bukkit.scoreboard.Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        final String teamName = "homestead_glow_" + color.asRGB();

        org.bukkit.scoreboard.Team team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
            team.setColor(getClosestChatColor(color));
            team.setOption(org.bukkit.scoreboard.Team.Option.COLLISION_RULE, org.bukkit.scoreboard.Team.OptionStatus.NEVER);
            team.setOption(org.bukkit.scoreboard.Team.Option.NAME_TAG_VISIBILITY, org.bukkit.scoreboard.Team.OptionStatus.NEVER);
        }

        team.addEntity(entity);
    }

    /**
     * Starts the repeating border glow effect task.
     */
    private void startRepeatingEffect() {
        final Homestead instance = Homestead.getInstance();

        if (IS_FOLIA) {
            final var foliaTask = player.getScheduler().runAtFixedRate(
                    instance,
                    t -> spawnGlow(),
                    () -> cancelTask(player),
                    1L,
                    20L
            );
            task = foliaTask != null ? new TaskHandle(foliaTask) : null;
        } else {
            task = new TaskHandle(
                    Bukkit.getScheduler().runTaskTimer(instance, this::spawnGlow, 0L, 20L)
            );
        }

        if (task == null) {
            ACTIVE_SPAWNERS.remove(player.getUniqueId());
            return;
        }

        instance.runAsyncTaskLater(() -> cancelTask(player), 60);
    }

    /**
     * Data for a single border marker to spawn. Contains position, color, and block data
     * (chain or corner).
     *
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     * @param color Color to use.
     * @param blockData Block data to apply.
     */
    private record MarkerData(double x, double y, double z, Color color, BlockData blockData) {
    }
}
