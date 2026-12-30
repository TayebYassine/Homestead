package me.tayebyassine.homestead.utility.player;

import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Set;

public final class PlayerPermissions {
    public static final Set<PlayerFlag> RENT_FLAGS_SET = Set.of(
            PlayerFlag.PVP
    );

    private PlayerPermissions() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns whether the player is considered a Homestead operator
     * (OP or holding the {@code homestead.operator} permission).
     *
     * @param player Player to check.
     * @return Whether the player is considered a Homestead operator.
     */
    public static boolean isOperator(Player player) {
        return player.isOp() || player.hasPermission("homestead.operator");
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
     * {@link #hasPlayerFlagPermission(long, Player, PlayerFlag)}.
     *
     * @param land   Target land.
     * @param player Player to check.
     * @param flag   Flag to check.
     * @return Whether the player has the flag.
     */
    public static boolean hasPlayerFlagPermission(Land land, Player player, PlayerFlag flag) {
        return hasPlayerFlagPermission(land.getUniqueId(), player, flag);
    }

    /**
     * Checks whether the given player has the specified player flag in the target land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @param flag   Flag to check.
     * @return Whether the given player has the specified player flag in the target land.
     */
    public static boolean hasPlayerFlagPermission(long landId, Player player, PlayerFlag flag) {
        final Land land = LandManager.findLand(landId);

        if (land == null) {
            return isOperator(player);
        }

        final SeRent rent = land.getRent();
        final War war = WarManager.findWarByLand(landId);

        if (rent.hasRenter() && rent.isRenterer(player) && !RENT_FLAGS_SET.contains(flag)) {
            return true;
        }

        if (WarManager.isPlayerInWar(player, war) && isFlagOverriddenDuringWar(flag)) {
            return true;
        }

        if (MemberManager.isMemberOfLand(landId, player)) {
            final Member member = MemberManager.getMemberOfLand(landId, player);

            final Group group = member == null ? null : member.getGroup();

            return group != null && FlagCalculator.isFlagSet(group.getPlayerFlags(), flag);
        }

        return FlagCalculator.isFlagSet(land.getPlayerFlags(), flag);
    }

    /**
     * Resolves a player flag inside a subset-area, falling back to the parent land when the subset-area does
     * not exist.
     *
     * @param land       Target land.
     * @param subsetArea Target subset-area.
     * @param player     Player to check.
     * @param flag       Flag to check.
     * @return Whether the player has the flag.
     */
    public static boolean hasPlayerFlagPermission(Land land, SubsetArea subsetArea, Player player, PlayerFlag flag) {
        return hasPlayerFlagPermission(land.getUniqueId(), subsetArea.getUniqueId(), player, flag);
    }

    /* Checks whether the player has the permission flag. */
    public static boolean hasPlayerFlagPermission(long landId, long subsetAreaId, Player player, PlayerFlag flag) {
        final Land land = LandManager.findLand(landId);

        if (land == null) {
            return isOperator(player);
        }

        final SubsetArea subsetArea = SubsetAreaManager.findSubsetArea(subsetAreaId);

        if (subsetArea != null) {
            final SeRent rent = subsetArea.getRent();

            if (rent.hasRenter() && rent.isRenterer(player) && !RENT_FLAGS_SET.contains(flag)) {
                return true;
            }

            if (MemberManager.isMemberOfLand(landId, player)) {
                final Member member = MemberManager.getMemberOfLand(landId, player);
                final Group group = member == null ? null : member.getGroup();

                // A group added to the subset-area keeps its own flags inside it.
                if (group != null && subsetArea.hasGroup(group.getUniqueId())) {
                    return FlagCalculator.isFlagSet(group.getPlayerFlags(), flag);
                }
            }

            return FlagCalculator.isFlagSet(subsetArea.getPlayerFlags(), flag);
        }

        return hasPlayerFlagPermission(landId, player, flag);
    }

    /**
     * Checks whether the player is an operator, or the owner or a member of the land.
     *
     * @param land   The land.
     * @param player Player to check.
     * @return {@code true} if the land still exists and the player may act in it.
     */
    public static boolean hasPermissionToManageLand(Land land, OfflinePlayer player) {
        return hasPermissionToManageLand(land.getUniqueId(), player);
    }

    /**
     * Checks whether the player is an operator, or the owner or a member of the land.
     *
     * @param landId   ID of the land.
     * @param player Player to check.
     * @return {@code true} if the land still exists and the player may act in it.
     */
    public static boolean hasPermissionToManageLand(long landId, OfflinePlayer player) {
        final Land land = LandManager.findLand(landId);

        if (land == null) return false;

        final boolean operator = player instanceof Player online ? isOperator(online) : isOperator(player);

        return operator || land.isOwner(player) || MemberManager.isMemberOfLand(land, player);
    }

    /**
     * Resolves a control flag for a land by delegating to
     * {@link #hasControlFlagPermission(long, Player, ControlFlag)}.
     *
     * @param land   Target land.
     * @param player Player to check.
     * @param flag   Flag to check.
     * @return Whether the player has the flag.
     */
    public static boolean hasControlFlagPermission(Land land, Player player, ControlFlag flag) {
        return hasControlFlagPermission(land.getUniqueId(), player, flag);
    }

    /**
     * Checks whether the player has the given {@link ControlFlag} in the land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @param flag   Flag to check.
     * @return Whether the player has the given {@link ControlFlag} in the land.
     */
    public static boolean hasControlFlagPermission(long landId, Player player, ControlFlag flag) {
        final Land land = LandManager.findLand(landId);

        if (land != null) {
            if (isOperator(player) || land.isOwner(player)) {
                return true;
            }

            if (MemberManager.isMemberOfLand(land, player)) {
                final Member member = MemberManager.getMemberOfLand(land, player);

                final Group group = member == null ? null : member.getGroup();

                return group != null && FlagCalculator.isFlagSet(group.getControlFlags(), flag);
            }

            return false;
        }

        return false;
    }

    /* Checks whether the flag is overridden during a war. */
    private static boolean isFlagOverriddenDuringWar(PlayerFlag flag) {
        return Resources.<LandsFile>get(ResourceType.Lands).getOverriddenFlagsDuringWar().contains(flag.name());
    }
}
