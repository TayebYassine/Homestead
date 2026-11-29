package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionRate;
import org.bukkit.OfflinePlayer;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link RegionRate} entries for regions.
 */
public final class RateManager {
    private RateManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the rating with the given ID, or {@code null} if not found.
     */
    public static RegionRate getRate(long id) {
        return Homestead.RATE_CACHE.get(id);
    }

    /**
     * Returns all ratings for a region.
     */
    public static List<RegionRate> getRatesOfRegion(Region region) {
        return getRatesOfRegion(region.getUniqueId());
    }

    /**
     * Returns all ratings for a region ID.
     */
    public static List<RegionRate> getRatesOfRegion(long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of ratings.
     */
    public static int getRateCount() {
        return Homestead.RATE_CACHE.getAll().size();
    }

    /**
     * Returns the number of ratings for a region.
     */
    public static int getRateCount(Region region) {
        return getRateCount(region.getUniqueId());
    }

    /**
     * Returns the number of ratings for a region ID.
     */
    public static int getRateCount(long regionId) {
        return (int) Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId)
                .count();
    }


    /**
     * Adds a player's score (0 to 5) to a region, replacing any existing score.
     */
    public static void rateRegion(Region region, OfflinePlayer player, int score) {
        rateRegion(region.getUniqueId(), player, score);
    }

    /**
     * Adds a player's score (0 to 5) to a region ID, replacing any existing score.
     */
    public static void rateRegion(long regionId, OfflinePlayer player, int score) {
        RegionRate rate = Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId && r.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(new RegionRate(regionId, player, score));

        rate.setRate(score);

        Homestead.RATE_CACHE.putOrUpdate(rate);
    }

    /**
     * Updates an existing rating or creates one, returning {@code true} if it already existed.
     */
    public static boolean updateRating(OfflinePlayer player, Region region, int score) {
        return updateRating(player, region.getUniqueId(), score);
    }

    /**
     * Updates an existing rating or creates one, returning {@code true} if it already existed.
     */
    public static boolean updateRating(OfflinePlayer player, long regionId, int score) {
        boolean existed = hasRatedRegion(player, regionId);
        rateRegion(regionId, player, score);
        return existed;
    }

    /**
     * Returns the sum of all scores for a region.
     */
    public static int getTotalScore(Region region) {
        return getTotalScore(region.getUniqueId());
    }

    /**
     * Returns the sum of all scores for a region ID.
     */
    public static int getTotalScore(long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId)
                .mapToInt(RegionRate::getRate)
                .sum();
    }

    /**
     * Returns the average score for a region, or {@code 0.0} if it has no ratings.
     */
    public static double getAverageRating(Region region) {
        return getAverageRating(region.getUniqueId());
    }

    /**
     * Returns the average score for a region ID, or {@code 0.0} if it has no ratings.
     */
    public static double getAverageRating(long regionId) {
        List<RegionRate> rates = getRatesOfRegion(regionId);

        if (rates.isEmpty()) return 0.0;

        return rates.stream().mapToInt(RegionRate::getRate).average().orElse(0.0);
    }

    /**
     * Returns the average score rounded to the nearest integer.
     */
    public static int getAverageRatingRounded(Region region) {
        return getAverageRatingRounded(region.getUniqueId());
    }

    /**
     * Returns the average score rounded to the nearest integer.
     */
    public static int getAverageRatingRounded(long regionId) {
        return (int) Math.round(getAverageRating(regionId));
    }

    /**
     * Returns the most common score for a region, or {@code 0} if it has no ratings.
     */
    public static int getModeRating(Region region) {
        return getModeRating(region.getUniqueId());
    }

    /**
     * Returns the most common score for a region ID, or {@code 0} if it has no ratings.
     */
    public static int getModeRating(long regionId) {
        Map<Integer, Integer> frequency = getRatingDistribution(regionId);

        int mode = 0;
        int maxCount = 0;
        for (Map.Entry<Integer, Integer> entry : frequency.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                mode = entry.getKey();
            }
        }
        return mode;
    }

    /**
     * Returns a map of score to count for a region.
     */
    public static Map<Integer, Integer> getRatingDistribution(Region region) {
        return getRatingDistribution(region.getUniqueId());
    }

    /**
     * Returns a map of score to count for a region ID.
     */
    public static Map<Integer, Integer> getRatingDistribution(long regionId) {
        Map<Integer, Integer> distribution = new HashMap<>();
        for (RegionRate rate : getRatesOfRegion(regionId)) {
            distribution.merge(rate.getRate(), 1, Integer::sum);
        }
        return distribution;
    }

    /**
     * Returns the percentage of ratings with the given score, from 0.0 to 100.0.
     */
    public static double getRatingPercentage(Region region, int score) {
        return getRatingPercentage(region.getUniqueId(), score);
    }

    /**
     * Returns the percentage of ratings with the given score, from 0.0 to 100.0.
     */
    public static double getRatingPercentage(long regionId, int score) {
        int total = getRateCount(regionId);
        if (total == 0) return 0.0;
        int matching = getRatingDistribution(regionId).getOrDefault(score, 0);
        return (matching * 100.0) / total;
    }

    /**
     * Returns the highest-rated regions, best first.
     */
    public static List<Region> getTopRatedRegions(int limit) {
        return RegionManager.getAll().stream()
                .sorted(Comparator.<Region>comparingDouble(r -> getAverageRating(r.getUniqueId())).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns the lowest-rated regions, worst first.
     */
    public static List<Region> getLowestRatedRegions(int limit) {
        return RegionManager.getAll().stream()
                .sorted(Comparator.comparingDouble(r -> getAverageRating(r.getUniqueId())))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns all regions that have no ratings.
     */
    public static List<Region> getUnratedRegions() {
        return RegionManager.getAll().stream()
                .filter(r -> getRateCount(r.getUniqueId()) == 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns the average score a player gives across all regions, or {@code 0.0} if none.
     */
    public static double getPlayerAverageRating(OfflinePlayer player) {
        return getPlayerAverageRating(player.getUniqueId());
    }

    /**
     * Returns the average score a player gives across all regions, or {@code 0.0} if none.
     */
    public static double getPlayerAverageRating(UUID playerId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .mapToInt(RegionRate::getRate)
                .average()
                .orElse(0.0);
    }

    /**
     * Returns the IDs of all regions a player has rated.
     */
    public static List<Long> getRegionsRatedByPlayer(OfflinePlayer player) {
        return getRegionsRatedByPlayer(player.getUniqueId());
    }

    /**
     * Returns the IDs of all regions a player has rated.
     */
    public static List<Long> getRegionsRatedByPlayer(UUID playerId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(RegionRate::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Checks whether a player has rated a region.
     */
    public static boolean hasRatedRegion(OfflinePlayer player, Region region) {
        return hasRatedRegion(player, region.getUniqueId());
    }

    /**
     * Checks if a player has rated a region.
     */
    public static boolean hasRatedRegion(OfflinePlayer player, long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getRegionId() == regionId && b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has rated a region using UUID only.
     */
    public static boolean hasRatedRegion(UUID playerId, long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getRegionId() == regionId && b.getPlayerId().equals(playerId));
    }

    /**
     * Retrieves a player's specific rating for a region.
     */
    public static RegionRate getPlayerRate(OfflinePlayer player, Region region) {
        return getPlayerRate(player, region.getUniqueId());
    }

    /**
     * Retrieves a player's specific rating for a region.
     */
    public static RegionRate getPlayerRate(OfflinePlayer player, long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId && b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Deletes a specific player's rating for a region.
     */
    public static boolean deletePlayerRating(OfflinePlayer player, Region region) {
        return deletePlayerRating(player, region.getUniqueId());
    }

    /**
     * Deletes a specific player's rating for a region.
     */
    public static boolean deletePlayerRating(OfflinePlayer player, long regionId) {
        RegionRate rate = getPlayerRate(player, regionId);
        if (rate == null) return false;
        Homestead.RATE_CACHE.remove(rate.getUniqueId());
        return true;
    }

    /**
     * Deletes all ratings submitted by a specific player.
     */
    public static int deleteAllRatingsByPlayer(OfflinePlayer player) {
        return deleteAllRatingsByPlayer(player.getUniqueId());
    }

    /**
     * Deletes all ratings submitted by a specific player.
     */
    public static int deleteAllRatingsByPlayer(UUID playerId) {
        List<Long> toRemove = Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(RegionRate::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes all ratings sent to this region.
     */
    public static void deleteAll(Region region) {
        deleteAll(region.getUniqueId());
    }

    /**
     * Deletes all ratings sent to this region.
     */
    public static void deleteAll(long regionId) {
        List<Long> toRemove = Homestead.RATE_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId)
                .map(RegionRate::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
    }

    /**
     * Deletes every rating in the cache.
     */
    public static int deleteAllRatings() {
        List<Long> ids = Homestead.RATE_CACHE.getAll().stream()
                .map(RegionRate::getUniqueId)
                .toList();

        for (Long id : ids) {
            Homestead.RATE_CACHE.remove(id);
        }
        return ids.size();
    }

    /**
     * Removes all ratings with invalid references: - Players whose UUID no longer maps to a known player -
     * Regions that no longer exist.
     */
    public static int cleanupInvalidRatings() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionRate rate : Homestead.RATE_CACHE.getAll()) {
            OfflinePlayer player = rate.getPlayer();

            boolean invalidRegion = rate.getRegion() == null;
            boolean invalidPlayer = player == null || player.getName() == null;

            if (invalidRegion || invalidPlayer) {
                toRemove.add(rate.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
