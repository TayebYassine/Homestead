package me.tayebyassine.homestead.util.minecraft.players;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import me.tayebyassine.homestead.util.minecraft.limits.Limits.LimitMethod;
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
 * the resolution of {@link PlayerFlag}/{@link ControlFlag} permissions inside lands and subset-areas.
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
     * @param player Player to teleport.
     * @param chunk Target chunk.
     * @param after Task to run after the teleport.
     */
    public static void teleportPlayerToChunkSafely(Player player, Chunk chunk, @Nullable Runnable after) {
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
     * @param player Player to teleport.
     * @param chunk Target chunk.
     */
    public static void teleportPlayerToChunk(Player player, org.bukkit.Chunk chunk) {
        Location location = ChunkUtility.getLocation(player, chunk);

        teleportPlayer(player, location);
    }

    /**
     * Teleports the player to the given location, using the async API on Folia and the synchronous API on
     * Spigot/PaperMC.
     *
     * @param player Player to teleport.
     * @param location Target location.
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
     * @param player Player to check.
     * @return Whether the player is considered a Homestead operator (OP or holding the {@code homestead.operator} permission).
     */
    public static boolean isOperator(Player player) {
        if (player.isOp()) return true;
        return player.hasPermission("homestead.operator");
    }

    /**
     * Returns {@code true} if the offline player is an OP.
     *
     * @param player Player to check.
     * @return {@code true} if the offline player is an OP.
     */
    public static boolean isOperator(OfflinePlayer player) {
        return player.isOp();
    }

    /**
     * Resolves a player flag for a land by delegating to
     * {@link #hasPermissionFlag(long, Player, PlayerFlag, boolean)}.
     *
     * @param land Target land.
     * @param player Player to check.
     * @param flag Flag to check.
     * @param notify {@code true} to notify the player.
     * @return Whether the player has the flag.
     */
    public static boolean hasPermissionFlag(Land land, Player player, PlayerFlag flag, boolean notify) {
        return hasPermissionFlag(land.getUniqueId(), player, flag, notify);
    }

    /**
     * Checks whether the given player has the specified player flag in the target land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @param flag Flag to check.
     * @param notify {@code true} to notify the player.
     * @return Whether the given player has the specified player flag in the target land.
     */
    public static boolean hasPermissionFlag(long landId, Player player, PlayerFlag flag, boolean notify) {
        Land land = LandManager.findLand(landId);
        if (land == null) return isOperator(player);

        boolean response;

        SeRent rent = land.getRent();
        War war = WarManager.findWarByLand(landId);

        if (rent.hasRenter()
                && rent.isRenterer(player)
                && !RENT_FLAGS_SET.contains(flag)) {
            response = true;
        } else if (WarManager.isPlayerInWar(player, war)
                && isFlagOverriddenDuringWar(flag)) {
            response = true;
        } else if (MemberManager.isMemberOfLand(landId, player)) {
            Member member = MemberManager.getMemberOfLand(landId, player);
            Group group = member == null ? null : member.getGroup();
            response = group != null && FlagCalculator.isFlagSet(group.getPlayerFlags(), flag);
        } else {
            response = FlagCalculator.isFlagSet(land.getPlayerFlags(), flag);
        }

        if (!response
                && flag != PlayerFlag.TAKE_FALL_DAMAGE
                && !COOLDOWN.contains(player.getUniqueId())
                && notify) {
            sendDenialMessage(player, land, flag);
        }

        return response;
    }

    /**
     * Resolves a player flag inside a subset-area, falling back to the parent land when the subset-area does
     * not exist.
     *
     * @param land Target land.
     * @param subsetArea Target subset-area.
     * @param player Player to check.
     * @param flag Flag to check.
     * @param notify {@code true} to notify the player.
     * @return Whether the player has the flag.
     */
    public static boolean hasPermissionFlag(Land land, SubsetArea subsetArea,
                                            Player player, PlayerFlag flag, boolean notify) {
        return hasPermissionFlag(land.getUniqueId(), subsetArea.getUniqueId(), player, flag, notify);
    }

    /* Checks whether the player has the permission flag. */
    public static boolean hasPermissionFlag(long landId, long subsetAreaId,
                                            Player player, PlayerFlag flag, boolean notify) {
        Land land = LandManager.findLand(landId);
        if (land == null) return isOperator(player);

        SubsetArea subsetArea = SubsetAreaManager.findSubsetArea(subsetAreaId);

        if (subsetArea != null) {
            SeRent subRent = subsetArea.getRent();
            if (subRent.hasRenter()
                    && subRent.isRenterer(player)
                    && !RENT_FLAGS_SET.contains(flag)) {
                return true;
            }

            if (MemberManager.isMemberOfSubsetArea(subsetAreaId, player)) {
                Member member = MemberManager.getMemberOfSubsetArea(subsetAreaId, player);
                Group group = member == null ? null : member.getGroup();
                return group != null && FlagCalculator.isFlagSet(group.getPlayerFlags(), flag);
            }

            return FlagCalculator.isFlagSet(subsetArea.getPlayerFlags(), flag);
        }

        return hasPermissionFlag(landId, player, flag, notify);
    }

    /* Sends the denial message. */
    private static void sendDenialMessage(Player player, Land land, PlayerFlag flag) {
        Messages.send(player, "common.no_flag_permission", new Placeholder()
                .add("{flag}", flag.getName())
                .add("{land}", land.getName())
        );

        COOLDOWN.add(player.getUniqueId());
        Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()),
                MESSAGE_COOLDOWN_SECONDS);
    }

    /**
     * Checks whether the player is an operator, or the owner or a member of the land.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return {@code true} if the land still exists and the player may act in it.
     */
    public static boolean belongsToLand(Land land, OfflinePlayer player) {
        // An online player can also be an operator by permission.
        boolean operator = player instanceof Player online ? isOperator(online) : isOperator(player);

        return LandManager.findLand(land.getUniqueId()) != null
                && (operator || land.isOwner(player) || MemberManager.isMemberOfLand(land, player));
    }

    /**
     * Resolves a control flag for a land by delegating to
     * {@link #hasControlPermissionFlag(long, Player, ControlFlag, boolean)}.
     *
     * @param land Target land.
     * @param player Player to check.
     * @param flag Flag to check.
     * @param notify {@code true} to notify the player.
     * @return Whether the player has the flag.
     */
    public static boolean hasControlPermissionFlag(Land land, Player player, ControlFlag flag, boolean notify) {
        return hasControlPermissionFlag(land.getUniqueId(), player, flag, notify);
    }

    /**
     * Checks whether the player has the given {@link ControlFlag} in the land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @param flag Flag to check.
     * @param notify {@code true} to notify the player.
     * @return Whether the player has the given {@link ControlFlag} in the land.
     */
    public static boolean hasControlPermissionFlag(long landId, Player player, ControlFlag flag, boolean notify) {
        Land land = LandManager.findLand(landId);

        if (land != null) {
            if (PlayerUtility.isOperator(player) || land.isOwner(player)) return true;

            boolean response = false;

            if (MemberManager.isMemberOfLand(land, player)) {
                Member member = MemberManager.getMemberOfLand(land, player);
                Group group = member == null ? null : member.getGroup();
                response = group != null && FlagCalculator.isFlagSet(group.getControlFlags(), flag);
            }

            if (!response && !COOLDOWN.contains(player.getUniqueId())) {
                Messages.send(player, "common.no_flag_permission", new Placeholder()
                        .add("{flag}", flag.getName())
                        .add("{land}", land.getName())
                );

                COOLDOWN.add(player.getUniqueId());
                Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()), 3);
            }

            if (!response
                    && !COOLDOWN.contains(player.getUniqueId())
                    && notify) {
                sendDenialMessage(player, land, flag);
            }

            return response;
        }

        return false;
    }

    /* Sends the denial message. */
    private static void sendDenialMessage(Player player, Land land, ControlFlag flag) {
        Messages.send(player, "common.no_flag_permission", new Placeholder()
                .add("{flag}", flag.getName())
                .add("{land}", land.getName())
        );

        COOLDOWN.add(player.getUniqueId());
        Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()),
                MESSAGE_COOLDOWN_SECONDS);
    }

    /**
     * Returns the player's primary permission group, or {@code null} when the limits method is not
     * {@link LimitMethod#GROUPS} or no permissions provider is available.
     *
     * @param player Target player.
     * @return Player's primary permission group, or {@code null} when the limits method is not {@link LimitMethod#GROUPS} or no permissions provider is available.
     */
    @Nullable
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
     * @param p1 First player to compare.
     * @param p2 Second player to compare.
     * @return {@code true} if both players share the same {@link UUID}.
     */
    public static boolean equals(OfflinePlayer p1, OfflinePlayer p2) {
        return p1.getUniqueId().equals(p2.getUniqueId());
    }

    /* Checks whether the flag is overridden during a war. */
    private static boolean isFlagOverriddenDuringWar(PlayerFlag flag) {
        return Resources.<LandsFile>get(ResourceType.Lands).getOverriddenFlagsDuringWar().contains(flag.name());
    }
}

