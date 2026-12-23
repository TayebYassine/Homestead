package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionRate;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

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
     *
     * @param id the id
     * @return the rate
     */
    public static RegionRate getRate(long id) {
        return Homestead.RATE_CACHE.get(id);
    }

    /**
     * Returns all ratings for a region.
     *
     * @param region the region
     * @return the rates of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionRate> getRatesOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRatesOfRegion(region.getUniqueId());
    }

    /**
     * Returns all ratings for a region ID.
     *
     * @param regionId the region id
     * @return the rates of region
     */
    public static List<RegionRate> getRatesOfRegion(long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of ratings.
     *
     * @return the rate count
     */
    public static int getRateCount() {
        return Homestead.RATE_CACHE.getAll().size();
    }

    /**
     * Returns the number of ratings for a region.
     *
     * @param region the region
     * @return the rate count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getRateCount(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRateCount(region.getUniqueId());
    }

    /**
     * Returns the number of ratings for a region ID.
     *
     * @param regionId the region id
     * @return the rate count
     */
    public static int getRateCount(long regionId) {
        return (int) Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId)
                .count();
    }


    /**
     * Adds a player's score (0 to 5) to a region, replacing any existing score.
     *
     * @param region the region
     * @param player the player
     * @param score the score
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void rateRegion(@NotNull Region region, @NotNull OfflinePlayer player, int score) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        rateRegion(region.getUniqueId(), player, score);
    }

    /**
     * Adds a player's score (0 to 5) to a region ID, replacing any existing score.
     *
     * @param regionId the region id
     * @param player the player
     * @param score the score
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void rateRegion(long regionId, @NotNull OfflinePlayer player, int score) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionRate rate = Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId && r.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(new RegionRate(regionId, player, score));

        rate.setRate(score);

        Homestead.RATE_CACHE.putOrUpdate(rate);
    }

    /**
     * Updates an existing rating or creates one, returning {@code true} if it already existed.
     *
     * @param player the player
     * @param region the region
     * @param score the score
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean updateRating(@NotNull OfflinePlayer player, @NotNull Region region, int score) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return updateRating(player, region.getUniqueId(), score);
    }

    /**
     * Updates an existing rating or creates one, returning {@code true} if it already existed.
     *
     * @param player the player
     * @param regionId the region id
     * @param score the score
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean updateRating(@NotNull OfflinePlayer player, long regionId, int score) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        boolean existed = hasRatedRegion(player, regionId);
        rateRegion(regionId, player, score);
        return existed;
    }

    /**
     * Returns the sum of all scores for a region.
     *
     * @param region the region
     * @return the total score
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getTotalScore(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getTotalScore(region.getUniqueId());
    }

    /**
     * Returns the sum of all scores for a region ID.
     *
     * @param regionId the region id
     * @return the total score
     */
    public static int getTotalScore(long regionId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getRegionId() == regionId)
                .mapToInt(RegionRate::getRate)
                .sum();
    }

    /**
     * Returns the average score for a region, or {@code 0.0} if it has no ratings.
     *
     * @param region the region
     * @return the average rating
     * @throws IllegalArgumentException if a parameter is null
     */
    public static double getAverageRating(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getAverageRating(region.getUniqueId());
    }

    /**
     * Returns the average score for a region ID, or {@code 0.0} if it has no ratings.
     *
     * @param regionId the region id
     * @return the average rating
     */
    public static double getAverageRating(long regionId) {
        List<RegionRate> rates = getRatesOfRegion(regionId);

        if (rates.isEmpty()) return 0.0;

        return rates.stream().mapToInt(RegionRate::getRate).average().orElse(0.0);
    }

    /**
     * Returns the average score rounded to the nearest integer.
     *
     * @param region the region
     * @return the average rating rounded
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getAverageRatingRounded(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getAverageRatingRounded(region.getUniqueId());
    }

    /**
     * Returns the average score rounded to the nearest integer.
     *
     * @param regionId the region id
     * @return the average rating rounded
     */
    public static int getAverageRatingRounded(long regionId) {
        return (int) Math.round(getAverageRating(regionId));
    }

    /**
     * Returns the most common score for a region, or {@code 0} if it has no ratings.
     *
     * @param region the region
     * @return the mode rating
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getModeRating(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getModeRating(region.getUniqueId());
    }

    /**
     * Returns the most common score for a region ID, or {@code 0} if it has no ratings.
     *
     * @param regionId the region id
     * @return the mode rating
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
     *
     * @param region the region
     * @return the rating distribution
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Map<Integer, Integer> getRatingDistribution(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRatingDistribution(region.getUniqueId());
    }

    /**
     * Returns a map of score to count for a region ID.
     *
     * @param regionId the region id
     * @return the rating distribution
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
     *
     * @param region the region
     * @param score the score
     * @return the rating percentage
     * @throws IllegalArgumentException if a parameter is null
     */
    public static double getRatingPercentage(@NotNull Region region, int score) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRatingPercentage(region.getUniqueId(), score);
    }

    /**
     * Returns the percentage of ratings with the given score, from 0.0 to 100.0.
     *
     * @param regionId the region id
     * @param score the score
     * @return the rating percentage
     */
    public static double getRatingPercentage(long regionId, int score) {
        int total = getRateCount(regionId);
        if (total == 0) return 0.0;
        int matching = getRatingDistribution(regionId).getOrDefault(score, 0);
        return (matching * 100.0) / total;
    }

    /**
     * Returns the highest-rated regions, best first.
     *
     * @param limit the limit
     * @return the top rated regions
     */
    public static List<Region> getTopRatedRegions(int limit) {
        return RegionManager.getAll().stream()
                .sorted(Comparator.<Region>comparingDouble(r -> getAverageRating(r.getUniqueId())).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns the lowest-rated regions, worst first.
     *
     * @param limit the limit
     * @return the lowest rated regions
     */
    public static List<Region> getLowestRatedRegions(int limit) {
        return RegionManager.getAll().stream()
                .sorted(Comparator.comparingDouble(r -> getAverageRating(r.getUniqueId())))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns all regions that have no ratings.
     *
     * @return the unrated regions
     */
    public static List<Region> getUnratedRegions() {
        return RegionManager.getAll().stream()
                .filter(r -> getRateCount(r.getUniqueId()) == 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns the average score a player gives across all regions, or {@code 0.0} if none.
     *
     * @param player the player
     * @return the player average rating
     * @throws IllegalArgumentException if a parameter is null
     */
    public static double getPlayerAverageRating(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getPlayerAverageRating(player.getUniqueId());
    }

    /**
     * Returns the average score a player gives across all regions, or {@code 0.0} if none.
     *
     * @param playerId the player id
     * @return the player average rating
     * @throws IllegalArgumentException if a parameter is null
     */
    public static double getPlayerAverageRating(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .mapToInt(RegionRate::getRate)
                .average()
                .orElse(0.0);
    }

    /**
     * Returns the IDs of all regions a player has rated.
     *
     * @param player the player
     * @return the regions rated by player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getRegionsRatedByPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getRegionsRatedByPlayer(player.getUniqueId());
    }

    /**
     * Returns the IDs of all regions a player has rated.
     *
     * @param playerId the player id
     * @return the regions rated by player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getRegionsRatedByPlayer(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(RegionRate::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Checks whether a player has rated a region.
     *
     * @param player the player
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasRatedRegion(@NotNull OfflinePlayer player, @NotNull Region region) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return hasRatedRegion(player, region.getUniqueId());
    }

    /**
     * Checks if a player has rated a region.
     *
     * @param player the player
     * @param regionId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasRatedRegion(@NotNull OfflinePlayer player, long regionId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return Homestead.RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getRegionId() == regionId && b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has rated a region using UUID only.
     *
     * @param playerId the player id
     * @param regionId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasRatedRegion(@NotNull UUID playerId, long regionId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getRegionId() == regionId && b.getPlayerId().equals(playerId));
    }

    /**
     * Retrieves a player's specific rating for a region.
     *
     * @param player the player
     * @param region the region
     * @return the player rate
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionRate getPlayerRate(@NotNull OfflinePlayer player, @NotNull Region region) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getPlayerRate(player, region.getUniqueId());
    }

    /**
     * Retrieves a player's specific rating for a region.
     *
     * @param player the player
     * @param regionId the region id
     * @return the player rate
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionRate getPlayerRate(@NotNull OfflinePlayer player, long regionId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return Homestead.RATE_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId && b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Deletes a specific player's rating for a region.
     *
     * @param player the player
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean deletePlayerRating(@NotNull OfflinePlayer player, @NotNull Region region) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return deletePlayerRating(player, region.getUniqueId());
    }

    /**
     * Deletes a specific player's rating for a region.
     *
     * @param player the player
     * @param regionId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean deletePlayerRating(@NotNull OfflinePlayer player, long regionId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionRate rate = getPlayerRate(player, regionId);
        if (rate == null) return false;
        Homestead.RATE_CACHE.remove(rate.getUniqueId());
        return true;
    }

    /**
     * Deletes all ratings submitted by a specific player.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int deleteAllRatingsByPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return deleteAllRatingsByPlayer(player.getUniqueId());
    }

    /**
     * Deletes all ratings submitted by a specific player.
     *
     * @param playerId the player id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int deleteAllRatingsByPlayer(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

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
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteAll(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        deleteAll(region.getUniqueId());
    }

    /**
     * Deletes all ratings sent to this region.
     *
     * @param regionId the region id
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
     *
     * @return the result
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
     * Removes all ratings whose region no longer exists; a player whose name is not known now may be known
     * again later.
     *
     * @return the result
     */
    public static int cleanupInvalidRatings() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionRate rate : Homestead.RATE_CACHE.getAll()) {
            boolean invalidRegion = rate.getRegion() == null;
            if (invalidRegion) {
                toRemove.add(rate.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
