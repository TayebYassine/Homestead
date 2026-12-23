package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.resources.ResourceFile;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Typed accessor for {@code levels.yml}.
 */
public final class LevelsFile extends ResourceFile {

    /* Creates a new LevelsFile instance. */
    public LevelsFile(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Whether the region leveling system is enabled.
     *
     * @return the result
     */
    public boolean isEnabled() {
        return getBoolean("levels.enabled");
    }

    /**
     * Returns the timeout (in minutes) between level-up reward notifications.
     *
     * @return the timeout
     */
    public int getTimeout() {
        return getInt("levels.timeout", 0);
    }

    /**
     * Returns the minimum XP awarded for killing a specific entity type.
     *
     * @param entityType the entity type
     * @return the kill xp min
     */
    public int getKillXpMin(String entityType) {
        return getIntegerList("levels.on-kill-entity." + entityType)
                .stream().findFirst().orElse(0);
    }

    /**
     * Returns the maximum XP awarded for killing a specific entity type.
     *
     * @param entityType the entity type
     * @return the kill xp max
     */
    public int getKillXpMax(String entityType) {
        java.util.List<Integer> range = getIntegerList("levels.on-kill-entity." + entityType);
        return range.size() >= 2 ? range.get(1) : range.stream().findFirst().orElse(0);
    }

    /**
     * Returns the chunk-reward bonus for reaching a specific level.
     *
     * @param level the level
     * @return the reward chunks
     */
    public int getRewardChunks(int level) {
        return getInt("levels.rewards." + level + ".chunks", 0);
    }

    /**
     * Returns the member-reward bonus for reaching a specific level.
     *
     * @param level the level
     * @return the reward members
     */
    public int getRewardMembers(int level) {
        return getInt("levels.rewards." + level + ".members", 0);
    }

    /**
     * Returns the sub-area-reward bonus for reaching a specific level.
     *
     * @param level the level
     * @return the reward sub areas
     */
    public int getRewardSubAreas(int level) {
        return getInt("levels.rewards." + level + ".subareas", 0);
    }

    /**
     * Returns the upkeep-reduction percentage for reaching a specific level.
     *
     * @param level the level
     * @return the reward upkeep reduction
     */
    public int getRewardUpkeepReduction(int level) {
        return getInt("levels.rewards." + level + ".upkeep-reduction", 0);
    }
}
