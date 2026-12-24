package me.tayebyassine.homestead.util.minecraft.rewards;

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

/* Rewards for region levels. */
public final class LevelRewards {
    /* Creates a new LevelRewards instance. */
    private LevelRewards() {
    }

    /* Returns the chunks by level. */
    public static int getChunksByLevel(Land region) {
        return getHighestLevelReward(region, "chunks");
    }

    /* Returns the members by level. */
    public static int getMembersByLevel(Land region) {
        return getHighestLevelReward(region, "members");
    }

    /* Returns the sub areas by level. */
    public static int getSubAreasByLevel(Land region) {
        return getHighestLevelReward(region, "subset_areas");
    }

    /* Returns the upkeep reduction for the level. */
    public static int getUpkeepReductionByLevel(Land region) {
        int reduction = getHighestLevelReward(region, "upkeep-reduction");
        return Math.min(reduction, 100);
    }

    /* Returns the rewards for the level. */
    public static Map<String, Integer> getRewardsAtLevel(int targetLevel) {
        Map<String, Integer> result = new HashMap<>();
        result.put("chunks", 0);
        result.put("members", 0);
        result.put("subset_areas", 0);
        result.put("upkeep-reduction", 0);

        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            return result;
        }

        ConfigurationSection rewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.rewards");

        if (rewards == null) {
            return result;
        }

        String levelKey = String.valueOf(targetLevel);
        ConfigurationSection levelReward = rewards.getConfigurationSection(levelKey);

        if (levelReward != null) {
            result.put("chunks", levelReward.getInt("chunks", 0));
            result.put("members", levelReward.getInt("members", 0));
            result.put("subset_areas", levelReward.getInt("subset_areas", 0));
            result.put("upkeep-reduction", levelReward.getInt("upkeep-reduction", 0));
        }

        return result;
    }

    /* Returns the highest level reward. */
    private static int getHighestLevelReward(Land region, String rewardKey) {
        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            return 0;
        }

        Level level = LevelManager.getLevelByRegion(region.getUniqueId());
        if (level == null) {
            return 0;
        }

        int currentLevel = level.getLevel();
        ConfigurationSection rewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.rewards");

        if (rewards == null) {
            return 0;
        }

        int maxReward = 0;

        for (String levelKey : rewards.getKeys(false)) {
            int requiredLevel = parseInt(levelKey);

            if (currentLevel < requiredLevel) {
                continue;
            }

            ConfigurationSection reward = rewards.getConfigurationSection(levelKey);
            if (reward == null) {
                continue;
            }

            int rewardValue = reward.getInt(rewardKey, 0);
            maxReward = Math.max(maxReward, rewardValue);
        }

        return maxReward;
    }

    /* Checks whether the entity type has an entity kill reward. */
    public static boolean hasEntityKillReward(EntityType entityType) {
        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            return false;
        }

        ConfigurationSection killRewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.on-kill-entity");

        if (killRewards == null) {
            return false;
        }

        String entityName = entityType.name();

        if (!killRewards.contains(entityName)) {
            return false;
        }

        List<?> values = killRewards.getList(entityName);
        return values != null && values.size() == 2;
    }

    /* Returns the entity kill reward. */
    public static int[] getEntityKillReward(EntityType entityType) {
        if (!hasEntityKillReward(entityType)) {
            return null;
        }

        ConfigurationSection killRewards = Resources.<LevelsFile>get(ResourceType.Levels).getConfig()
                .getConfigurationSection("levels.on-kill-entity");

        if (killRewards == null) {
            return null;
        }

        String entityName = entityType.name();
        List<?> values = killRewards.getList(entityName);

        if (values == null || values.size() != 2) {
            return null;
        }

        try {
            int min = ((Number) values.get(0)).intValue();
            int max = ((Number) values.get(1)).intValue();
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