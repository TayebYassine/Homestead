package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Level;

import java.util.*;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/**
 * Manages {@link Level}.
 */
public final class LevelManager {
    private static final Random random = new Random();

    private LevelManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new level entry for a land.
     *
     * @param landId ID of the land.
     * @return New level entry for a land.
     */
    public static Level createLevel(long landId) {
        synchronized (Homestead.LEVEL_CACHE) {
            if (getLevelByLand(landId) != null) {
                return null;
            }

            final Level level = new Level(Homestead.getSnowflake().nextId(), landId, 0, 0, 0, System.currentTimeMillis());
            Homestead.LEVEL_CACHE.putOrUpdate(level);
            return level;
        }
    }

    /**
     * Returns an immutable view of every loaded level.
     *
     * @return Immutable view of every loaded level.
     */
    public static List<Level> getAll() {
        return Homestead.LEVEL_CACHE.getAll();
    }

    /**
     * Returns all land IDs that have a level entry.
     *
     * @return All land IDs that have a level entry.
     */
    public static List<Long> getAllLands() {
        return getAll().stream()
                .map(Level::getLandId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns level by land ID.
     *
     * @param landId ID of the land.
     * @return Level by land ID.
     */
    @Nullable
    public static Level getLevelByLand(long landId) {
        for (Level level : getAll()) {
            if (level.getLandId() == landId) {
                return level;
            }
        }
        return null;
    }

    /**
     * Retrieves the level with the exact ID, or null if none exists.
     *
     * @param id ID of the level.
     * @return Level with the exact ID, or null if none exists.
     */
    @Nullable
    public static Level findLevel(long id) {
        return Homestead.LEVEL_CACHE.get(id);
    }

    /**
     * Returns or create level for a land.
     *
     * @param landId ID of the land.
     * @return Or create level for a land.
     */
    public static Level getOrCreateLevel(long landId) {
        Level level = getLevelByLand(landId);
        if (level == null) {
            // The caches are keyed by the level, so this is the lock of the land.
            synchronized (Homestead.LEVEL_CACHE) {
                level = getLevelByLand(landId);
                if (level == null) {
                    level = createLevel(landId);
                }
            }
        }
        return level;
    }

    /**
     * Returns the number of levels in the server.
     *
     * @return Number of levels in the server.
     */
    public static int getLevelCount() {
        return Homestead.LEVEL_CACHE.getAll().size();
    }

    /**
     * Permanently deletes the specified level.
     *
     * @param id ID of the level.
     */
    public static void deleteLevel(long id) {
        Homestead.LEVEL_CACHE.remove(id);
    }

    /**
     * Deletes level by land ID.
     *
     * @param landId ID of the land.
     */
    public static void deleteLevelByLand(long landId) {
        final Level level = getLevelByLand(landId);
        if (level != null) {
            deleteLevel(level.getUniqueId());
        }
    }

    /**
     * Adds fixed XP to a land.
     *
     * @param landId ID of the land.
     * @param amount Amount to apply.
     */
    public static void addXp(long landId, long amount) {
        final Level level = getOrCreateLevel(landId);
        level.addXp(amount);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Adds XP as a percentage of the XP required for the next level.
     *
     * @param landId ID of the land.
     * @param percentage Percentage value.
     */
    public static void addXpPercentage(long landId, double percentage) {
        final Level level = getOrCreateLevel(landId);
        final long nextLevelXp = level.getXpForNextLevel();
        final long amount = (long) Math.floor(nextLevelXp * (percentage / 100.0));
        if (amount > 0) {
            level.addXp(amount);
            Homestead.LEVEL_CACHE.update(level);
        }
    }

    /**
     * Multiplies the current XP progress by a factor (useful for boosters).
     *
     * @param landId ID of the land.
     * @param factor Factor to apply.
     */
    public static void multiplyXp(long landId, double factor) {
        final Level level = getLevelByLand(landId);
        if (level == null) return;

        final long newXp = (long) Math.floor(level.getExperience() * factor);
        level.setXp(newXp);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Adds random XP between min and max (inclusive).
     *
     * @param landId ID of the land.
     * @param min Minimum value.
     * @param max Maximum value.
     * @return Newly added long.
     */
    public static long addRandomXp(long landId, double min, double max) {
        long minLong = (long) Math.floor(min);
        long maxLong = (long) Math.floor(max);

        if (minLong > maxLong) {
            final long temp = minLong;
            minLong = maxLong;
            maxLong = temp;
        }

        final long range = maxLong - minLong + 1;
        final long amount = minLong + (long) (random.nextDouble() * range);

        addXp(landId, amount);
        return amount;
    }

    /**
     * Adds random XP with integer bounds.
     *
     * @param landId ID of the land.
     * @param min Minimum value.
     * @param max Maximum value.
     * @return Newly added long.
     */
    public static long addRandomXp(long landId, long min, long max) {
        return addRandomXp(landId, (double) min, (double) max);
    }

    /**
     * Removes XP from a land (won't decrease level, only progress).
     *
     * @param landId ID of the land.
     * @param amount Amount to apply.
     */
    public static void removeXp(long landId, long amount) {
        final Level level = getLevelByLand(landId);
        if (level != null) {
            level.removeXp(amount);
            Homestead.LEVEL_CACHE.update(level);
        }
    }

    /**
     * Sets exact XP amount (triggers level re-calculation).
     *
     * @param landId ID of the land.
     * @param experience Experience amount.
     */
    public static void setXp(long landId, long experience) {
        final Level level = getOrCreateLevel(landId);
        level.setXp(experience);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Sets exact level (resets progress to 0).
     *
     * @param landId ID of the land.
     * @param level Level number.
     */
    public static void setLevel(long landId, int level) {
        final Level lvl = getOrCreateLevel(landId);
        lvl.setLevel(level);
        Homestead.LEVEL_CACHE.update(lvl);
    }

    /**
     * Grants multiple levels at once.
     *
     * @param landId ID of the land.
     * @param levels Levels to process.
     */
    public static void grantLevels(long landId, int levels) {
        if (levels <= 0) return;
        final Level level = getOrCreateLevel(landId);
        level.setLevel(level.getLevel() + levels);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Removes levels from a land without going below 0.
     *
     * @param landId ID of the land.
     * @param levels Levels to process.
     */
    public static void delevel(long landId, int levels) {
        if (levels <= 0) return;
        final Level level = getLevelByLand(landId);
        if (level == null) return;

        level.setLevel(Math.max(0, level.getLevel() - levels));
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Resets level to 0.
     *
     * @param landId ID of the land.
     */
    public static void resetLevel(long landId) {
        final Level level = getLevelByLand(landId);
        if (level != null) {
            level.reset();
            Homestead.LEVEL_CACHE.update(level);
        }
    }

    /**
     * Resets every level in the cache.
     *
     * @return Every level in the cache.
     */
    public static int resetAllLevels() {
        int count = 0;
        for (Level level : getAll()) {
            level.reset();
            Homestead.LEVEL_CACHE.update(level);
            count++;
        }
        return count;
    }

    /**
     * Returns the total accumulated XP (including spent on levels) for a land.
     *
     * @param landId ID of the land.
     * @return Total accumulated XP (including spent on levels) for a land.
     */
    public static long getTotalXpOfLand(long landId) {
        final Level level = getLevelByLand(landId);
        return level != null ? level.getTotalExperience() : 0L;
    }

    /**
     * Returns the current progress percentage toward the next level.
     *
     * @param landId ID of the land.
     * @return Current progress percentage toward the next level.
     */
    public static double getLevelProgressPercentage(long landId) {
        final Level level = getLevelByLand(landId);
        return level != null ? level.getProgressPercentage() : 0.0;
    }

    /**
     * Returns the remaining XP needed to reach the next level.
     *
     * @param landId ID of the land.
     * @return Remaining XP needed to reach the next level.
     */
    public static long getXpUntilNextLevel(long landId) {
        final Level level = getLevelByLand(landId);
        return level != null ? level.getXpRemaining() : 0L;
    }

    /**
     * Returns the XP required to reach a specific level from level 0.
     *
     * @param targetLevel Target level.
     * @return XP required to reach a specific level from level 0.
     */
    public static long getTotalXpForLevel(int targetLevel) {
        long total = 0;
        for (int i = 0; i < targetLevel; i++) {
            total += Level.getXpForLevel(i);
        }
        return total;
    }

    /**
     * Calculates the level difference between two lands.
     *
     * @param landIdA ID of the first land.
     * @param landIdB ID of the second land.
     * @return Level difference.
     */
    public static int getLevelDifference(long landIdA, long landIdB) {
        final Level a = getLevelByLand(landIdA);
        final Level b = getLevelByLand(landIdB);
        if (a == null || b == null) return 0;
        return a.getLevel() - b.getLevel();
    }

    /**
     * Returns the server-wide average land level.
     *
     * @return Server-wide average land level.
     */
    public static double getAverageLevel() {
        final List<Level> all = getAll();
        if (all.isEmpty()) return 0.0;

        long sum = 0;
        for (Level level : all) {
            sum += level.getLevel();
        }
        return (double) sum / all.size();
    }

    /**
     * Returns all land IDs at exactly the specified level.
     *
     * @param level Level number.
     * @return All land IDs at exactly the specified level.
     */
    public static List<Long> getLandsAtLevel(int level) {
        return getAll().stream()
                .filter(l -> l.getLevel() == level)
                .map(Level::getLandId)
                .collect(Collectors.toList());
    }

    /**
     * Returns all land IDs above the specified level threshold.
     *
     * @param minLevel Minimum level.
     * @return All land IDs above the specified level threshold.
     */
    public static List<Long> getLandsAboveLevel(int minLevel) {
        return getAll().stream()
                .filter(l -> l.getLevel() > minLevel)
                .map(Level::getLandId)
                .collect(Collectors.toList());
    }

    /**
     * Finds the land with the highest level.
     *
     * @return Highest level.
     */
    @Nullable
    public static Level getHighestLevel() {
        return getAll().stream()
                .max(Comparator.comparingInt(Level::getLevel)
                        .thenComparingLong(Level::getExperience))
                .orElse(null);
    }

    /**
     * Finds the land ID with the highest level.
     *
     * @return Highest level land.
     */
    public static long getHighestLevelLand() {
        final Level highest = getHighestLevel();
        return highest != null ? highest.getLandId() : -1L;
    }

    /**
     * Returns a histogram of level distribution.
     *
     * @return Histogram of level distribution.
     */
    public static Map<Integer, Integer> getLevelDistribution() {
        final Map<Integer, Integer> distribution = new HashMap<>();
        for (Level level : getAll()) {
            distribution.merge(level.getLevel(), 1, Integer::sum);
        }
        return distribution;
    }

    /**
     * Checks if a land has reached or exceeded a maximum level cap.
     *
     * @param landId ID of the land.
     * @param maxLevel Maximum level.
     * @return Whether a land has reached or exceeded a maximum level cap.
     */
    public static boolean isMaxLevel(long landId, int maxLevel) {
        final Level level = getLevelByLand(landId);
        return level != null && level.getLevel() >= maxLevel;
    }

    /**
     * Returns how many milliseconds ago the level entry was created.
     *
     * @param landId ID of the land.
     * @return Number of milliseconds ago the level entry was created.
     */
    public static long getLevelAge(long landId) {
        final Level level = getLevelByLand(landId);
        return level != null ? System.currentTimeMillis() - level.getCreatedAt() : -1L;
    }


    /**
     * Returns all land IDs at exactly the specified level.
     *
     * @return All land IDs at exactly the specified level.
     */
    public static List<Long> getLandsAtLevel() {
        return getAll().stream()
                .map(Level::getLandId)
                .collect(Collectors.toList());
    }


    /**
     * Returns top levels sorted by level (desc), then by XP (desc).
     *
     * @param limit Maximum number of entries to return.
     * @return Top levels sorted by level (desc), then by XP (desc).
     */
    public static List<Level> getTopLevels(int limit) {
        final List<Level> sorted = new ArrayList<>(getAll());
        sorted.sort((a, b) -> {
            if (a.getLevel() != b.getLevel()) {
                return Integer.compare(b.getLevel(), a.getLevel());
            }
            return Long.compare(b.getExperience(), a.getExperience());
        });
        return sorted.size() > limit ? sorted.subList(0, limit) : sorted;
    }

    /**
     * Returns land's rank on leaderboard.
     *
     * @param landId ID of the land.
     * @return Land's rank on leaderboard.
     */
    public static int getRank(long landId) {
        final Level target = getLevelByLand(landId);
        if (target == null) return -1;

        int rank = 1;
        for (Level level : getAll()) {
            if (level.getUniqueId() == target.getUniqueId()) continue;

            if (level.getLevel() > target.getLevel()) {
                rank++;
            } else if (level.getLevel() == target.getLevel() &&
                    level.getExperience() > target.getExperience()) {
                rank++;
            }
        }
        return rank;
    }


    /**
     * Removes all level entries with invalid references: - Lands that no longer exist.
     *
     * @return Number of removed All level entries.
     */
    public static int cleanupInvalidLevels() {
        final List<Long> toRemove = new ArrayList<>();

        for (Level level : Homestead.LEVEL_CACHE.getAll()) {
            final boolean invalidLand = level.getLand() == null;

            if (invalidLand) {
                toRemove.add(level.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.LEVEL_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
