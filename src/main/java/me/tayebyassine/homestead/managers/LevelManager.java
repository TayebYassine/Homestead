package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Level;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link Level}.
 */
public final class LevelManager {
    private static final Random random = new Random();

    private LevelManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new level entry for a region.
     *
     * @param regionId the region id
     * @return the result
     */
    public static Level createLevel(long regionId) {
        synchronized (Homestead.LEVEL_CACHE) {
            if (getLevelByRegion(regionId) != null) {
                return null;
            }

            Level level = new Level(Homestead.getSnowflake().nextId(), regionId, 0, 0, 0, System.currentTimeMillis());
            Homestead.LEVEL_CACHE.putOrUpdate(level);
            return level;
        }
    }

    /**
     * Returns an immutable view of every loaded level.
     *
     * @return the all
     */
    public static List<Level> getAll() {
        return Homestead.LEVEL_CACHE.getAll();
    }

    /**
     * Returns all region IDs that have a level entry.
     *
     * @return the all regions
     */
    public static List<Long> getAllRegions() {
        return getAll().stream()
                .map(Level::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns level by region ID.
     *
     * @param regionId the region id
     * @return the level by region
     */
    public static Level getLevelByRegion(long regionId) {
        for (Level level : getAll()) {
            if (level.getRegionId() == regionId) {
                return level;
            }
        }
        return null;
    }

    /**
     * Retrieves the level with the exact ID, or null if none exists.
     *
     * @param id the id
     * @return the result
     */
    public static Level findLevel(long id) {
        return Homestead.LEVEL_CACHE.get(id);
    }

    /**
     * Returns or create level for a region.
     *
     * @param regionId the region id
     * @return the or create level
     */
    public static Level getOrCreateLevel(long regionId) {
        Level level = getLevelByRegion(regionId);
        if (level == null) {
            // The caches are keyed by the level, so this is the lock of the region.
            synchronized (Homestead.LEVEL_CACHE) {
                level = getLevelByRegion(regionId);
                if (level == null) {
                    level = createLevel(regionId);
                }
            }
        }
        return level;
    }

    /**
     * Returns the number of levels in the server.
     *
     * @return the level count
     */
    public static int getLevelCount() {
        return Homestead.LEVEL_CACHE.getAll().size();
    }

    /**
     * Permanently deletes the specified level.
     *
     * @param id the id
     */
    public static void deleteLevel(long id) {
        Homestead.LEVEL_CACHE.remove(id);
    }

    /**
     * Deletes level by region ID.
     *
     * @param regionId the region id
     */
    public static void deleteLevelByRegion(long regionId) {
        Level level = getLevelByRegion(regionId);
        if (level != null) {
            deleteLevel(level.getUniqueId());
        }
    }

    /**
     * Adds fixed XP to a region.
     *
     * @param regionId the region id
     * @param amount the amount
     */
    public static void addXp(long regionId, long amount) {
        Level level = getOrCreateLevel(regionId);
        level.addXp(amount);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Adds XP as a percentage of the XP required for the next level.
     *
     * @param regionId the region id
     * @param percentage the percentage
     */
    public static void addXpPercentage(long regionId, double percentage) {
        Level level = getOrCreateLevel(regionId);
        long nextLevelXp = level.getXpForNextLevel();
        long amount = (long) Math.floor(nextLevelXp * (percentage / 100.0));
        if (amount > 0) {
            level.addXp(amount);
            Homestead.LEVEL_CACHE.update(level);
        }
    }

    /**
     * Multiplies the current XP progress by a factor (useful for boosters).
     *
     * @param regionId the region id
     * @param factor the factor
     */
    public static void multiplyXp(long regionId, double factor) {
        Level level = getLevelByRegion(regionId);
        if (level == null) return;

        long newXp = (long) Math.floor(level.getExperience() * factor);
        level.setXp(newXp);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Adds random XP between min and max (inclusive).
     *
     * @param regionId the region id
     * @param min the min
     * @param max the max
     * @return the result
     */
    public static long addRandomXp(long regionId, double min, double max) {
        long minLong = (long) Math.floor(min);
        long maxLong = (long) Math.floor(max);

        if (minLong > maxLong) {
            long temp = minLong;
            minLong = maxLong;
            maxLong = temp;
        }

        long range = maxLong - minLong + 1;
        long amount = minLong + (long) (random.nextDouble() * range);

        addXp(regionId, amount);
        return amount;
    }

    /**
     * Adds random XP with integer bounds.
     *
     * @param regionId the region id
     * @param min the min
     * @param max the max
     * @return the result
     */
    public static long addRandomXp(long regionId, long min, long max) {
        return addRandomXp(regionId, (double) min, (double) max);
    }

    /**
     * Removes XP from a region (won't decrease level, only progress).
     *
     * @param regionId the region id
     * @param amount the amount
     */
    public static void removeXp(long regionId, long amount) {
        Level level = getLevelByRegion(regionId);
        if (level != null) {
            level.removeXp(amount);
            Homestead.LEVEL_CACHE.update(level);
        }
    }

    /**
     * Sets exact XP amount (triggers level re-calculation).
     *
     * @param regionId the region id
     * @param experience the experience
     */
    public static void setXp(long regionId, long experience) {
        Level level = getOrCreateLevel(regionId);
        level.setXp(experience);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Sets exact level (resets progress to 0).
     *
     * @param regionId the region id
     * @param level the level
     */
    public static void setLevel(long regionId, int level) {
        Level lvl = getOrCreateLevel(regionId);
        lvl.setLevel(level);
        Homestead.LEVEL_CACHE.update(lvl);
    }

    /**
     * Grants multiple levels at once.
     *
     * @param regionId the region id
     * @param levels the levels
     */
    public static void grantLevels(long regionId, int levels) {
        if (levels <= 0) return;
        Level level = getOrCreateLevel(regionId);
        level.setLevel(level.getLevel() + levels);
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Removes levels from a region without going below 0.
     *
     * @param regionId the region id
     * @param levels the levels
     */
    public static void delevel(long regionId, int levels) {
        if (levels <= 0) return;
        Level level = getLevelByRegion(regionId);
        if (level == null) return;

        level.setLevel(Math.max(0, level.getLevel() - levels));
        Homestead.LEVEL_CACHE.update(level);
    }

    /**
     * Resets level to 0.
     *
     * @param regionId the region id
     */
    public static void resetLevel(long regionId) {
        Level level = getLevelByRegion(regionId);
        if (level != null) {
            level.reset();
            Homestead.LEVEL_CACHE.update(level);
        }
    }

    /**
     * Resets every level in the cache.
     *
     * @return the result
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
     * Returns the total accumulated XP (including spent on levels) for a region.
     *
     * @param regionId the region id
     * @return the total xp of region
     */
    public static long getTotalXpOfRegion(long regionId) {
        Level level = getLevelByRegion(regionId);
        return level != null ? level.getTotalExperience() : 0L;
    }

    /**
     * Returns the current progress percentage toward the next level.
     *
     * @param regionId the region id
     * @return the level progress percentage
     */
    public static double getLevelProgressPercentage(long regionId) {
        Level level = getLevelByRegion(regionId);
        return level != null ? level.getProgressPercentage() : 0.0;
    }

    /**
     * Returns the remaining XP needed to reach the next level.
     *
     * @param regionId the region id
     * @return the xp until next level
     */
    public static long getXpUntilNextLevel(long regionId) {
        Level level = getLevelByRegion(regionId);
        return level != null ? level.getXpRemaining() : 0L;
    }

    /**
     * Returns the XP required to reach a specific level from level 0.
     *
     * @param targetLevel the target level
     * @return the total xp for level
     */
    public static long getTotalXpForLevel(int targetLevel) {
        long total = 0;
        for (int i = 0; i < targetLevel; i++) {
            total += Level.getXpForLevel(i);
        }
        return total;
    }

    /**
     * Calculates the level difference between two regions.
     *
     * @param regionIdA the region id a
     * @param regionIdB the region id b
     * @return the level difference
     */
    public static int getLevelDifference(long regionIdA, long regionIdB) {
        Level a = getLevelByRegion(regionIdA);
        Level b = getLevelByRegion(regionIdB);
        if (a == null || b == null) return 0;
        return a.getLevel() - b.getLevel();
    }

    /**
     * Returns the server-wide average region level.
     *
     * @return the average level
     */
    public static double getAverageLevel() {
        List<Level> all = getAll();
        if (all.isEmpty()) return 0.0;

        long sum = 0;
        for (Level level : all) {
            sum += level.getLevel();
        }
        return (double) sum / all.size();
    }

    /**
     * Returns all region IDs at exactly the specified level.
     *
     * @param level the level
     * @return the regions at level
     */
    public static List<Long> getRegionsAtLevel(int level) {
        return getAll().stream()
                .filter(l -> l.getLevel() == level)
                .map(Level::getRegionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns all region IDs above the specified level threshold.
     *
     * @param minLevel the min level
     * @return the regions above level
     */
    public static List<Long> getRegionsAboveLevel(int minLevel) {
        return getAll().stream()
                .filter(l -> l.getLevel() > minLevel)
                .map(Level::getRegionId)
                .collect(Collectors.toList());
    }

    /**
     * Finds the region with the highest level.
     *
     * @return the highest level
     */
    public static Level getHighestLevel() {
        return getAll().stream()
                .max(Comparator.comparingInt(Level::getLevel)
                        .thenComparingLong(Level::getExperience))
                .orElse(null);
    }

    /**
     * Finds the region ID with the highest level.
     *
     * @return the highest level region
     */
    public static long getHighestLevelRegion() {
        Level highest = getHighestLevel();
        return highest != null ? highest.getRegionId() : -1L;
    }

    /**
     * Returns a histogram of level distribution.
     *
     * @return the level distribution
     */
    public static Map<Integer, Integer> getLevelDistribution() {
        Map<Integer, Integer> distribution = new HashMap<>();
        for (Level level : getAll()) {
            distribution.merge(level.getLevel(), 1, Integer::sum);
        }
        return distribution;
    }

    /**
     * Checks if a region has reached or exceeded a maximum level cap.
     *
     * @param regionId the region id
     * @param maxLevel the max level
     * @return the result
     */
    public static boolean isMaxLevel(long regionId, int maxLevel) {
        Level level = getLevelByRegion(regionId);
        return level != null && level.getLevel() >= maxLevel;
    }

    /**
     * Returns how many milliseconds ago the level entry was created.
     *
     * @param regionId the region id
     * @return the level age
     */
    public static long getLevelAge(long regionId) {
        Level level = getLevelByRegion(regionId);
        return level != null ? System.currentTimeMillis() - level.getCreatedAt() : -1L;
    }


    /**
     * Returns all region IDs at exactly the specified level.
     *
     * @return the regions at level
     */
    public static List<Long> getRegionsAtLevel() {
        return getAll().stream()
                .map(Level::getRegionId)
                .collect(Collectors.toList());
    }


    /**
     * Returns top levels sorted by level (desc), then by XP (desc).
     *
     * @param limit the limit
     * @return the top levels
     */
    public static List<Level> getTopLevels(int limit) {
        List<Level> sorted = new ArrayList<>(getAll());
        sorted.sort((a, b) -> {
            if (a.getLevel() != b.getLevel()) {
                return Integer.compare(b.getLevel(), a.getLevel());
            }
            return Long.compare(b.getExperience(), a.getExperience());
        });
        return sorted.size() > limit ? sorted.subList(0, limit) : sorted;
    }

    /**
     * Returns region's rank on leaderboard.
     *
     * @param regionId the region id
     * @return the rank
     */
    public static int getRank(long regionId) {
        Level target = getLevelByRegion(regionId);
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
     * Removes all level entries with invalid references: - Regions that no longer exist.
     *
     * @return the result
     */
    public static int cleanupInvalidLevels() {
        List<Long> toRemove = new ArrayList<>();

        for (Level level : Homestead.LEVEL_CACHE.getAll()) {
            boolean invalidRegion = level.getRegion() == null;

            if (invalidRegion) {
                toRemove.add(level.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.LEVEL_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
