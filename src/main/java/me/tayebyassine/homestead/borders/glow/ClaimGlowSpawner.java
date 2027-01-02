package me.tayebyassine.homestead.borders.glow;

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
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Spawns glowing border particles around claimed land chunks or areas for a specific player.
 */
public final class ClaimGlowSpawner {

    private static final Map<UUID, TaskHandle> ACTIVE_TASKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<Entity>> PLAYER_ENTITIES = new ConcurrentHashMap<>();
    private static final ConcurrentMap<UUID, Long> LAST_LAND_HASH = new ConcurrentHashMap<>();

    private static final boolean IS_FOLIA = Homestead.isFolia();

    private static final String ENTITY_TAG = "homestead_border_glow";
    private static final BlockData CHAIN_X;
    private static final BlockData CHAIN_Z;
    private static final BlockData CORNER_BLOCK;

    static {
        CHAIN_X = Bukkit.createBlockData("minecraft:iron_chain[axis=x]");
        CHAIN_Z = Bukkit.createBlockData("minecraft:iron_chain[axis=z]");
        CORNER_BLOCK = Bukkit.createBlockData("minecraft:copper_grate");
    }

    private final Player player;

    /**
     * Creates a new area glow spawner for the given player.
     *
     * @param player Target player.
     */
    public ClaimGlowSpawner(@NotNull Player player) {
        this.player = player;

        if (Resources.<LandsFile>get(ResourceType.Lands).isBordersEnabled() && !ACTIVE_TASKS.containsKey(player.getUniqueId())) {
            startRepeatingEffect();
        }
    }

    /**
     * Cancels the glow task and removes all spawned entities for the given player.
     *
     * @param player Player to check.
     */
    public static void cancelTask(Player player) {
        if (player == null) return;
        final TaskHandle task = ACTIVE_TASKS.remove(player.getUniqueId());
        if (task != null) task.cancel();
        removePlayerEntities(player.getUniqueId());
        LAST_LAND_HASH.remove(player.getUniqueId());
    }

    /**
     * Cancels every running glow task and removes all tracked entities synchronously.
     */
    public static void shutdownAll() {
        for (UUID playerId : new ArrayList<>(ACTIVE_TASKS.keySet())) {
            final TaskHandle task = ACTIVE_TASKS.remove(playerId);
            if (task != null) task.cancel();
            LAST_LAND_HASH.remove(playerId);
        }

        for (UUID playerId : new ArrayList<>(PLAYER_ENTITIES.keySet())) {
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
        return player != null && ACTIVE_TASKS.containsKey(player.getUniqueId());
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
     * Returns the active task handle for the given player, if any.
     *
     * @param player Target player.
     * @return Active task handle for the given player, if any.
     */
    public static TaskHandle getTask(Player player) {
        return player != null ? ACTIVE_TASKS.get(player.getUniqueId()) : null;
    }

    /**
     * Creates a unique 64-bit key from chunk coordinates.
     *
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Unique 64-bit key from chunk coordinates.
     */
    private static long chunkKey(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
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

            if (Homestead.isFolia()) {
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
     * Spawns or refreshes the glowing border for all lands in the player's world.
     */
    public void spawnGlow() {
        Homestead.getInstance().runAsyncTask(() -> {
            final Set<MarkerData> markersToSpawn = new LinkedHashSet<>();

            final long landHash = computeLandHash();
            final Long lastHash = LAST_LAND_HASH.get(player.getUniqueId());

            if (lastHash == null || lastHash != landHash) {
                LAST_LAND_HASH.put(player.getUniqueId(), landHash);

                for (Land land : LandManager.getAll()) {
                    if (!isLandInPlayerWorld(land)) continue;
                    collectMarkersForLand(land, markersToSpawn);
                }
            } else {
                refreshExistingEntities();
                return;
            }

            if (!markersToSpawn.isEmpty()) {
                scheduleMarkerSpawn(markersToSpawn);
            }
        });
    }

    /**
     * Computes a hash of all lands in the player's world for change detection.
     *
     * @return Hash of all lands in the player's world for change detection.
     */
    private long computeLandHash() {
        long hash = 0;
        final UUID worldId = player.getWorld().getUID();

        for (Land land : LandManager.getAll()) {
            if (!isLandInPlayerWorld(land)) continue;

            hash ^= land.getUniqueId() * 31L + land.getWorldFlags() * 17L;

            if (land.isArea()) {
                for (Area area : AreaManager.getAreasOfLand(land)) {
                    if (!worldId.equals(area.getWorldId())) continue;

                    hash ^= area.getUniqueId() * 37L + area.getMinX() * 13L + area.getMinZ() * 7L
                            + area.getMaxX() * 3L + area.getMaxZ();
                }
            }
        }
        return hash;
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
                LAST_LAND_HASH.remove(player.getUniqueId());
            }
        };

        if (IS_FOLIA) {
            player.getScheduler().run(Homestead.getInstance(), t -> refreshTask.run(), null);
        } else {
            Bukkit.getScheduler().runTask(Homestead.getInstance(), refreshTask);
        }
    }

    /**
     * Checks if a land has any chunks in the player's world.
     *
     * @param land Target land.
     * @return Whether a land has any chunks in the player's world.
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
     * Collects all border markers (edges and corners) for a single land.
     *
     * @param land Target land.
     * @param markers List that receives the markers.
     */
    private void collectMarkersForLand(Land land, Set<MarkerData> markers) {
        land = LandManager.findLand(land.getUniqueId());
        if (land == null) return;

        final World world = player.getWorld();
        final Color landColor = resolveGlowColor(land);
        final int yOffset = (int) Math.floor(player.getLocation().getY()) + 1;

        if (land.isArea()) {
            collectAreaMarkers(land, world, yOffset, landColor, markers);
            return;
        }

        final List<Chunk> chunks = ChunkManager.getChunksOfLand(land);

        final Set<Long> landChunkKeys = new HashSet<>();
        for (Chunk rc : chunks) {
            landChunkKeys.add(chunkKey(rc.getX(), rc.getZ()));
        }

        final Set<Edge> exteriorEdges = ConcurrentHashMap.newKeySet();
        final List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (Chunk chunk : chunks) {
            if (!world.getUID().equals(chunk.getWorldId())) continue;

            final int cx = chunk.getX();
            final int cz = chunk.getZ();
            final int minX = cx * 16;
            final int minZ = cz * 16;

            checkAndCollectEdge(world, land, cx, cz - 1, minX, minZ, Direction.NORTH, landChunkKeys, exteriorEdges, futures);
            checkAndCollectEdge(world, land, cx, cz + 1, minX, minZ + 16, Direction.SOUTH, landChunkKeys, exteriorEdges, futures);
            checkAndCollectEdge(world, land, cx - 1, cz, minX, minZ, Direction.WEST, landChunkKeys, exteriorEdges, futures);
            checkAndCollectEdge(world, land, cx + 1, cz, minX + 16, minZ, Direction.EAST, landChunkKeys, exteriorEdges, futures);
        }

        if (IS_FOLIA) {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        }

        final Set<Corner> corners = computeCorners(landChunkKeys, exteriorEdges);

        for (Edge edge : exteriorEdges) {
            addEdgeChains(edge, yOffset, landColor, markers);
        }
        for (Corner corner : corners) {
            markers.add(new MarkerData(corner.x, yOffset, corner.z, landColor, CORNER_BLOCK));
        }
    }

    /**
     * Collects border chains and corners for every area of a land.
     *
     * @param land Target land.
     * @param world Target world.
     * @param yOffset Vertical offset.
     * @param color Color to use.
     * @param markers Set that receives the markers.
     */
    private void collectAreaMarkers(Land land, World world, int yOffset, Color color, Set<MarkerData> markers) {
        for (Area area : AreaManager.getAreasOfLand(land)) {
            if (!world.getUID().equals(area.getWorldId())) continue;

            final int minX = area.getMinX();
            final int minZ = area.getMinZ();
            final int maxX = area.getMaxX();
            final int maxZ = area.getMaxZ();

            for (int x = minX + 1; x < maxX; x++) {
                markers.add(new MarkerData(x, yOffset, minZ, color, CHAIN_X));
                markers.add(new MarkerData(x, yOffset, maxZ, color, CHAIN_X));
            }

            for (int z = minZ + 1; z < maxZ; z++) {
                markers.add(new MarkerData(minX, yOffset, z, color, CHAIN_Z));
                markers.add(new MarkerData(maxX, yOffset, z, color, CHAIN_Z));
            }

            markers.add(new MarkerData(minX, yOffset, minZ, color, CORNER_BLOCK));
            markers.add(new MarkerData(maxX, yOffset, minZ, color, CORNER_BLOCK));
            markers.add(new MarkerData(minX, yOffset, maxZ, color, CORNER_BLOCK));
            markers.add(new MarkerData(maxX, yOffset, maxZ, color, CORNER_BLOCK));
        }
    }

    /**
     * Computes corner positions from exterior edges using connection counting.
     *
     * @param landChunkKeys Encoded keys of the land chunks.
     * @param exteriorEdges Exterior edges of the land.
     * @return Corner positions from exterior edges using connection counting.
     */
    private Set<Corner> computeCorners(Set<Long> landChunkKeys, Set<Edge> exteriorEdges) {
        final Map<CornerKey, Integer> cornerConnectionCount = new HashMap<>();

        for (Edge edge : exteriorEdges) {
            final int minX = edge.minX;
            final int minZ = edge.minZ;

            if (edge.direction == Direction.NORTH || edge.direction == Direction.SOUTH) {
                final CornerKey c1 = new CornerKey(minX, minZ);
                final CornerKey c2 = new CornerKey(minX + 16, minZ);
                cornerConnectionCount.merge(c1, 1, Integer::sum);
                cornerConnectionCount.merge(c2, 1, Integer::sum);
            } else {
                final CornerKey c1 = new CornerKey(minX, minZ);
                final CornerKey c2 = new CornerKey(minX, minZ + 16);
                cornerConnectionCount.merge(c1, 1, Integer::sum);
                cornerConnectionCount.merge(c2, 1, Integer::sum);
            }
        }

        final Set<Corner> corners = new HashSet<>();
        for (Map.Entry<CornerKey, Integer> entry : cornerConnectionCount.entrySet()) {
            if (entry.getValue() >= 2) {
                corners.add(new Corner(entry.getKey().x, entry.getKey().z));
            }
        }
        return corners;
    }

    /**
     * Checks a neighboring chunk and collects the edge if it's an exterior boundary.
     *
     * @param world Target world.
     * @param land Target land.
     * @param neighborChunkX X coordinate of the neighboring chunk.
     * @param neighborChunkZ Z coordinate of the neighboring chunk.
     * @param minX Minimum X coordinate.
     * @param minZ Minimum Z coordinate.
     * @param direction Direction of the edge.
     * @param landChunkKeys Encoded keys of the land chunks.
     * @param exteriorEdges Exterior edges of the land.
     * @param futures Futures to wait for.
     */
    private void checkAndCollectEdge(
            World world, Land land,
            int neighborChunkX, int neighborChunkZ,
            int minX, int minZ, Direction direction,
            Set<Long> landChunkKeys,
            Set<Edge> exteriorEdges,
            List<CompletableFuture<Void>> futures
    ) {
        final long neighborKey = chunkKey(neighborChunkX, neighborChunkZ);
        if (landChunkKeys.contains(neighborKey)) return;

        final Edge edge = new Edge(minX, minZ, direction);
        if (exteriorEdges.contains(edge)) return;

        if (IS_FOLIA) {
            final Land finalLand = land;
            final Direction finalDir = direction;
            final int finalMinX = minX;
            final int finalMinZ = minZ;
            final long finalNeighborKey = neighborKey;

            final CompletableFuture<Void> future = world.getChunkAtAsync(neighborChunkX, neighborChunkZ, false)
                    .thenAccept(neighbor -> {
                        if (neighbor == null) return;
                        if (ChunkManager.isChunkClaimedByLand(finalLand, neighbor)) return;
                        exteriorEdges.add(new Edge(finalMinX, finalMinZ, finalDir));
                    });
            futures.add(future);
        } else {
            if (!world.isChunkLoaded(neighborChunkX, neighborChunkZ)) return;

            final org.bukkit.Chunk neighbor = world.getChunkAt(neighborChunkX, neighborChunkZ);
            if (ChunkManager.isChunkClaimedByLand(land, neighbor)) return;

            exteriorEdges.add(edge);
        }
    }

    /**
     * Adds chain markers along an edge to the marker list.
     *
     * @param edge Edge to process.
     * @param yOffset Vertical offset.
     * @param color Color to use.
     * @param markers List that receives the markers.
     */
    private void addEdgeChains(Edge edge, int yOffset, Color color, Set<MarkerData> markers) {
        if (edge.direction == Direction.NORTH || edge.direction == Direction.SOUTH) {
            int z = edge.minZ;
            for (int x = edge.minX + 1; x < edge.minX + 16; x++) {
                markers.add(new MarkerData(x, yOffset, z, color, CHAIN_X));
            }
        } else {
            int x = edge.minX;
            for (int z = edge.minZ + 1; z < edge.minZ + 16; z++) {
                markers.add(new MarkerData(x, yOffset, z, color, CHAIN_Z));
            }
        }
    }

    /**
     * Schedules spawning of all border markers on the main thread.
     *
     * @param markers List that receives the markers.
     */
    private void scheduleMarkerSpawn(Collection<MarkerData> markers) {
        final World world = player.getWorld();

        removePlayerEntities(player.getUniqueId());

        final Runnable spawnTask = () -> {
            for (MarkerData data : markers) {
                spawnMarker(world, data.x, data.y, data.z, data.color, data.blockData);
            }
        };

        if (IS_FOLIA) {
            player.getScheduler().run(Homestead.getInstance(), t -> spawnTask.run(), null);
        } else {
            Bukkit.getScheduler().runTask(Homestead.getInstance(), spawnTask);
        }
    }

    /**
     * Resolves the glow color for a land based on the player's relationship.
     *
     * @param land Target land.
     * @return Glow color for a land based on the player's relationship.
     */
    private Color resolveGlowColor(Land land) {
        final LandsFile config = Resources.get(ResourceType.Lands);

        if (land != null) {
            if (land.isOwner(player)) {
                return config.getDustColor(LandsFile.DustColorType.OWNER);
            } else if (MemberManager.isMemberOfLand(land, player)) {
                return config.getDustColor(LandsFile.DustColorType.MEMBER);
            }
        }
        return config.getDustColor(LandsFile.DustColorType.VISITOR);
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
        final TaskHandle task;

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

        if (task == null) return;

        ACTIVE_TASKS.put(player.getUniqueId(), task);
        instance.runAsyncTaskLater(() -> cancelTask(player), 60 * 3);
    }

    /**
     * Cardinal directions for border edges.
     */
    private enum Direction {NORTH, SOUTH, EAST, WEST}

    /**
     * Key representing a corner position in world coordinates.
     *
     * @param x X coordinate.
     * @param z Z coordinate.
     */
    private record CornerKey(int x, int z) {
        /* Checks whether this object equals another one. */
        @Override
        public boolean equals(Object o) {
            if (!(o instanceof CornerKey(int x1, int z1))) return false;
            return x == x1 && z == z1;
        }

        /* Returns the hash code of this object. */
        @Override
        public int hashCode() {
            return Objects.hash(x, z);
        }
    }

    /**
     * Represents an exterior edge (border chain) of a land. Edges are defined by their minimum world
     * coordinates and direction.
     *
     * @param minX Minimum X coordinate.
     * @param minZ Minimum Z coordinate.
     * @param direction Direction of the edge.
     */
    private record Edge(int minX, int minZ, Direction direction) {
        /* Checks whether this object equals another one. */
        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Edge(int x, int z, Direction direction1))) return false;
            return minX == x && minZ == z && direction == direction1;
        }

        /* Returns the hash code of this object. */
        @Override
        public int hashCode() {
            return Objects.hash(minX, minZ, direction);
        }
    }

    /**
     * Represents a corner position in world coordinates. Rendered as a copper grate block display.
     *
     * @param x X coordinate.
     * @param z Z coordinate.
     */
    private record Corner(int x, int z) {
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
