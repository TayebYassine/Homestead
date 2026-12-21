package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Tracks the level and experience of a region.
 */
public final class Level {

    /**
     * Quadratic coefficient for the XP formula.
     */
    public static final double BASE = 5;

    /**
     * Linear coefficient for the XP formula.
     */
    public static final double COEFFICIENT = 50;

    /**
     * Constant term for the XP formula.
     */
    public static final double CONSTANT = 100;

    private final long id;
    private final long createdAt;
    private long regionId = -1L;
    private int level = 0;
    private long experience = 0L;
    private long totalExperience = 0L;

    /**
     * Creates a new level tracker with a generated snowflake ID.
     */
    public Level(long regionId) {
        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a level tracker from pre-existing data (deserialization).
     */
    public Level(long id, long regionId, int level, long experience, long totalExperience, long createdAt) {
        this.id = id;
        this.regionId = regionId;
        this.level = level;
        this.experience = experience;
        this.totalExperience = totalExperience;
        this.createdAt = createdAt;
    }

    /**
     * Calculates the XP required to reach a given level.
     */
    public static long getXpForLevel(int level) {
        if (level < 0) return 0;
        double xp = BASE * Math.pow(level, 2) + (COEFFICIENT * level) + CONSTANT;
        return (long) Math.floor(xp);
    }

    /**
     * Returns the unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the owning region ID.
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the owning region ID.
     */
    public void setRegionId(long regionId) {
        this.regionId = regionId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name safely.
     */
    public String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the current level.
     */
    public int getLevel() {
        return level;
    }

    /**
     * Sets the level directly.
     */
    public void setLevel(int level) {
        this.level = Math.max(0, level);
        this.experience = 0;
        update();
    }

    /**
     * Returns the current experience within the level.
     */
    public long getExperience() {
        return experience;
    }

    /**
     * Returns the lifetime experience earned.
     */
    public long getTotalExperience() {
        return totalExperience;
    }

    /**
     * Returns the total XP required to reach the current level from level 0.
     */
    public long getTotalXpForCurrentLevel() {
        long total = 0;
        for (int i = 0; i < this.level; i++) {
            total += getXpForLevel(i);
        }
        return total;
    }

    /**
     * Returns the XP required for the next level-up.
     */
    public long getXpForNextLevel() {
        return getXpForLevel(this.level);
    }

    /**
     * Returns the XP progress toward the next level.
     */
    public long getXpProgress() {
        return this.experience;
    }

    /**
     * Returns the XP remaining until the next level.
     */
    public long getXpRemaining() {
        long needed = getXpForNextLevel();
        return Math.max(0, needed - this.experience);
    }

    /**
     * Returns the progress percentage toward the next level.
     */
    public double getProgressPercentage() {
        long needed = getXpForNextLevel();
        if (needed == 0) return 100.0;
        return (double) this.experience / needed * 100.0;
    }

    /**
     * Adds experience.
     */
    public void addXp(long amount) {
        if (amount <= 0) return;

        this.experience += amount;
        this.totalExperience += amount;

        checkLevelUp();
        update();
    }

    /**
     * Sets the experience directly.
     */
    public void setXp(long experience) {
        this.experience = Math.max(0, experience);
        checkLevelUp();
        update();
    }

    /**
     * Removes experience.
     */
    public void removeXp(long amount) {
        if (amount <= 0) return;

        this.experience = Math.max(0, this.experience - amount);
        update();
    }

    /**
     * Resets the level to 0 and clear all experience.
     */
    public void reset() {
        this.level = 0;
        this.experience = 0;
        this.totalExperience = 0;
        update();
    }

    /* Checks the level up. */
    private void checkLevelUp() {
        long needed = getXpForNextLevel();

        while (this.experience >= needed && needed > 0) {
            this.experience -= needed;
            this.level++;
            onLevelUp();
            needed = getXpForNextLevel();
        }
    }

    /* Runs the level up logic. */
    private void onLevelUp() {
        Region region = Homestead.REGION_CACHE.get(this.regionId);

        if (region == null) return;

        if (region.getOwner() != null && region.getOwner().isOnline()) {
            Player owner = (Player) region.getOwner();

            Messages.send(owner, "common.level_up", this.level);
        }
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LEVEL_CACHE.update(this);
    }
}
