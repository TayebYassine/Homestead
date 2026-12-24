package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandRate;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link LandRate} entries for regions.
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
    public static LandRate getRate(long id) {
        return Homestead.LAND_RATE_CACHE.get(id);
    }

    /**
     * Returns all ratings for a region.
     *
     * @param region the region
     * @return the rates of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<LandRate> getRatesOfRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRatesOfRegion(region.getUniqueId());
    }

    /**
     * Returns all ratings for a region ID.
     *
     * @param landId the region id
     * @return the rates of region
     */
    public static List<LandRate> getRatesOfRegion(long landId) {
        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of ratings.
     *
     * @return the rate count
     */
    public static int getRateCount() {
        return Homestead.LAND_RATE_CACHE.getAll().size();
    }

    /**
     * Returns the number of ratings for a region.
     *
     * @param region the region
     * @return the rate count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getRateCount(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRateCount(region.getUniqueId());
    }

    /**
     * Returns the number of ratings for a region ID.
     *
     * @param landId the region id
     * @return the rate count
     */
    public static int getRateCount(long landId) {
        return (int) Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId)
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
    public static void rateRegion(@NotNull Land region, @NotNull OfflinePlayer player, int score) {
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
     * @param landId the region id
     * @param player the player
     * @param score the score
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void rateRegion(long landId, @NotNull OfflinePlayer player, int score) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        LandRate rate = Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId && r.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(new LandRate(landId, player, score));

        rate.setRate(score);

        Homestead.LAND_RATE_CACHE.putOrUpdate(rate);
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
    public static boolean updateRating(@NotNull OfflinePlayer player, @NotNull Land region, int score) {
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
     * @param landId the region id
     * @param score the score
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean updateRating(@NotNull OfflinePlayer player, long landId, int score) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        boolean existed = hasRatedRegion(player, landId);
        rateRegion(landId, player, score);
        return existed;
    }

    /**
     * Returns the sum of all scores for a region.
     *
     * @param region the region
     * @return the total score
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getTotalScore(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getTotalScore(region.getUniqueId());
    }

    /**
     * Returns the sum of all scores for a region ID.
     *
     * @param landId the region id
     * @return the total score
     */
    public static int getTotalScore(long landId) {
        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId)
                .mapToInt(LandRate::getRate)
                .sum();
    }

    /**
     * Returns the average score for a region, or {@code 0.0} if it has no ratings.
     *
     * @param region the region
     * @return the average rating
     * @throws IllegalArgumentException if a parameter is null
     */
    public static double getAverageRating(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getAverageRating(region.getUniqueId());
    }

    /**
     * Returns the average score for a region ID, or {@code 0.0} if it has no ratings.
     *
     * @param landId the region id
     * @return the average rating
     */
    public static double getAverageRating(long landId) {
        List<LandRate> rates = getRatesOfRegion(landId);

        if (rates.isEmpty()) return 0.0;

        return rates.stream().mapToInt(LandRate::getRate).average().orElse(0.0);
    }

    /**
     * Returns the average score rounded to the nearest integer.
     *
     * @param region the region
     * @return the average rating rounded
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getAverageRatingRounded(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getAverageRatingRounded(region.getUniqueId());
    }

    /**
     * Returns the average score rounded to the nearest integer.
     *
     * @param landId the region id
     * @return the average rating rounded
     */
    public static int getAverageRatingRounded(long landId) {
        return (int) Math.round(getAverageRating(landId));
    }

    /**
     * Returns the most common score for a region, or {@code 0} if it has no ratings.
     *
     * @param region the region
     * @return the mode rating
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getModeRating(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getModeRating(region.getUniqueId());
    }

    /**
     * Returns the most common score for a region ID, or {@code 0} if it has no ratings.
     *
     * @param landId the region id
     * @return the mode rating
     */
    public static int getModeRating(long landId) {
        Map<Integer, Integer> frequency = getRatingDistribution(landId);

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
    public static Map<Integer, Integer> getRatingDistribution(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRatingDistribution(region.getUniqueId());
    }

    /**
     * Returns a map of score to count for a region ID.
     *
     * @param landId the region id
     * @return the rating distribution
     */
    public static Map<Integer, Integer> getRatingDistribution(long landId) {
        Map<Integer, Integer> distribution = new HashMap<>();
        for (LandRate rate : getRatesOfRegion(landId)) {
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
    public static double getRatingPercentage(@NotNull Land region, int score) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRatingPercentage(region.getUniqueId(), score);
    }

    /**
     * Returns the percentage of ratings with the given score, from 0.0 to 100.0.
     *
     * @param landId the region id
     * @param score the score
     * @return the rating percentage
     */
    public static double getRatingPercentage(long landId, int score) {
        int total = getRateCount(landId);
        if (total == 0) return 0.0;
        int matching = getRatingDistribution(landId).getOrDefault(score, 0);
        return (matching * 100.0) / total;
    }

    /**
     * Returns the highest-rated regions, best first.
     *
     * @param limit the limit
     * @return the top rated regions
     */
    public static List<Land> getTopRatedRegions(int limit) {
        return RegionManager.getAll().stream()
                .sorted(Comparator.<Land>comparingDouble(r -> getAverageRating(r.getUniqueId())).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns the lowest-rated regions, worst first.
     *
     * @param limit the limit
     * @return the lowest rated regions
     */
    public static List<Land> getLowestRatedRegions(int limit) {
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
    public static List<Land> getUnratedRegions() {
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

        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .mapToInt(LandRate::getRate)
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

        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(LandRate::getLandId)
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
    public static boolean hasRatedRegion(@NotNull OfflinePlayer player, @NotNull Land region) {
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
     * @param landId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasRatedRegion(@NotNull OfflinePlayer player, long landId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getLandId() == landId && b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has rated a region using UUID only.
     *
     * @param playerId the player id
     * @param landId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasRatedRegion(@NotNull UUID playerId, long landId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getLandId() == landId && b.getPlayerId().equals(playerId));
    }

    /**
     * Retrieves a player's specific rating for a region.
     *
     * @param player the player
     * @param region the region
     * @return the player rate
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandRate getPlayerRate(@NotNull OfflinePlayer player, @NotNull Land region) {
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
     * @param landId the region id
     * @return the player rate
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandRate getPlayerRate(@NotNull OfflinePlayer player, long landId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId && b.getPlayerId().equals(player.getUniqueId()))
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
    public static boolean deletePlayerRating(@NotNull OfflinePlayer player, @NotNull Land region) {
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
     * @param landId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean deletePlayerRating(@NotNull OfflinePlayer player, long landId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        LandRate rate = getPlayerRate(player, landId);
        if (rate == null) return false;
        Homestead.LAND_RATE_CACHE.remove(rate.getUniqueId());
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

        List<Long> toRemove = Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(LandRate::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.LAND_RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes all ratings sent to this region.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteAll(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        deleteAll(region.getUniqueId());
    }

    /**
     * Deletes all ratings sent to this region.
     *
     * @param landId the region id
     */
    public static void deleteAll(long landId) {
        List<Long> toRemove = Homestead.LAND_RATE_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId)
                .map(LandRate::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.LAND_RATE_CACHE.remove(id);
        }
    }

    /**
     * Deletes every rating in the cache.
     *
     * @return the result
     */
    public static int deleteAllRatings() {
        List<Long> ids = Homestead.LAND_RATE_CACHE.getAll().stream()
                .map(LandRate::getUniqueId)
                .toList();

        for (Long id : ids) {
            Homestead.LAND_RATE_CACHE.remove(id);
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

        for (LandRate rate : Homestead.LAND_RATE_CACHE.getAll()) {
            boolean invalidRegion = rate.getLand() == null;
            if (invalidRegion) {
                toRemove.add(rate.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.LAND_RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
