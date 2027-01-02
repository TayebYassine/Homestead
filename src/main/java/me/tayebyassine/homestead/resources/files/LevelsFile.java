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
     * Whether the land leveling system is enabled.
     *
     * @return Whether the land leveling system is enabled.
     */
    public boolean isEnabled() {
        return getBoolean("levels.enabled");
    }

    /**
     * Returns the timeout (in minutes) between level-up reward notifications.
     *
     * @return Timeout (in minutes) between level-up reward notifications.
     */
    public int getTimeout() {
        return getInt("levels.timeout", 0);
    }

    /**
     * Returns the minimum XP awarded for killing a specific entity type.
     *
     * @param entityType Type of the entity.
     * @return Minimum XP awarded for killing a specific entity type.
     */
    public int getKillXpMin(String entityType) {
        return getIntegerList("levels.on-kill-entity." + entityType)
                .stream().findFirst().orElse(0);
    }

    /**
     * Returns the maximum XP awarded for killing a specific entity type.
     *
     * @param entityType Type of the entity.
     * @return Maximum XP awarded for killing a specific entity type.
     */
    public int getKillXpMax(String entityType) {
        final java.util.List<Integer> range = getIntegerList("levels.on-kill-entity." + entityType);
        return range.size() >= 2 ? range.get(1) : range.stream().findFirst().orElse(0);
    }

    /**
     * Returns the claim-reward bonus for reaching a specific level.
     *
     * @param level Level number.
     * @return Claim-reward bonus for reaching a specific level.
     */
    public int getRewardClaims(int level) {
        return getInt("levels.rewards." + level + ".claims", 0);
    }

    /**
     * Returns the member-reward bonus for reaching a specific level.
     *
     * @param level Level number.
     * @return Member-reward bonus for reaching a specific level.
     */
    public int getRewardMembers(int level) {
        return getInt("levels.rewards." + level + ".members", 0);
    }

    /**
     * Returns the subset-area-reward bonus for reaching a specific level.
     *
     * @param level Level number.
     * @return Subset-area-reward bonus for reaching a specific level.
     */
    public int getRewardSubsetAreas(int level) {
        return getInt("levels.rewards." + level + ".subsetareas", 0);
    }

    /**
     * Returns the upkeep-reduction percentage for reaching a specific level.
     *
     * @param level Level number.
     * @return Upkeep-reduction percentage for reaching a specific level.
     */
    public int getRewardUpkeepReduction(int level) {
        return getInt("levels.rewards." + level + ".upkeep-reduction", 0);
    }
}
