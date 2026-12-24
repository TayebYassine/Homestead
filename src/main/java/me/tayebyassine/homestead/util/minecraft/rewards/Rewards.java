package me.tayebyassine.homestead.util.minecraft.rewards;

import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;

import java.util.List;
import java.util.Map;

/* Reward configuration for levels. */
public final class Rewards {
    /* Creates a new Rewards instance. */
    private Rewards() {
    }

    /* Returns the chunks by each member. */
    public static int getChunksByEachMember(Land region) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isRewardsEnabled()) {
            return 0;
        }

        int chunksPerMember = Resources.<RegionsFile>get(ResourceType.Regions).getRewardChunksPerMember();
        return MemberManager.getMembersOfRegion(region).size() * chunksPerMember;
    }

    /* Returns the sub areas by each member. */
    public static int getSubAreasByEachMember(Land region) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isRewardsEnabled()) {
            return 0;
        }

        int subAreasPerMember = Resources.<RegionsFile>get(ResourceType.Regions).getRewardSubAreasPerMember();
        return MemberManager.getMembersOfRegion(region).size() * subAreasPerMember;
    }

    /* Returns the chunks by play time. */
    public static int getChunksByPlayTime(OfflinePlayer player) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isRewardsEnabled()) {
            return 0;
        }

        if (player == null || (!player.hasPlayedBefore() && !player.isOnline())) {
            return 0;
        }

        long playerMinutes = getPlayerMinutes(player);
        List<Map<?, ?>> rewards = Resources.<RegionsFile>get(ResourceType.Regions).getConfig().getMapList("rewards.by-playtime");

        return getHighestRewardValue(rewards, playerMinutes, "chunks");
    }

    /* Returns the sub areas by play time. */
    public static int getSubAreasByPlayTime(OfflinePlayer player) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isRewardsEnabled()) {
            return 0;
        }

        if (player == null || (!player.hasPlayedBefore() && !player.isOnline())) {
            return 0;
        }

        long playerMinutes = getPlayerMinutes(player);
        List<Map<?, ?>> rewards = Resources.<RegionsFile>get(ResourceType.Regions).getConfig().getMapList("rewards.by-playtime");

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
            long requiredMinutes = calculateRequiredMinutes(entry);
            int rewardValue = getInt(entry, rewardKey);

            if (playerMinutes >= requiredMinutes && rewardValue > maxValue) {
                maxValue = rewardValue;
            }
        }

        return maxValue;
    }

    /* Calculates the required minutes. */
    private static long calculateRequiredMinutes(Map<?, ?> entry) {
        int minutes = getInt(entry, "minutes");
        int hours = getInt(entry, "hours");
        int days = getInt(entry, "days");

        return minutes + (hours * 60L) + (days * 24L * 60L);
    }

    /* Returns the int value. */
    private static int getInt(Map<?, ?> map, String key) {
        Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        return 0;
    }
}
