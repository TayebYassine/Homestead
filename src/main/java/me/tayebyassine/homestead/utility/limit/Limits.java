package me.tayebyassine.homestead.utility.limit;

import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LimitsFile;
import me.tayebyassine.homestead.utility.player.PlayerGroup;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.reward.LevelRewards;
import me.tayebyassine.homestead.utility.reward.Rewards;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/* Calculates limits for players and lands. */
public final class Limits {
    private Limits() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the player limit. */
    public static int getPlayerLimit(OfflinePlayer player, LimitType limit) {
        return switch (limit) {
            case LANDS, MAX_SUBSETAREA_VOLUME, MAX_FORCE_LOADED_CHUNKS, COMMANDS_COOLDOWN ->
                    getBaseLimitValue(player, limit);
            default -> 0;
        };
    }

    /* Returns the land limit. */
    public static int getLandLimit(Land land, LimitType limit) {
        if (land == null) {
            return 0;
        }

        final OfflinePlayer owner = land.getOwner();
        if (owner == null) {
            return 0;
        }

        return switch (limit) {
            case CHUNKS_PER_LAND -> getBaseLimitValue(owner, limit)
                    + Rewards.getChunksByEachMember(land)
                    + Rewards.getChunksByPlayTime(owner)
                    + LevelRewards.getChunksByLevel(land);
            case MEMBERS_PER_LAND -> getBaseLimitValue(owner, limit)
                    + LevelRewards.getMembersByLevel(land);
            case SUBSETAREAS_PER_LAND -> getBaseLimitValue(owner, limit)
                    + Rewards.getSubsetAreasByEachMember(land)
                    + Rewards.getSubsetAreasByPlayTime(owner)
                    + LevelRewards.getSubsetAreasByLevel(land);
            case MAX_SUBSETAREA_VOLUME, MAX_BANK_DEPOSIT, MAX_FORCE_LOADED_CHUNKS, COMMANDS_COOLDOWN ->
                    getBaseLimitValue(owner, limit);
            default -> 0;
        };
    }

    /* Checks whether the land has reached the limit. */
    public static boolean hasReachedLimit(Land land, LimitType limit) {
        return switch (limit) {
            case CHUNKS_PER_LAND -> hasReachedChunksLimit(land);
            case MEMBERS_PER_LAND -> hasReachedMembersLimit(land);
            case SUBSETAREAS_PER_LAND -> hasReachedSubsetAreasLimit(land);
            default -> false;
        };
    }

    /* Checks whether the player has reached the limit. */
    public static boolean hasReachedLimit(OfflinePlayer player, LimitType limit) {
        return switch (limit) {
            case LANDS -> hasReachedLandsLimit(player);
            default -> false;
        };
    }

    /* Returns the base limit value. */
    private static int getBaseLimitValue(OfflinePlayer player, LimitType limit) {
        final String limitKey = getLimitConfigKey(limit);

        final Object playerOverride = Resources.<LimitsFile>get(ResourceType.Limits).getPlayerLimit(player.getName(), limitKey);
        if (playerOverride != null) {
            return (int) playerOverride;
        }

        final LimitMethod method = getLimitsMethod();

        switch (method) {
            case STATIC -> {
                final boolean isOp = PlayerPermissions.isOperator(player);

                final Object staticValue = Resources.<LimitsFile>get(ResourceType.Limits).getStaticLimit(isOp, limitKey);

                return staticValue == null ? 0 : (int) staticValue;
            }
            case GROUPS -> {
                String group = PlayerGroup.getPlayerGroup(player);

                if (group == null) {
                    group = "default";
                }
                final Object groupValue = Resources.<LimitsFile>get(ResourceType.Limits).getGroupLimit(group, limitKey);
                return groupValue == null ? 0 : (int) groupValue;
            }
            case PERMISSIONS -> {
                return getPermissionBasedLimit(player, limit);
            }
        }

        return 0;
    }

    /* Returns the permission based limit. */
    private static int getPermissionBasedLimit(OfflinePlayer player, LimitType limit) {
        final String limitKey = getLimitConfigKey(limit);

        if (!player.isOnline()) return 0;

        final Player onlinePlayer = player.getPlayer();

        if (onlinePlayer == null) return 0;

        final Set<String> effectivePerms = onlinePlayer.getEffectivePermissions()
                .stream()
                .filter(PermissionAttachmentInfo::getValue)
                .map(PermissionAttachmentInfo::getPermission)
                .collect(Collectors.toSet());

        List<String> priorityGroups = Resources.<LimitsFile>get(ResourceType.Limits)
                .getPermissionsPriority();

        if (priorityGroups.isEmpty()) {
            priorityGroups = Resources.<LimitsFile>get(ResourceType.Limits)
                    .getPermissionGroupKeys()
                    .stream()
                    .toList();
        }

        for (String group : priorityGroups) {
            if (effectivePerms.contains("homestead.group." + group)) {
                final Object limitValue = Resources.<LimitsFile>get(ResourceType.Limits).getPermissionLimit(group, limitKey);
                if (limitValue != null) {
                    return (int) limitValue;
                }
            }
        }

        return 0;
    }

    /* Checks whether the player has reached the lands limit. */
    private static boolean hasReachedLandsLimit(OfflinePlayer player) {
        if (player == null) {
            return false;
        }

        final int current = LandManager.getLandsOwnedByPlayer(player).size();
        final int max = getPlayerLimit(player, LimitType.LANDS);

        return current >= max;
    }

    /* Checks whether the land has reached the chunks limit. */
    private static boolean hasReachedChunksLimit(Land land) {
        if (land == null) {
            return false;
        }

        final int current = ChunkManager.getChunksOfLand(land).size();
        final int max = getLandLimit(land, LimitType.CHUNKS_PER_LAND);
        return current >= max;
    }

    /* Checks whether the land has reached the members limit. */
    private static boolean hasReachedMembersLimit(Land land) {
        if (land == null) {
            return false;
        }

        final int current = MemberManager.getMembersOfLand(land).size();
        final int max = getLandLimit(land, LimitType.MEMBERS_PER_LAND);
        return current >= max;
    }

    /* Checks whether the land has reached the subset areas limit. */
    private static boolean hasReachedSubsetAreasLimit(Land land) {
        if (land == null) {
            return false;
        }

        final int current = SubsetAreaManager.getSubsetAreasOfLand(land.getUniqueId()).size();
        final int max = getLandLimit(land, LimitType.SUBSETAREAS_PER_LAND);
        return current >= max;
    }

    /* Returns the limit config key. */
    private static String getLimitConfigKey(LimitType limit) {
        return switch (limit) {
            case LANDS -> "lands";
            case CHUNKS_PER_LAND -> "chunks-per-land";
            case MEMBERS_PER_LAND -> "members-per-land";
            case SUBSETAREAS_PER_LAND -> "subsetareas-per-land";
            case MAX_SUBSETAREA_VOLUME -> "max-subsetarea-volume";
            case MAX_BANK_DEPOSIT -> "max-bank-deposit";
            case MAX_FORCE_LOADED_CHUNKS -> "max-force-loaded-chunks";
            case COMMANDS_COOLDOWN -> "commands-cooldown";
        };
    }

    /* Returns the limits method. */
    public static LimitMethod getLimitsMethod() {
        final String method = Resources.<LimitsFile>get(ResourceType.Limits).getLimitsMethod();
        return switch (method) {
            case "static" -> LimitMethod.STATIC;
            case "groups" -> LimitMethod.GROUPS;
            case "permissions" -> LimitMethod.PERMISSIONS;
            default -> LimitMethod.STATIC;
        };
    }

    /* Kinds of limits. */
    public enum LimitType {
        LANDS,
        CHUNKS_PER_LAND,
        MEMBERS_PER_LAND,
        SUBSETAREAS_PER_LAND,
        MAX_SUBSETAREA_VOLUME,
        MAX_BANK_DEPOSIT,
        MAX_FORCE_LOADED_CHUNKS,
        COMMANDS_COOLDOWN
    }

    /* Sources of limit values. */
    public enum LimitMethod {
        GROUPS,
        STATIC,
        PERMISSIONS
    }
}