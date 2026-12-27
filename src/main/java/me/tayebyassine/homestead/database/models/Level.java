package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Tracks the level and experience of a land.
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
    private long landId = -1L;
    private int level = 0;
    private long experience = 0L;
    private long totalExperience = 0L;

    /**
     * Creates a new level tracker with a generated snowflake ID.
     *
     * @param landId ID of the land.
     */
    public Level(long landId) {
        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a level tracker from pre-existing data (deserialization).
     *
     * @param id ID of the level.
     * @param landId ID of the land.
     * @param level Level number.
     * @param experience Experience amount.
     * @param totalExperience Total experience amount.
     * @param createdAt Creation timestamp in epoch milliseconds.
     */
    public Level(long id, long landId, int level, long experience, long totalExperience, long createdAt) {
        this.id = id;
        this.landId = landId;
        this.level = level;
        this.experience = experience;
        this.totalExperience = totalExperience;
        this.createdAt = createdAt;
    }

    /**
     * Calculates the XP required to reach a given level.
     *
     * @param level Level number.
     * @return Xp for level.
     */
    public static long getXpForLevel(int level) {
        if (level < 0) return 0;
        final double xp = BASE * Math.pow(level, 2) + (COEFFICIENT * level) + CONSTANT;
        return (long) Math.floor(xp);
    }

    /**
     * Returns the unique snowflake ID.
     *
     * @return Unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp.
     *
     * @return Creation timestamp.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the owning land ID.
     *
     * @return Owning land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the owning land ID.
     *
     * @param landId ID of the land.
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the parent land from the cache.
     *
     * @return Parent land from the cache.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the parent land's name safely.
     *
     * @return Parent land's name safely.
     */
    public String getLandName() {
        final Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the current level.
     *
     * @return Current level.
     */
    public int getLevel() {
        return level;
    }

    /**
     * Sets the level directly.
     *
     * @param level Level number.
     */
    public void setLevel(int level) {
        this.level = Math.max(0, level);
        this.experience = 0;
        update();
    }

    /**
     * Returns the current experience within the level.
     *
     * @return Current experience within the level.
     */
    public long getExperience() {
        return experience;
    }

    /**
     * Returns the lifetime experience earned.
     *
     * @return Lifetime experience earned.
     */
    public long getTotalExperience() {
        return totalExperience;
    }

    /**
     * Returns the total XP required to reach the current level from level 0.
     *
     * @return Total XP required to reach the current level from level 0.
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
     *
     * @return XP required for the next level-up.
     */
    public long getXpForNextLevel() {
        return getXpForLevel(this.level);
    }

    /**
     * Returns the XP progress toward the next level.
     *
     * @return XP progress toward the next level.
     */
    public long getXpProgress() {
        return this.experience;
    }

    /**
     * Returns the XP remaining until the next level.
     *
     * @return XP remaining until the next level.
     */
    public long getXpRemaining() {
        final long needed = getXpForNextLevel();
        return Math.max(0, needed - this.experience);
    }

    /**
     * Returns the progress percentage toward the next level.
     *
     * @return Progress percentage toward the next level.
     */
    public double getProgressPercentage() {
        final long needed = getXpForNextLevel();
        if (needed == 0) return 100.0;
        return (double) this.experience / needed * 100.0;
    }

    /**
     * Adds experience.
     *
     * @param amount Experience amount to add.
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
     *
     * @param experience Experience amount.
     */
    public void setXp(long experience) {
        this.experience = Math.max(0, experience);
        checkLevelUp();
        update();
    }

    /**
     * Removes experience.
     *
     * @param amount Experience amount to remove.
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
        final Land land = Homestead.LAND_CACHE.get(this.landId);

        if (land == null) return;

        if (land.getOwner() != null && land.getOwner().isOnline()) {
            final Player owner = (Player) land.getOwner();

            Messages.send(owner, "common.level_up", this.level);
        }
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LEVEL_CACHE.update(this);
    }
}
