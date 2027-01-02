package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.database.models.Ban;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import me.tayebyassine.homestead.utility.platform.PlatformBridge;
import me.tayebyassine.homestead.utility.time.LandTime;
import me.tayebyassine.homestead.utility.weather.LandWeather;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Tracks when players enter and leave claimed lands.
 */
public final class PlayerLandEnterAndExitListener implements Listener {
    private static final Map<UUID, Long> LAND_ENTRY_MAP = new ConcurrentHashMap<>();
    private static final long JUDGE_AGAIN = -1L;

    /**
     * Players who are sent out and have not left yet.
     */
    private static final Set<UUID> LEAVING = ConcurrentHashMap.newKeySet();

    private static final Map<UUID, Long> BAN_TOLD = new ConcurrentHashMap<>();
    private static final long BAN_MESSAGE_MILLIS = 3_000;

    /**
     * Returns the ban that keeps a player out of a land, or {@code null}.
     *
     * @param land Target land.
     * @param player Target player.
     * @return Ban that keeps a player out of a land, or {@code null}.
     */
    private static Ban findBan(Land land, Player player) {
        final Ban ban = BanManager.getBannedPlayer(land, player);

        return ban == null || PlayerPermissions.isOperator(player) || player.hasPermission("homestead.admin.bypass.ban")
                || land.isOwner(player)
                || WarManager.isPlayerInWar(player, WarManager.findWarByLand(land.getUniqueId())) ? null : ban;
    }

    /* Tells the player that they are banned. */
    private static void tellBan(Player player, Land land, Ban ban) {
        final long now = System.currentTimeMillis();
        final Long last = BAN_TOLD.get(player.getUniqueId());

        if (last == null || now - last >= BAN_MESSAGE_MILLIS) {
            BAN_TOLD.put(player.getUniqueId(), now);
            Messages.send(player, "common.land_ban", land.getName(), ban.getReason());
        }
    }

    /**
     * Forgets that a player was let into a land, so that his next step there is judged again.
     * The entry itself stays: what the land gave him is still taken back when he leaves.
     *
     * @param playerId UUID of the player.
     * @param landId ID of the land.
     */
    public static void forget(UUID playerId, long landId) {
        LAND_ENTRY_MAP.replace(playerId, landId, JUDGE_AGAIN);
    }

    /* Claims the chunk at the location. */
    private static Chunk claimAt(Location location) {
        return ChunkManager.findChunk(location.getWorld().getUID(),
                location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    /*
     * Returns the land that owns the location for the active claim type.
     */
    private static Land landAt(Location location) {
        if (location.getWorld() == null) return null;

        if (Homestead.CLAIM_TYPE == LandType.AREA) {
            final Area area = AreaManager.findAreaAt(location);
            return area == null ? null : area.getLand();
        }

        final Chunk claim = claimAt(location);
        return claim == null ? null : claim.getLand();
    }

    /*
     * Checks whether a move stays inside the same land.
     */
    private static boolean sameLand(Location from, Location to) {
        if (Homestead.CLAIM_TYPE == LandType.AREA) {
            final Land before = landAt(from);
            final Land after = landAt(to);
            final long beforeId = before == null ? -1L : before.getUniqueId();
            final long afterId = after == null ? -1L : after.getUniqueId();

            return beforeId == afterId;
        }

        return from.getBlockX() >> 4 == to.getBlockX() >> 4
                && from.getBlockZ() >> 4 == to.getBlockZ() >> 4;
    }

    /* Stops the temporary claim flight. */
    private static void endClaimFly(Player player) {
        if (!PlayerPermissions.isOperator(player) && ClaimFlySession.has(player)) {
            ClaimFlySession.remove(player);

            Messages.send(player, "commands.fly.flight_disabled");
        }
    }

    /**
     * Teleports a player out of a land: to the nearest unclaimed chunk with a place to stand, else to a spawn.
     * Nothing is loaded while he waits, and until he is gone he does not get any further.
     *
     * @param player Player who receives the message.
     * @param land Target land.
     */
    private static void sendOut(Player player, Land land) {
        if (!LEAVING.add(player.getUniqueId())) {
            return;
        }

        player.leaveVehicle();

        final World world = player.getWorld();
        final Location near = ChunkManager.findNearbyUnclaimedPlace(player);

        if (near == null) {
            teleportOut(player, findSpawn(world, land));
            return;
        }

        world.getChunkAtAsync(near).whenComplete((chunk, error) -> {
            if (chunk == null) {
                teleportOut(player, findSpawn(world, land));
                return;
            }

            Homestead.getInstance().runLocationTask(near, () -> {
                final Location target = ChunkUtility.getLocationWithoutYawPitch(chunk);

                teleportOut(player, target == null ? findSpawn(world, land) : target);
            });
        });
    }

    /* Finds the spawn. */
    private static Location findSpawn(World world, Land land) {
        final Location spawn = world.getSpawnLocation();
        final Land spawnLand = landAt(spawn);

        return spawnLand != null && spawnLand.getUniqueId() == land.getUniqueId()
                ? Bukkit.getWorlds().getFirst().getSpawnLocation() : spawn;
    }

    /* Teleports the player out of the land. */
    private static void teleportOut(Player player, Location target) {
        final Location eyes = player.getLocation();

        target.setYaw(eyes.getYaw());
        target.setPitch(eyes.getPitch());
        player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .whenComplete((done, error) -> LEAVING.remove(player.getUniqueId()));
    }

    /* Handles the player move event. */
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        final Player player = event.getPlayer();

        ClaimFlySession.checkLanding(player);

        if (!(event.getFrom().getBlockX() != event.getTo().getBlockX()
                || event.getFrom().getBlockZ() != event.getTo().getBlockZ()
                || event.getFrom().getBlockY() != event.getTo().getBlockY())) {
            return;
        }

        if (LEAVING.contains(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        if (!judge(player, player.getLocation())) {
            event.setCancelled(true);
        }
    }

    /**
     * Passengers do not move by themselves.
     *
     * @param event Event to handle.
     */
    @EventHandler
    public void onVehicleMove(VehicleMoveEvent event) {
        final Location from = event.getFrom();
        final Location to = event.getTo();

        if (!from.getWorld().equals(to.getWorld())) return;
        if (sameLand(from, to)) return;

        for (Entity passenger : event.getVehicle().getPassengers()) {
            if (passenger instanceof Player player && !LEAVING.contains(player.getUniqueId())) {
                judge(player, to);
            }
        }
    }

    /* Handles the entity mount event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityMount(EntityMountEvent event) {
        final Land land = landAt(event.getMount().getLocation());

        if (event.getEntity() instanceof Player player && land != null && findBan(land, player) != null) {
            event.setCancelled(true);
            tellBan(player, land, findBan(land, player));
        }
    }

    /**
     * Judges a player by the place where he is now.
     *
     * @return {@code false} when he is sent out of it.
     * @param player Target player.
     * @param location Target location.
     */
    private boolean judge(Player player, Location location) {
        final boolean isLandInfoMessagesEnabled = Resources.<LandsFile>get(ResourceType.Lands).isEnterExitLandMessageEnabled();

        Land land = landAt(location);

        if (land != null) {
            // Player enters a land

            if (LAND_ENTRY_MAP.containsKey(player.getUniqueId()) && LAND_ENTRY_MAP.get(player.getUniqueId()) == land.getUniqueId()) {
                return true;
            } else {
                endClaimFly(player);
            }

            final Ban ban = findBan(land, player);

            if (ban != null) {
                sendOut(player, land);
                tellBan(player, land, ban);

                return false;
            }

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)
                    && !PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.PASSTHROUGH) && !WarManager.isLandInWar(land)) {
                sendOut(player, land);

                return false;
            }

            final String landDescription = land.getDescription() == null ? "?" : land.getDescription().replace("%player%", player.getName()).replace("%owner%", land.getOwnerName());

            if (isLandInfoMessagesEnabled) {
                final Placeholder placeholder = new Placeholder()
                        .add("{land-displayname}", land.getDisplayName())
                        .add("{land-owner}", land.getOwnerName())
                        .add("{land-description}", landDescription);

                sendMessageLandEnter(player, placeholder);
            }

            LAND_ENTRY_MAP.put(player.getUniqueId(), land.getUniqueId());

            if (player.hasPotionEffect(PotionEffectType.GLOWING)) {
                player.removePotionEffect(PotionEffectType.GLOWING);
            }

            // Apply the new land's weather and time
            LandManager.applyWeather(player, land);
            LandManager.applyTime(player, land);

            // Glowing
            if (land.isWorldFlagSet(WorldFlag.PLAYER_GLOWING.getBitmask())) {
                if (!player.hasPotionEffect(PotionEffectType.GLOWING)) {
                    player.addPotionEffect(
                            new PotionEffect(PotionEffectType.GLOWING, PotionEffect.INFINITE_DURATION, 1, false, false));
                }
            }

            // Checking if player has an elytra
            if (player.isGliding() && isWearingElytra(player) && !PlayerPermissions.isOperator(player)) {
                if (!land.isOwner(player)
                        && !PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.ELYTRA)) {
                    player.setGliding(false);
                }
            }
        } else {
            // Player leaves a land

            endClaimFly(player);

            final Long entered = LAND_ENTRY_MAP.get(player.getUniqueId());

            if (entered == null) {
                return true;
            }

            land = LandManager.findLand(entered);

            if (isLandInfoMessagesEnabled && !entered.equals(JUDGE_AGAIN)) {
                final Placeholder placeholder = new Placeholder();

                if (land != null) {
                    final String landDescription = land.getDescription() == null ? "?" : land.getDescription().replace("%player%", player.getName()).replace("%owner%", land.getOwnerName());

                    placeholder.add("{land-displayname}", land.getDisplayName());
                    placeholder.add("{land-owner}", land.getOwnerName());
                    placeholder.add("{land-description}", landDescription);
                }

                sendMessageLandExit(player, placeholder);
            }

            LAND_ENTRY_MAP.remove(player.getUniqueId());

            if (player.getPlayerWeather() != null) {
                player.resetPlayerWeather();
            }

            if (player.getPlayerTimeOffset() != 0) {
                player.resetPlayerTime();
            }

            if (player.hasPotionEffect(PotionEffectType.GLOWING)) {
                player.removePotionEffect(PotionEffectType.GLOWING);
            }
        }

        return true;
    }

    /* Handles the player teleport event. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null) return;

        final Land from = landAt(event.getFrom());
        final Land to = landAt(event.getTo());

        if (from == null || to == null || from.getUniqueId() != to.getUniqueId()) {
            endClaimFly(event.getPlayer());
        }
    }

    /* Handles the player changed world event. */
    @EventHandler
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        endClaimFly(event.getPlayer());
    }

    /* Handles the player join event. */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (ClaimFlySession.rejoin(event.getPlayer())) {
            Messages.send(event.getPlayer(), "commands.fly.flight_disabled");
        }
    }

    /* Handles the player quit event. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();

        LAND_ENTRY_MAP.remove(player.getUniqueId());
        LEAVING.remove(player.getUniqueId());
        BAN_TOLD.remove(player.getUniqueId());
        ClaimFlySession.leave(player);
    }

    /* Checks whether the player wears an elytra. */
    private boolean isWearingElytra(Player player) {
        return player.getInventory().getChestplate() != null &&
                player.getInventory().getChestplate().getType() == Material.ELYTRA;
    }

    /* Sends the land enter message. */
    private void sendMessageLandEnter(Player player, Placeholder placeholder) {
        final String type = Resources.<LandsFile>get(ResourceType.Lands).getEnterExitLandMessageType().toLowerCase();

        switch (type) {
            case "title": {
                final List<String> titleData = Resources.<LandsFile>get(ResourceType.Lands).getLandEnterTitle();

                if (titleData.size() == 2) {
                    final String t1 = Formatter.applyPlaceholders(titleData.getFirst(), placeholder);
                    final String t2 = Formatter.applyPlaceholders(titleData.get(1), placeholder);

                    PlatformBridge.get().showTitle(player, t1, t2, 10, 70, 20);
                }
                break;
            }
            case "actionbar": {
                final String text = Formatter.applyPlaceholders(
                        Resources.<LandsFile>get(ResourceType.Lands).getLandEnterActionbar(),
                        placeholder);

                PlatformBridge.get().sendActionBar(player, text);
                break;
            }
            default: {
                final String text = Formatter.applyPlaceholders(
                        Resources.<LandsFile>get(ResourceType.Lands).getLandEnterChat(),
                        placeholder);

                PlatformBridge.get().sendMessage(player, text);
                break;
            }
        }
    }

    /* Sends the land exit message. */
    private void sendMessageLandExit(Player player, Placeholder placeholder) {
        final String type = Resources.<LandsFile>get(ResourceType.Lands).getEnterExitLandMessageType().toLowerCase();

        switch (type) {
            case "title": {
                final List<String> titleData = Resources.<LandsFile>get(ResourceType.Lands).getLandExitTitle();

                if (titleData.size() == 2) {
                    final String t1 = Formatter.applyPlaceholders(titleData.getFirst(), placeholder);
                    final String t2 = Formatter.applyPlaceholders(titleData.get(1), placeholder);

                    PlatformBridge.get().showTitle(player, t1, t2, 10, 70, 20);
                }
                break;
            }
            case "actionbar": {
                final String text = Formatter.applyPlaceholders(
                        Resources.<LandsFile>get(ResourceType.Lands).getLandExitActionbar(),
                        placeholder);

                PlatformBridge.get().sendActionBar(player, text);
                break;
            }
            default: {
                final String text = Formatter.applyPlaceholders(
                        Resources.<LandsFile>get(ResourceType.Lands).getLandExitChat(),
                        placeholder);

                PlatformBridge.get().sendMessage(player, text);
                break;
            }
        }
    }
}

