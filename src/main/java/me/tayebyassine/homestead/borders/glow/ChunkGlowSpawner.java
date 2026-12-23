package me.tayebyassine.homestead.borders.glow;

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
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Spawns glowing border particles around claimed region chunks for a specific player.
 */
public final class ChunkGlowSpawner {

    private static final Map<UUID, TaskHandle> ACTIVE_TASKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<Entity>> PLAYER_ENTITIES = new ConcurrentHashMap<>();
    private static final ConcurrentMap<UUID, Long> LAST_REGION_HASH = new ConcurrentHashMap<>();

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
     * Creates a new chunk glow spawner for the given player.
     *
     * @param player the player
     */
    public ChunkGlowSpawner(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null");
        }
        this.player = player;

        if (Resources.<RegionsFile>get(ResourceType.Regions).isBordersEnabled() && !ACTIVE_TASKS.containsKey(player.getUniqueId())) {
            startRepeatingEffect();
        }
    }

    /**
     * Cancels the glow task and removes all spawned entities for the given player.
     *
     * @param player the player
     */
    public static void cancelTask(Player player) {
        if (player == null) return;
        TaskHandle task = ACTIVE_TASKS.remove(player.getUniqueId());
        if (task != null) task.cancel();
        removePlayerEntities(player.getUniqueId());
        LAST_REGION_HASH.remove(player.getUniqueId());
    }

    /**
     * Cancels every running glow task and removes all tracked entities synchronously.
     */
    public static void shutdownAll() {
        for (UUID playerId : new ArrayList<>(ACTIVE_TASKS.keySet())) {
            TaskHandle task = ACTIVE_TASKS.remove(playerId);
            if (task != null) task.cancel();
            LAST_REGION_HASH.remove(playerId);
        }

        for (UUID playerId : new ArrayList<>(PLAYER_ENTITIES.keySet())) {
            GlowEntityCleanup.removeTagged(PLAYER_ENTITIES.remove(playerId));
        }
    }

    /**
     * Checks if a glow task is currently running for the given player.
     *
     * @param player the player
     * @return the result
     */
    public static boolean isTaskRunning(Player player) {
        return player != null && ACTIVE_TASKS.containsKey(player.getUniqueId());
    }

    /**
     * Hides every other player's border markers from the given viewer.
     *
     * @param viewer the viewer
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
     * @param player the player
     * @return the task
     */
    public static TaskHandle getTask(Player player) {
        return player != null ? ACTIVE_TASKS.get(player.getUniqueId()) : null;
    }

    /**
     * Creates a unique 64-bit key from chunk coordinates.
     *
     * @param x the x
     * @param z the z
     * @return the result
     */
    private static long chunkKey(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    /**
     * Maps a RGB color to the closest Minecraft ChatColor.
     *
     * @param color the color
     * @return the closest chat color
     */
    private static org.bukkit.ChatColor getClosestChatColor(Color color) {
        int r = color.getRed();
        int g = color.getGreen();
        int b = color.getBlue();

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
     * @param playerId the player id
     */
    private static void removePlayerEntities(UUID playerId) {
        Set<Entity> entities = PLAYER_ENTITIES.remove(playerId);
        if (entities != null && !entities.isEmpty()) {
            Runnable removeTask = () -> {
                for (Entity e : entities) {
                    if (e != null && e.isValid()) {
                        e.remove();
                    }
                }
            };

            if (Homestead.isFolia()) {
                Player target = Bukkit.getOnlinePlayers().stream()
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
     * Spawns or refreshes the glowing border for all regions in the player's world.
     */
    public void spawnGlow() {
        Homestead.getInstance().runAsyncTask(() -> {
            List<MarkerData> markersToSpawn = new ArrayList<>();

            long regionHash = computeRegionHash();
            Long lastHash = LAST_REGION_HASH.get(player.getUniqueId());

            if (lastHash == null || lastHash != regionHash) {
                LAST_REGION_HASH.put(player.getUniqueId(), regionHash);

                for (Region region : RegionManager.getAll()) {
                    if (!isRegionInPlayerWorld(region)) continue;
                    collectMarkersForRegion(region, markersToSpawn);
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
     * Computes a hash of all regions in the player's world for change detection.
     *
     * @return the result
     */
    private long computeRegionHash() {
        long hash = 0;
        for (Region region : RegionManager.getAll()) {
            if (isRegionInPlayerWorld(region)) {
                hash ^= region.getUniqueId() * 31L + region.getWorldFlags() * 17L;
            }
        }
        return hash;
    }

    /**
     * Refreshes the glowing effect on all existing border entities for this player.
     */
    private void refreshExistingEntities() {
        Set<Entity> entities = PLAYER_ENTITIES.get(player.getUniqueId());
        if (entities == null) return;

        Runnable refreshTask = () -> {
            boolean missing = false;

            for (Entity entity : entities) {
                if (entity != null && entity.isValid()) {
                    entity.setGlowing(true);
                } else {
                    missing = true;
                }
            }

            if (missing) {
                LAST_REGION_HASH.remove(player.getUniqueId());
            }
        };

        if (IS_FOLIA) {
            player.getScheduler().run(Homestead.getInstance(), t -> refreshTask.run(), null);
        } else {
            Bukkit.getScheduler().runTask(Homestead.getInstance(), refreshTask);
        }
    }

    /**
     * Checks if a region has any chunks in the player's world.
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
     * Collects all border markers (edges and corners) for a single region.
     *
     * @param region the region
     * @param markers the markers
     */
    private void collectMarkersForRegion(Region region, List<MarkerData> markers) {
        region = RegionManager.findRegion(region.getUniqueId());
        if (region == null) return;

        List<RegionChunk> chunks = ChunkManager.getChunksOfRegion(region);
        World world = player.getWorld();
        Color regionColor = resolveGlowColor(region);

        int yOffset = (int) Math.floor(player.getLocation().getY()) + 1;

        Set<Long> regionChunkKeys = new HashSet<>();
        for (RegionChunk rc : chunks) {
            regionChunkKeys.add(chunkKey(rc.getX(), rc.getZ()));
        }

        Set<Edge> exteriorEdges = ConcurrentHashMap.newKeySet();
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (RegionChunk chunk : chunks) {
            if (!world.getUID().equals(chunk.getWorldId())) continue;

            int cx = chunk.getX();
            int cz = chunk.getZ();
            int minX = cx * 16;
            int minZ = cz * 16;

            checkAndCollectEdge(world, region, cx, cz - 1, minX, minZ, Direction.NORTH, regionChunkKeys, exteriorEdges, futures);
            checkAndCollectEdge(world, region, cx, cz + 1, minX, minZ + 16, Direction.SOUTH, regionChunkKeys, exteriorEdges, futures);
            checkAndCollectEdge(world, region, cx - 1, cz, minX, minZ, Direction.WEST, regionChunkKeys, exteriorEdges, futures);
            checkAndCollectEdge(world, region, cx + 1, cz, minX + 16, minZ, Direction.EAST, regionChunkKeys, exteriorEdges, futures);
        }

        if (IS_FOLIA) {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        }

        Set<Corner> corners = computeCorners(regionChunkKeys, exteriorEdges);

        for (Edge edge : exteriorEdges) {
            addEdgeChains(edge, yOffset, regionColor, markers);
        }
        for (Corner corner : corners) {
            markers.add(new MarkerData(corner.x, yOffset, corner.z, regionColor, CORNER_BLOCK));
        }
    }

    /**
     * Computes corner positions from exterior edges using connection counting.
     *
     * @param regionChunkKeys the region chunk keys
     * @param exteriorEdges the exterior edges
     * @return the result
     */
    private Set<Corner> computeCorners(Set<Long> regionChunkKeys, Set<Edge> exteriorEdges) {
        Map<CornerKey, Integer> cornerConnectionCount = new HashMap<>();

        for (Edge edge : exteriorEdges) {
            int minX = edge.minX;
            int minZ = edge.minZ;

            if (edge.direction == Direction.NORTH || edge.direction == Direction.SOUTH) {
                CornerKey c1 = new CornerKey(minX, minZ);
                CornerKey c2 = new CornerKey(minX + 16, minZ);
                cornerConnectionCount.merge(c1, 1, Integer::sum);
                cornerConnectionCount.merge(c2, 1, Integer::sum);
            } else {
                CornerKey c1 = new CornerKey(minX, minZ);
                CornerKey c2 = new CornerKey(minX, minZ + 16);
                cornerConnectionCount.merge(c1, 1, Integer::sum);
                cornerConnectionCount.merge(c2, 1, Integer::sum);
            }
        }

        Set<Corner> corners = new HashSet<>();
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
     * @param world the world
     * @param region the region
     * @param neighborChunkX the neighbor chunk x
     * @param neighborChunkZ the neighbor chunk z
     * @param minX the min x
     * @param minZ the min z
     * @param direction the direction
     * @param regionChunkKeys the region chunk keys
     * @param exteriorEdges the exterior edges
     * @param futures the futures
     */
    private void checkAndCollectEdge(
            World world, Region region,
            int neighborChunkX, int neighborChunkZ,
            int minX, int minZ, Direction direction,
            Set<Long> regionChunkKeys,
            Set<Edge> exteriorEdges,
            List<CompletableFuture<Void>> futures
    ) {
        long neighborKey = chunkKey(neighborChunkX, neighborChunkZ);
        if (regionChunkKeys.contains(neighborKey)) return;

        Edge edge = new Edge(minX, minZ, direction);
        if (exteriorEdges.contains(edge)) return;

        if (IS_FOLIA) {
            final Region finalRegion = region;
            final Direction finalDir = direction;
            final int finalMinX = minX;
            final int finalMinZ = minZ;
            long finalNeighborKey = neighborKey;

            CompletableFuture<Void> future = world.getChunkAtAsync(neighborChunkX, neighborChunkZ, false)
                    .thenAccept(neighbor -> {
                        if (neighbor == null) return;
                        if (ChunkManager.isChunkClaimedByRegion(finalRegion, neighbor)) return;
                        exteriorEdges.add(new Edge(finalMinX, finalMinZ, finalDir));
                    });
            futures.add(future);
        } else {
            if (!world.isChunkLoaded(neighborChunkX, neighborChunkZ)) return;

            Chunk neighbor = world.getChunkAt(neighborChunkX, neighborChunkZ);
            if (ChunkManager.isChunkClaimedByRegion(region, neighbor)) return;

            exteriorEdges.add(edge);
        }
    }

    /**
     * Adds chain markers along an edge to the marker list.
     *
     * @param edge the edge
     * @param yOffset the y offset
     * @param color the color
     * @param markers the markers
     */
    private void addEdgeChains(Edge edge, int yOffset, Color color, List<MarkerData> markers) {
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
     * @param markers the markers
     */
    private void scheduleMarkerSpawn(List<MarkerData> markers) {
        World world = player.getWorld();

        removePlayerEntities(player.getUniqueId());

        Runnable spawnTask = () -> {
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
     * Resolves the glow color for a region based on the player's relationship.
     *
     * @param region the region
     * @return the result
     */
    private Color resolveGlowColor(Region region) {
        RegionsFile config = Resources.get(ResourceType.Regions);

        if (region != null) {
            if (region.isOwner(player)) {
                return config.getDustColor(RegionsFile.DustColorType.OWNER);
            } else if (MemberManager.isMemberOfRegion(region, player)) {
                return config.getDustColor(RegionsFile.DustColorType.MEMBER);
            }
        }
        return config.getDustColor(RegionsFile.DustColorType.VISITOR);
    }

    /**
     * Spawns a single glowing block display marker at the given position.
     *
     * @param world the world
     * @param x the x
     * @param y the y
     * @param z the z
     * @param color the color
     * @param blockData the block data
     */
    private void spawnMarker(World world, double x, double y, double z, Color color, BlockData blockData) {
        Location loc = new Location(world, x, y, z);
        BlockDisplay display = world.spawn(loc, BlockDisplay.class, entity -> {
            BlockDisplay bd = entity;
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
     * @param entity the entity
     * @param color the color
     */
    private void applyGlowColor(Entity entity, Color color) {
        org.bukkit.scoreboard.Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = "homestead_glow_" + color.asRGB();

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
        Homestead instance = Homestead.getInstance();
        TaskHandle task;

        if (IS_FOLIA) {
            var foliaTask = player.getScheduler().runAtFixedRate(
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
     * @param x the x
     * @param z the z
     * @return the result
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
     * Represents an exterior edge (border chain) of a region. Edges are defined by their minimum world
     * coordinates and direction.
     *
     * @param minX the min x
     * @param minZ the min z
     * @param direction the direction
     * @return the result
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
     * @param x the x
     * @param z the z
     * @return the result
     */
    private record Corner(int x, int z) {
    }

    /**
     * Data for a single border marker to spawn. Contains position, color, and block data
     * (chain or corner).
     *
     * @param x the x
     * @param y the y
     * @param z the z
     * @param color the color
     * @param blockData the block data
     * @return the result
     */
    private record MarkerData(double x, double y, double z, Color color, BlockData blockData) {
    }
}
