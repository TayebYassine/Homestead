package me.tayebyassine.homestead.utility.reward;

import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;

import java.util.List;
import java.util.Map;

/* Reward configuration for levels. */
public final class Rewards {
    private Rewards() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the claims by each member. */
    public static int getClaimsByEachMember(Land land) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isRewardsEnabled()) {
            return 0;
        }

        final int claimsPerMember = Resources.<LandsFile>get(ResourceType.Lands).getRewardClaimsPerMember();
        return MemberManager.getMembersOfLand(land).size() * claimsPerMember;
    }

    /* Returns the subset areas by each member. */
    public static int getSubsetAreasByEachMember(Land land) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isRewardsEnabled()) {
            return 0;
        }

        final int subsetAreasPerMember = Resources.<LandsFile>get(ResourceType.Lands).getRewardSubsetAreasPerMember();
        return MemberManager.getMembersOfLand(land).size() * subsetAreasPerMember;
    }

    /* Returns the claims by play time. */
    public static int getClaimsByPlayTime(OfflinePlayer player) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isRewardsEnabled()) {
            return 0;
        }

        if (player == null || (!player.hasPlayedBefore() && !player.isOnline())) {
            return 0;
        }

        final long playerMinutes = getPlayerMinutes(player);
        final List<Map<?, ?>> rewards = Resources.<LandsFile>get(ResourceType.Lands).getConfig().getMapList("rewards.by-playtime");

        return getHighestRewardValue(rewards, playerMinutes, "claims");
    }

    /* Returns the subset areas by play time. */
    public static int getSubsetAreasByPlayTime(OfflinePlayer player) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isRewardsEnabled()) {
            return 0;
        }

        if (player == null || (!player.hasPlayedBefore() && !player.isOnline())) {
            return 0;
        }

        final long playerMinutes = getPlayerMinutes(player);
        final List<Map<?, ?>> rewards = Resources.<LandsFile>get(ResourceType.Lands).getConfig().getMapList("rewards.by-playtime");

        return getHighestRewardValue(rewards, playerMinutes, "subset_areas");
    }

    /* Returns the player minutes. */
    private static long getPlayerMinutes(OfflinePlayer player) {
        return player.getStatistic(Statistic.PLAY_ONE_MINUTE) / (20L * 60L);
    }

    /* Returns the highest reward value. */
    private static int getHighestRewardValue(List<Map<?, ?>> rewards, long playerMinutes, String rewardKey) {
        int maxValue = 0;

        for (Map<?, ?> entry : rewards) {
            final long requiredMinutes = calculateRequiredMinutes(entry);
            final int rewardValue = getInt(entry, rewardKey);

            if (playerMinutes >= requiredMinutes && rewardValue > maxValue) {
                maxValue = rewardValue;
            }
        }

        return maxValue;
    }

    /* Calculates the required minutes. */
    private static long calculateRequiredMinutes(Map<?, ?> entry) {
        final int minutes = getInt(entry, "minutes");
        final int hours = getInt(entry, "hours");
        final int days = getInt(entry, "days");

        return minutes + (hours * 60L) + (days * 24L * 60L);
    }

    /* Returns the int value. */
    private static int getInt(Map<?, ?> map, String key) {
        final Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        return 0;
    }
}
