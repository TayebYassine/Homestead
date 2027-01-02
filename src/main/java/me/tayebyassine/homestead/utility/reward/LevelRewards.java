package me.tayebyassine.homestead.utility.reward;

import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.database.models.Level;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LevelsFile;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* Rewards for land levels. */
public final class LevelRewards {
    private LevelRewards() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the claims by level. */
    public static int getClaimsByLevel(Land land) {
        return getHighestLevelReward(land, "claims");
    }

    /* Returns the members by level. */
    public static int getMembersByLevel(Land land) {
        return getHighestLevelReward(land, "members");
    }

    /* Returns the subset areas by level. */
    public static int getSubsetAreasByLevel(Land land) {
        return getHighestLevelReward(land, "subset_areas");
    }

    /* Returns the upkeep reduction for the level. */
    public static int getUpkeepReductionByLevel(Land land) {
        final int reduction = getHighestLevelReward(land, "upkeep-reduction");
        return Math.min(reduction, 100);
    }

    /* Returns the rewards for the level. */
    public static Map<String, Integer> getRewardsAtLevel(int targetLevel) {
        final Map<String, Integer> result = new HashMap<>();
        result.put("claims", 0);
        result.put("members", 0);
        result.put("subset_areas", 0);
        result.put("upkeep-reduction", 0);

        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            return result;
        }

        final ConfigurationSection rewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.rewards");

        if (rewards == null) {
            return result;
        }

        final String levelKey = String.valueOf(targetLevel);
        final ConfigurationSection levelReward = rewards.getConfigurationSection(levelKey);

        if (levelReward != null) {
            result.put("claims", levelReward.getInt("claims", 0));
            result.put("members", levelReward.getInt("members", 0));
            result.put("subset_areas", levelReward.getInt("subset_areas", 0));
            result.put("upkeep-reduction", levelReward.getInt("upkeep-reduction", 0));
        }

        return result;
    }

    /* Returns the highest level reward. */
    private static int getHighestLevelReward(Land land, String rewardKey) {
        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            return 0;
        }

        final Level level = LevelManager.getLevelByLand(land.getUniqueId());
        if (level == null) {
            return 0;
        }

        final int currentLevel = level.getLevel();
        final ConfigurationSection rewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.rewards");

        if (rewards == null) {
            return 0;
        }

        int maxReward = 0;

        for (String levelKey : rewards.getKeys(false)) {
            final int requiredLevel = parseInt(levelKey);

            if (currentLevel < requiredLevel) {
                continue;
            }

            final ConfigurationSection reward = rewards.getConfigurationSection(levelKey);
            if (reward == null) {
                continue;
            }

            final int rewardValue = reward.getInt(rewardKey, 0);
            maxReward = Math.max(maxReward, rewardValue);
        }

        return maxReward;
    }

    /* Checks whether the entity type has an entity kill reward. */
    public static boolean hasEntityKillReward(EntityType entityType) {
        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            return false;
        }

        final ConfigurationSection killRewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.on-kill-entity");

        if (killRewards == null) {
            return false;
        }

        final String entityName = entityType.name();

        if (!killRewards.contains(entityName)) {
            return false;
        }

        final List<?> values = killRewards.getList(entityName);
        return values != null && values.size() == 2;
    }

    /* Returns the entity kill reward. */
    public static int[] getEntityKillReward(EntityType entityType) {
        if (!hasEntityKillReward(entityType)) {
            return null;
        }

        final ConfigurationSection killRewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.on-kill-entity");

        if (killRewards == null) {
            return null;
        }

        final String entityName = entityType.name();
        final List<?> values = killRewards.getList(entityName);

        if (values == null || values.size() != 2) {
            return null;
        }

        try {
            final int min = ((Number) values.get(0)).intValue();
            final int max = ((Number) values.get(1)).intValue();
            return new int[]{min, max};
        } catch (Exception e) {
            return null;
        }
    }

    /* Parses the int. */
    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}