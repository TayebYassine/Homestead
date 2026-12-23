package me.tayebyassine.homestead.util.minecraft.players;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import me.tayebyassine.homestead.util.minecraft.limits.Limits.LimitMethod;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Utility methods for player-related operations: teleportation, operator checks and, most importantly,
 * the resolution of {@link PlayerFlag}/{@link ControlFlag} permissions inside regions and sub-areas.
 */
public final class PlayerUtility {
    public static final Set<PlayerFlag> RENT_FLAGS_SET = Set.of(
            PlayerFlag.PVP
    );
    private static final int MESSAGE_COOLDOWN_SECONDS = 2;
    private static final Set<UUID> COOLDOWN = ConcurrentHashMap.newKeySet();

    private PlayerUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Teleport a player to a chunk safely, thread-safe for Folia.
     *
     * @param player the player
     * @param chunk the chunk
     * @param after the after
     */
    public static void teleportPlayerToChunkSafely(Player player, RegionChunk chunk, @Nullable Runnable after) {
        if (chunk == null) return;

        Location chunkLoc = chunk.toBukkitDisplayLocation();
        if (chunkLoc == null) return;

        float yaw = player.getLocation().getYaw();
        float pitch = player.getLocation().getPitch();

        Homestead.getInstance().runLocationTask(chunkLoc, () -> {
            Location loc = ChunkUtility.getLocationWithoutYawPitch(chunk);
            if (loc == null) return;

            loc.setYaw(yaw);
            loc.setPitch(pitch);

            Homestead.getInstance().runPlayerTask(player, () -> {
                if (after != null) after.run();

                new DelayedTeleport(player, loc);
            });
        });
    }

    /**
     * Teleports the player to the center of the given chunk.
     *
     * @param player the player
     * @param chunk the chunk
     */
    public static void teleportPlayerToChunk(Player player, Chunk chunk) {
        Location location = ChunkUtility.getLocation(player, chunk);

        teleportPlayer(player, location);
    }

    /**
     * Teleports the player to the given location, using the async API on Folia and the synchronous API on
     * Spigot/PaperMC.
     *
     * @param player the player
     * @param location the location
     */
    public static void teleportPlayer(Player player, Location location) {
        if (location == null) return;

        if (Homestead.isFolia()) {
            player.teleportAsync(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
        } else {
            player.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
    }

    /**
     * Returns whether the player is considered a Homestead operator
     * (OP or holding the {@code homestead.operator} permission).
     *
     * @param player the player
     * @return the result
     */
    public static boolean isOperator(Player player) {
        if (player.isOp()) return true;
        return player.hasPermission("homestead.operator");
    }

    /**
     * Returns {@code true} if the offline player is an OP.
     *
     * @param player the player
     * @return the result
     */
    public static boolean isOperator(OfflinePlayer player) {
        return player.isOp();
    }

    /**
     * Resolves a player flag for a region by delegating to
     * {@link #hasPermissionFlag(long, Player, PlayerFlag, boolean)}.
     *
     * @param region the region
     * @param player the player
     * @param flag the flag
     * @param notify the notify
     * @return the result
     */
    public static boolean hasPermissionFlag(Region region, Player player, PlayerFlag flag, boolean notify) {
        return hasPermissionFlag(region.getUniqueId(), player, flag, notify);
    }

    /**
     * Checks whether the given player has the specified player flag in the target region.
     *
     * @param regionId the region id
     * @param player the player
     * @param flag the flag
     * @param notify the notify
     * @return the result
     */
    public static boolean hasPermissionFlag(long regionId, Player player, PlayerFlag flag, boolean notify) {
        Region region = RegionManager.findRegion(regionId);
        if (region == null) return isOperator(player);

        boolean response;

        SeRent rent = region.getRent();
        War war = WarManager.findWarByRegion(regionId);

        if (rent.hasRenter()
                && rent.isRenterer(player)
                && !RENT_FLAGS_SET.contains(flag)) {
            response = true;
        } else if (WarManager.isPlayerInWar(player, war)
                && isFlagOverriddenDuringWar(flag)) {
            response = true;
        } else if (MemberManager.isMemberOfRegion(regionId, player)) {
            RegionMember member = MemberManager.getMemberOfRegion(regionId, player);
            response = FlagCalculator.isFlagSet(member.getPlayerFlags(), flag);
        } else {
            response = FlagCalculator.isFlagSet(region.getPlayerFlags(), flag);
        }

        if (!response
                && flag != PlayerFlag.TAKE_FALL_DAMAGE
                && !COOLDOWN.contains(player.getUniqueId())
                && notify) {
            sendDenialMessage(player, region, flag);
        }

        return response;
    }

    /**
     * Resolves a player flag inside a sub-area, falling back to the parent region when the sub-area does
     * not exist.
     *
     * @param region the region
     * @param subArea the sub area
     * @param player the player
     * @param flag the flag
     * @param notify the notify
     * @return the result
     */
    public static boolean hasPermissionFlag(Region region, SubArea subArea,
                                            Player player, PlayerFlag flag, boolean notify) {
        return hasPermissionFlag(region.getUniqueId(), subArea.getUniqueId(), player, flag, notify);
    }

    /* Checks whether the player has the permission flag. */
    public static boolean hasPermissionFlag(long regionId, long subAreaId,
                                            Player player, PlayerFlag flag, boolean notify) {
        Region region = RegionManager.findRegion(regionId);
        if (region == null) return isOperator(player);

        SubArea subArea = SubAreaManager.findSubArea(subAreaId);

        if (subArea != null) {
            SeRent subRent = subArea.getRent();
            if (subRent.hasRenter()
                    && subRent.isRenterer(player)
                    && !RENT_FLAGS_SET.contains(flag)) {
                return true;
            }

            if (MemberManager.isMemberOfSubArea(subAreaId, player)) {
                RegionMember member = MemberManager.getMemberOfSubArea(subAreaId, player);
                return FlagCalculator.isFlagSet(member.getPlayerFlags(), flag);
            }

            return FlagCalculator.isFlagSet(subArea.getPlayerFlags(), flag);
        }

        return hasPermissionFlag(regionId, player, flag, notify);
    }

    /* Sends the denial message. */
    private static void sendDenialMessage(Player player, Region region, PlayerFlag flag) {
        Messages.send(player, "common.no_flag_permission", new Placeholder()
                .add("{flag}", flag.getName())
                .add("{region}", region.getName())
        );

        COOLDOWN.add(player.getUniqueId());
        Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()),
                MESSAGE_COOLDOWN_SECONDS);
    }

    /**
     * Checks whether the player is an operator, or the owner or a member of the region.
     *
     * @param region the region
     * @param player the player to check
     * @return {@code true} if the region still exists and the player may act in it
     */
    public static boolean belongsToRegion(Region region, OfflinePlayer player) {
        // An online player can also be an operator by permission.
        boolean operator = player instanceof Player online ? isOperator(online) : isOperator(player);

        return RegionManager.findRegion(region.getUniqueId()) != null
                && (operator || region.isOwner(player) || MemberManager.isMemberOfRegion(region, player));
    }

    /**
     * Resolves a control flag for a region by delegating to
     * {@link #hasControlPermissionFlag(long, Player, ControlFlag, boolean)}.
     *
     * @param region the region
     * @param player the player
     * @param flag the flag
     * @param notify the notify
     * @return the result
     */
    public static boolean hasControlPermissionFlag(Region region, Player player, ControlFlag flag, boolean notify) {
        return hasControlPermissionFlag(region.getUniqueId(), player, flag, notify);
    }

    /**
     * Checks whether the player has the given {@link ControlFlag} in the region.
     *
     * @param regionId the region id
     * @param player the player
     * @param flag the flag
     * @param notify the notify
     * @return the result
     */
    public static boolean hasControlPermissionFlag(long regionId, Player player, ControlFlag flag, boolean notify) {
        Region region = RegionManager.findRegion(regionId);

        if (region != null) {
            if (PlayerUtility.isOperator(player) || region.isOwner(player)) return true;

            boolean response = false;

            if (MemberManager.isMemberOfRegion(region, player)) {
                RegionMember member = MemberManager.getMemberOfRegion(region, player);
                response = FlagCalculator.isFlagSet(member.getControlFlags(), flag);
            }

            if (!response && !COOLDOWN.contains(player.getUniqueId())) {
                Messages.send(player, "common.no_flag_permission", new Placeholder()
                        .add("{flag}", flag.getName())
                        .add("{region}", region.getName())
                );

                COOLDOWN.add(player.getUniqueId());
                Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()), 3);
            }

            if (!response
                    && !COOLDOWN.contains(player.getUniqueId())
                    && notify) {
                sendDenialMessage(player, region, flag);
            }

            return response;
        }

        return false;
    }

    /* Sends the denial message. */
    private static void sendDenialMessage(Player player, Region region, ControlFlag flag) {
        Messages.send(player, "common.no_flag_permission", new Placeholder()
                .add("{flag}", flag.getName())
                .add("{region}", region.getName())
        );

        COOLDOWN.add(player.getUniqueId());
        Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()),
                MESSAGE_COOLDOWN_SECONDS);
    }

    /**
     * Returns the player's primary permission group, or {@code null} when the limits method is not
     * {@link LimitMethod#GROUPS} or no permissions provider is available.
     *
     * @param player the player
     * @return the player group
     */
    public static String getPlayerGroup(OfflinePlayer player) {
        if (Limits.getLimitsMethod() != LimitMethod.GROUPS) return null;

        try {
            if (player.isOnline()) {
                return Homestead.VAULT.getPermissions().getPrimaryGroup(player);
            } else {
                return null;
            }
        } catch (Exception e) {
            Logger.error("Unable to find a service provider for permissions and groups, using the default group \"default\".");
            Logger.error("Please install a plugin that supports permissions and groups. We recommend installing the LuckPerms plugin.");
            Logger.error("To ignore this warning, change the limits method to \"static\" in this setting: limits.method");
        }

        return null;
    }

    /**
     * Returns {@code true} if both players share the same {@link UUID}.
     *
     * @param p1 the p1
     * @param p2 the p2
     * @return the result
     */
    public static boolean equals(OfflinePlayer p1, OfflinePlayer p2) {
        return p1.getUniqueId().equals(p2.getUniqueId());
    }

    /* Checks whether the flag is overridden during a war. */
    private static boolean isFlagOverriddenDuringWar(PlayerFlag flag) {
        return Resources.<RegionsFile>get(ResourceType.Regions).getOverriddenFlagsDuringWar().contains(flag.name());
    }
}

