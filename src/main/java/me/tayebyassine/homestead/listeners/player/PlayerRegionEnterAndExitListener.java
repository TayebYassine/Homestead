package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionBan;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.platform.PlatformBridge;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.time.RegionTime;
import me.tayebyassine.homestead.util.minecraft.weather.RegionWeather;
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

/**
 * Tracks when players enter and leave claimed regions.
 */
public final class PlayerRegionEnterAndExitListener implements Listener {
    private static final Map<UUID, Long> REGION_ENTRY_MAP = new ConcurrentHashMap<>();
    private static final long JUDGE_AGAIN = -1L;

    /**
     * Players who are sent out and have not left yet.
     */
    private static final Set<UUID> LEAVING = ConcurrentHashMap.newKeySet();

    private static final Map<UUID, Long> BAN_TOLD = new ConcurrentHashMap<>();
    private static final long BAN_MESSAGE_MILLIS = 3_000;

    /**
     * Returns the ban that keeps a player out of a region, or {@code null}.
     *
     * @param region the region
     * @param player the player
     * @return the result
     */
    private static RegionBan findBan(Region region, Player player) {
        RegionBan ban = BanManager.getBannedPlayer(region, player);

        return ban == null || PlayerUtility.isOperator(player) || player.hasPermission("homestead.admin.bypass.ban")
                || region.isOwner(player)
                || WarManager.isPlayerInWar(player, WarManager.findWarByRegion(region.getUniqueId())) ? null : ban;
    }

    /* Tells the player that they are banned. */
    private static void tellBan(Player player, Region region, RegionBan ban) {
        long now = System.currentTimeMillis();
        Long last = BAN_TOLD.get(player.getUniqueId());

        if (last == null || now - last >= BAN_MESSAGE_MILLIS) {
            BAN_TOLD.put(player.getUniqueId(), now);
            Messages.send(player, "common.region_ban", region.getName(), ban.getReason());
        }
    }

    /**
     * Forgets that a player was let into a region, so that his next step there is judged again.
     * The entry itself stays: what the region gave him is still taken back when he leaves.
     *
     * @param playerId the player id
     * @param regionId the region id
     */
    public static void forget(UUID playerId, long regionId) {
        REGION_ENTRY_MAP.replace(playerId, regionId, JUDGE_AGAIN);
    }

    /* Claims the chunk at the location. */
    private static RegionChunk claimAt(Location location) {
        return ChunkManager.findChunk(location.getWorld().getUID(),
                location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    /* Stops the temporary claim flight. */
    private static void endClaimFly(Player player) {
        if (!PlayerUtility.isOperator(player) && ClaimFlySession.hasSession(player)) {
            ClaimFlySession.removeSession(player);

            Messages.send(player, "commands.fly.2");
        }
    }

    /**
     * Teleports a player out of a region: to the nearest unclaimed chunk with a place to stand, else to a spawn.
     * Nothing is loaded while he waits, and until he is gone he does not get any further.
     *
     * @param player the player
     * @param region the region
     */
    private static void sendOut(Player player, Region region) {
        if (!LEAVING.add(player.getUniqueId())) {
            return;
        }

        player.leaveVehicle();

        World world = player.getWorld();
        Location near = ChunkManager.findNearbyUnclaimedPlace(player);

        if (near == null) {
            teleportOut(player, findSpawn(world, region));
            return;
        }

        world.getChunkAtAsync(near).whenComplete((chunk, error) -> {
            if (chunk == null) {
                teleportOut(player, findSpawn(world, region));
                return;
            }

            Homestead.getInstance().runLocationTask(near, () -> {
                Location target = ChunkUtility.getLocationWithoutYawPitch(chunk);

                teleportOut(player, target == null ? findSpawn(world, region) : target);
            });
        });
    }

    /* Finds the spawn. */
    private static Location findSpawn(World world, Region region) {
        Location spawn = world.getSpawnLocation();
        RegionChunk claim = claimAt(spawn);

        return claim != null && claim.getRegionId() == region.getUniqueId()
                ? Bukkit.getWorlds().getFirst().getSpawnLocation() : spawn;
    }

    /* Teleports the player out of the region. */
    private static void teleportOut(Player player, Location target) {
        Location eyes = player.getLocation();

        target.setYaw(eyes.getYaw());
        target.setPitch(eyes.getPitch());
        player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .whenComplete((done, error) -> LEAVING.remove(player.getUniqueId()));
    }

    /* Handles the player move event. */
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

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
     * @param event the event
     */
    @EventHandler
    public void onVehicleMove(VehicleMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();

        if (from.getBlockX() >> 4 == to.getBlockX() >> 4 && from.getBlockZ() >> 4 == to.getBlockZ() >> 4) {
            return;
        }

        for (Entity passenger : event.getVehicle().getPassengers()) {
            if (passenger instanceof Player player && !LEAVING.contains(player.getUniqueId())) {
                judge(player, to);
            }
        }
    }

    /* Handles the entity mount event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityMount(EntityMountEvent event) {
        RegionChunk claim = claimAt(event.getMount().getLocation());
        Region region = claim == null ? null : claim.getRegion();

        if (event.getEntity() instanceof Player player && region != null && findBan(region, player) != null) {
            event.setCancelled(true);
            tellBan(player, region, findBan(region, player));
        }
    }

    /**
     * Judges a player by the place where he is now.
     *
     * @return {@code false} when he is sent out of it
     * @param player the player
     * @param location the location
     */
    private boolean judge(Player player, Location location) {
        boolean isRegionInfoMessagesEnabled = Resources.<RegionsFile>get(ResourceType.Regions).isEnterExitRegionMessageEnabled();

        RegionChunk claim = claimAt(location);
        Region region = claim == null ? null : claim.getRegion();

        if (region != null) {
            // Player enters a region

            if (REGION_ENTRY_MAP.containsKey(player.getUniqueId()) && REGION_ENTRY_MAP.get(player.getUniqueId()) == region.getUniqueId()) {
                return true;
            } else {
                endClaimFly(player);
            }

            RegionBan ban = findBan(region, player);

            if (ban != null) {
                sendOut(player, region);
                tellBan(player, region, ban);

                return false;
            }

            if (!PlayerUtility.isOperator(player) && !region.isOwner(player)
                    && !PlayerUtility.hasPermissionFlag(region, player, PlayerFlag.PASSTHROUGH, true) && !WarManager.isRegionInWar(region)) {
                sendOut(player, region);

                return false;
            }

            String regionDescription = region.getDescription() == null ? "?" : region.getDescription().replace("%player%", player.getName()).replace("%owner%", region.getOwnerName());

            if (isRegionInfoMessagesEnabled) {
                Placeholder placeholder = new Placeholder()
                        .add("{region-displayname}", region.getDisplayName())
                        .add("{region-owner}", region.getOwnerName())
                        .add("{region-description}", regionDescription);

                sendMessageRegionEnter(player, placeholder);
            }

            REGION_ENTRY_MAP.put(player.getUniqueId(), region.getUniqueId());

            if (player.getPlayerWeather() != null) {
                player.resetPlayerWeather();
            }

            if (player.getPlayerTimeOffset() != 0) {
                player.resetPlayerTime();
            }

            if (player.hasPotionEffect(PotionEffectType.GLOWING)) {
                player.removePotionEffect(PotionEffectType.GLOWING);
            }

            // Apply the new region's weather and time
            if (region.getWeather() != RegionWeather.SERVER) {
                switch (region.getWeather()) {
                    case RegionWeather.CLEAR:
                        player.setPlayerWeather(WeatherType.CLEAR);
                        break;
                    case RegionWeather.RAIN:
                        player.setPlayerWeather(WeatherType.DOWNFALL);
                        break;
                    default:
                        break;
                }
            }

            if (region.getTime() != RegionTime.SERVER) {
                player.setPlayerTime(region.getTime(), false);
            }

            // Glowing
            if (region.isWorldFlagSet(WorldFlag.PLAYER_GLOWING.getBitmask())) {
                if (!player.hasPotionEffect(PotionEffectType.GLOWING)) {
                    player.addPotionEffect(
                            new PotionEffect(PotionEffectType.GLOWING, PotionEffect.INFINITE_DURATION, 1, false, false));
                }
            }

            // Checking if player has an elytra
            if (player.isGliding() && isWearingElytra(player) && !PlayerUtility.isOperator(player)) {
                if (!region.isOwner(player)
                        && !PlayerUtility.hasPermissionFlag(region, player, PlayerFlag.ELYTRA, true)) {
                    player.setGliding(false);
                }
            }
        } else {
            // Player leaves a region

            endClaimFly(player);

            Long entered = REGION_ENTRY_MAP.get(player.getUniqueId());

            if (entered == null) {
                return true;
            }

            region = RegionManager.findRegion(entered);

            if (isRegionInfoMessagesEnabled && !entered.equals(JUDGE_AGAIN)) {
                Placeholder placeholder = new Placeholder();

                if (region != null) {
                    String regionDescription = region.getDescription() == null ? "?" : region.getDescription().replace("%player%", player.getName()).replace("%owner%", region.getOwnerName());

                    placeholder.add("{region-displayname}", region.getDisplayName());
                    placeholder.add("{region-owner}", region.getOwnerName());
                    placeholder.add("{region-description}", regionDescription);
                }

                sendMessageRegionExit(player, placeholder);
            }

            REGION_ENTRY_MAP.remove(player.getUniqueId());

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

        RegionChunk from = claimAt(event.getFrom());
        RegionChunk to = claimAt(event.getTo());

        if (from == null || to == null || from.getRegionId() != to.getRegionId()) {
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
            Messages.send(event.getPlayer(), "commands.fly.2");
        }
    }

    /* Handles the player quit event. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        REGION_ENTRY_MAP.remove(player.getUniqueId());
        LEAVING.remove(player.getUniqueId());
        BAN_TOLD.remove(player.getUniqueId());
        ClaimFlySession.leave(player);
    }

    /* Checks whether the player wears an elytra. */
    private boolean isWearingElytra(Player player) {
        return player.getInventory().getChestplate() != null &&
                player.getInventory().getChestplate().getType() == Material.ELYTRA;
    }

    /* Sends the region enter message. */
    private void sendMessageRegionEnter(Player player, Placeholder placeholder) {
        String type = Resources.<RegionsFile>get(ResourceType.Regions).getEnterExitRegionMessageType().toLowerCase();

        switch (type) {
            case "title": {
                List<String> titleData = Resources.<RegionsFile>get(ResourceType.Regions).getRegionEnterTitle();

                if (titleData.size() == 2) {
                    String t1 = Formatter.applyPlaceholders(titleData.getFirst(), placeholder);
                    String t2 = Formatter.applyPlaceholders(titleData.get(1), placeholder);

                    PlatformBridge.get().showTitle(player, t1, t2, 10, 70, 20);
                }
                break;
            }
            case "actionbar": {
                String text = Formatter.applyPlaceholders(
                        Resources.<RegionsFile>get(ResourceType.Regions).getRegionEnterActionbar(),
                        placeholder);

                PlatformBridge.get().sendActionBar(player, text);
                break;
            }
            default: {
                String text = Formatter.applyPlaceholders(
                        Resources.<RegionsFile>get(ResourceType.Regions).getRegionEnterChat(),
                        placeholder);

                PlatformBridge.get().sendMessage(player, text);
                break;
            }
        }
    }

    /* Sends the region exit message. */
    private void sendMessageRegionExit(Player player, Placeholder placeholder) {
        String type = Resources.<RegionsFile>get(ResourceType.Regions).getEnterExitRegionMessageType().toLowerCase();

        switch (type) {
            case "title": {
                List<String> titleData = Resources.<RegionsFile>get(ResourceType.Regions).getRegionExitTitle();

                if (titleData.size() == 2) {
                    String t1 = Formatter.applyPlaceholders(titleData.getFirst(), placeholder);
                    String t2 = Formatter.applyPlaceholders(titleData.get(1), placeholder);

                    PlatformBridge.get().showTitle(player, t1, t2, 10, 70, 20);
                }
                break;
            }
            case "actionbar": {
                String text = Formatter.applyPlaceholders(
                        Resources.<RegionsFile>get(ResourceType.Regions).getRegionExitActionbar(),
                        placeholder);

                PlatformBridge.get().sendActionBar(player, text);
                break;
            }
            default: {
                String text = Formatter.applyPlaceholders(
                        Resources.<RegionsFile>get(ResourceType.Regions).getRegionExitChat(),
                        placeholder);

                PlatformBridge.get().sendMessage(player, text);
                break;
            }
        }
    }
}

