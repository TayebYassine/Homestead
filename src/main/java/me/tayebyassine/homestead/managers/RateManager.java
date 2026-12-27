package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Rate;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link Rate} entries for lands.
 */
public final class RateManager {
    private RateManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the rating with the given ID, or {@code null} if not found.
     *
     * @param id ID of the rate.
     * @return Rating with the given ID, or {@code null} if not found.
     */
    @Nullable
    public static Rate getRate(long id) {
        return Homestead.RATE_CACHE.get(id);
    }

    /**
     * Returns all ratings for a land.
     *
     * @param land Target land.
     * @return All ratings for a land.
     */
    public static List<Rate> getRatesOfLand(@NotNull Land land) {
        return getRatesOfLand(land.getUniqueId());
    }

    /**
     * Returns all ratings for a land ID.
     *
     * @param landId ID of the land.
     * @return All ratings for a land ID.
     */
    public static List<Rate> getRatesOfLand(long landId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of ratings.
     *
     * @return Total number of ratings.
     */
    public static int getRateCount() {
        return Homestead.RATE_CACHE.getAll().size();
    }

    /**
     * Returns the number of ratings for a land.
     *
     * @param land Target land.
     * @return Number of ratings for a land.
     */
    public static int getRateCount(@NotNull Land land) {
        return getRateCount(land.getUniqueId());
    }

    /**
     * Returns the number of ratings for a land ID.
     *
     * @param landId ID of the land.
     * @return Number of ratings for a land ID.
     */
    public static int getRateCount(long landId) {
        return (int) Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId)
                .count();
    }


    /**
     * Adds a player's score (0 to 5) to a land, replacing any existing score.
     *
     * @param land Target land.
     * @param player Target player.
     * @param score Score value.
     */
    public static void rateLand(@NotNull Land land, @NotNull OfflinePlayer player, int score) {
        rateLand(land.getUniqueId(), player, score);
    }

    /**
     * Adds a player's score (0 to 5) to a land ID, replacing any existing score.
     *
     * @param landId ID of the land.
     * @param player Target player.
     * @param score Score value.
     */
    public static void rateLand(long landId, @NotNull OfflinePlayer player, int score) {
        final Rate rate = Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId && r.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(new Rate(landId, player, score));

        rate.setRate(score);

        Homestead.RATE_CACHE.putOrUpdate(rate);
    }

    /**
     * Updates an existing rating or creates one, returning {@code true} if it already existed.
     *
     * @param player Target player.
     * @param land Target land.
     * @param score Score value.
     * @return Whether the update succeeded.
     */
    public static boolean updateRating(@NotNull OfflinePlayer player, @NotNull Land land, int score) {
        return updateRating(player, land.getUniqueId(), score);
    }

    /**
     * Updates an existing rating or creates one, returning {@code true} if it already existed.
     *
     * @param player Target player.
     * @param landId ID of the land.
     * @param score Score value.
     * @return Whether the update succeeded.
     */
    public static boolean updateRating(@NotNull OfflinePlayer player, long landId, int score) {
        final boolean existed = hasRatedLand(player, landId);
        rateLand(landId, player, score);
        return existed;
    }

    /**
     * Returns the sum of all scores for a land.
     *
     * @param land Target land.
     * @return Sum of all scores for a land.
     */
    public static int getTotalScore(@NotNull Land land) {
        return getTotalScore(land.getUniqueId());
    }

    /**
     * Returns the sum of all scores for a land ID.
     *
     * @param landId ID of the land.
     * @return Sum of all scores for a land ID.
     */
    public static int getTotalScore(long landId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getLandId() == landId)
                .mapToInt(Rate::getRate)
                .sum();
    }

    /**
     * Returns the average score for a land, or {@code 0.0} if it has no ratings.
     *
     * @param land Target land.
     * @return Average score for a land, or {@code 0.0} if it has no ratings.
     */
    public static double getAverageRating(@NotNull Land land) {
        return getAverageRating(land.getUniqueId());
    }

    /**
     * Returns the average score for a land ID, or {@code 0.0} if it has no ratings.
     *
     * @param landId ID of the land.
     * @return Average score for a land ID, or {@code 0.0} if it has no ratings.
     */
    public static double getAverageRating(long landId) {
        final List<Rate> rates = getRatesOfLand(landId);

        if (rates.isEmpty()) return 0.0;

        return rates.stream().mapToInt(Rate::getRate).average().orElse(0.0);
    }

    /**
     * Returns the average score rounded to the nearest integer.
     *
     * @param land Target land.
     * @return Average score rounded to the nearest integer.
     */
    public static int getAverageRatingRounded(@NotNull Land land) {
        return getAverageRatingRounded(land.getUniqueId());
    }

    /**
     * Returns the average score rounded to the nearest integer.
     *
     * @param landId ID of the land.
     * @return Average score rounded to the nearest integer.
     */
    public static int getAverageRatingRounded(long landId) {
        return (int) Math.round(getAverageRating(landId));
    }

    /**
     * Returns the most common score for a land, or {@code 0} if it has no ratings.
     *
     * @param land Target land.
     * @return Most common score for a land, or {@code 0} if it has no ratings.
     */
    public static int getModeRating(@NotNull Land land) {
        return getModeRating(land.getUniqueId());
    }

    /**
     * Returns the most common score for a land ID, or {@code 0} if it has no ratings.
     *
     * @param landId ID of the land.
     * @return Most common score for a land ID, or {@code 0} if it has no ratings.
     */
    public static int getModeRating(long landId) {
        final Map<Integer, Integer> frequency = getRatingDistribution(landId);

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
     * Returns a map of score to count for a land.
     *
     * @param land Target land.
     * @return Map of score to count for a land.
     */
    public static Map<Integer, Integer> getRatingDistribution(@NotNull Land land) {
        return getRatingDistribution(land.getUniqueId());
    }

    /**
     * Returns a map of score to count for a land ID.
     *
     * @param landId ID of the land.
     * @return Map of score to count for a land ID.
     */
    public static Map<Integer, Integer> getRatingDistribution(long landId) {
        final Map<Integer, Integer> distribution = new HashMap<>();
        for (Rate rate : getRatesOfLand(landId)) {
            distribution.merge(rate.getRate(), 1, Integer::sum);
        }
        return distribution;
    }

    /**
     * Returns the percentage of ratings with the given score, from 0.0 to 100.0.
     *
     * @param land Target land.
     * @param score Score value.
     * @return Percentage of ratings with the given score, from 0.0 to 100.0.
     */
    public static double getRatingPercentage(@NotNull Land land, int score) {
        return getRatingPercentage(land.getUniqueId(), score);
    }

    /**
     * Returns the percentage of ratings with the given score, from 0.0 to 100.0.
     *
     * @param landId ID of the land.
     * @param score Score value.
     * @return Percentage of ratings with the given score, from 0.0 to 100.0.
     */
    public static double getRatingPercentage(long landId, int score) {
        final int total = getRateCount(landId);
        if (total == 0) return 0.0;
        final int matching = getRatingDistribution(landId).getOrDefault(score, 0);
        return (matching * 100.0) / total;
    }

    /**
     * Returns the highest-rated lands, best first.
     *
     * @param limit Maximum number of entries to return.
     * @return Highest-rated lands, best first.
     */
    public static List<Land> getTopRatedLands(int limit) {
        return LandManager.getAll().stream()
                .sorted(Comparator.<Land>comparingDouble(r -> getAverageRating(r.getUniqueId())).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns the lowest-rated lands, worst first.
     *
     * @param limit Maximum number of entries to return.
     * @return Lowest-rated lands, worst first.
     */
    public static List<Land> getLowestRatedLands(int limit) {
        return LandManager.getAll().stream()
                .sorted(Comparator.comparingDouble(r -> getAverageRating(r.getUniqueId())))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns all lands that have no ratings.
     *
     * @return All lands that have no ratings.
     */
    public static List<Land> getUnratedLands() {
        return LandManager.getAll().stream()
                .filter(r -> getRateCount(r.getUniqueId()) == 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns the average score a player gives across all lands, or {@code 0.0} if none.
     *
     * @param player Target player.
     * @return Average score a player gives across all lands, or {@code 0.0} if none.
     */
    public static double getPlayerAverageRating(@NotNull OfflinePlayer player) {
        return getPlayerAverageRating(player.getUniqueId());
    }

    /**
     * Returns the average score a player gives across all lands, or {@code 0.0} if none.
     *
     * @param playerId UUID of the player.
     * @return Average score a player gives across all lands, or {@code 0.0} if none.
     */
    public static double getPlayerAverageRating(@NotNull UUID playerId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .mapToInt(Rate::getRate)
                .average()
                .orElse(0.0);
    }

    /**
     * Returns the IDs of all lands a player has rated.
     *
     * @param player Target player.
     * @return IDs of all lands a player has rated.
     */
    public static List<Long> getLandsRatedByPlayer(@NotNull OfflinePlayer player) {
        return getLandsRatedByPlayer(player.getUniqueId());
    }

    /**
     * Returns the IDs of all lands a player has rated.
     *
     * @param playerId UUID of the player.
     * @return IDs of all lands a player has rated.
     */
    public static List<Long> getLandsRatedByPlayer(@NotNull UUID playerId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(Rate::getLandId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Checks whether a player has rated a land.
     *
     * @param player Player to check.
     * @param land Target land.
     * @return Whether a player has rated a land.
     */
    public static boolean hasRatedLand(@NotNull OfflinePlayer player, @NotNull Land land) {
        return hasRatedLand(player, land.getUniqueId());
    }

    /**
     * Checks if a player has rated a land.
     *
     * @param player Player to check.
     * @param landId ID of the land.
     * @return Whether a player has rated a land.
     */
    public static boolean hasRatedLand(@NotNull OfflinePlayer player, long landId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getLandId() == landId && b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has rated a land using UUID only.
     *
     * @param playerId UUID of the player.
     * @param landId ID of the land.
     * @return Whether a player has rated a land using UUID only.
     */
    public static boolean hasRatedLand(@NotNull UUID playerId, long landId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .anyMatch(b -> b.getLandId() == landId && b.getPlayerId().equals(playerId));
    }

    /**
     * Retrieves a player's specific rating for a land.
     *
     * @param player Target player.
     * @param land Target land.
     * @return Player's specific rating for a land.
     */
    public static Rate getPlayerRate(@NotNull OfflinePlayer player, @NotNull Land land) {
        return getPlayerRate(player, land.getUniqueId());
    }

    /**
     * Retrieves a player's specific rating for a land.
     *
     * @param player Target player.
     * @param landId ID of the land.
     * @return Player's specific rating for a land.
     */
    @Nullable
    public static Rate getPlayerRate(@NotNull OfflinePlayer player, long landId) {
        return Homestead.RATE_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId && b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Deletes a specific player's rating for a land.
     *
     * @param player Target player.
     * @param land Land to remove.
     * @return Whether the deletion succeeded.
     */
    public static boolean deletePlayerRating(@NotNull OfflinePlayer player, @NotNull Land land) {
        return deletePlayerRating(player, land.getUniqueId());
    }

    /**
     * Deletes a specific player's rating for a land.
     *
     * @param player Target player.
     * @param landId ID of the land.
     * @return Whether the deletion succeeded.
     */
    public static boolean deletePlayerRating(@NotNull OfflinePlayer player, long landId) {
        final Rate rate = getPlayerRate(player, landId);
        if (rate == null) return false;
        Homestead.RATE_CACHE.remove(rate.getUniqueId());
        return true;
    }

    /**
     * Deletes all ratings submitted by a specific player.
     *
     * @param player Target player.
     * @return Number of deleted All ratings submitted by a specific players.
     */
    public static int deleteAllRatingsByPlayer(@NotNull OfflinePlayer player) {
        return deleteAllRatingsByPlayer(player.getUniqueId());
    }

    /**
     * Deletes all ratings submitted by a specific player.
     *
     * @param playerId UUID of the player.
     * @return Number of deleted All ratings submitted by a specific players.
     */
    public static int deleteAllRatingsByPlayer(@NotNull UUID playerId) {
        final List<Long> toRemove = Homestead.RATE_CACHE.getAll().stream()
                .filter(r -> r.getPlayerId().equals(playerId))
                .map(Rate::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes all ratings sent to this land.
     *
     * @param land Land to remove.
     */
    public static void deleteAll(@NotNull Land land) {
        deleteAll(land.getUniqueId());
    }

    /**
     * Deletes all ratings sent to this land.
     *
     * @param landId ID of the land.
     */
    public static void deleteAll(long landId) {
        final List<Long> toRemove = Homestead.RATE_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId)
                .map(Rate::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
    }

    /**
     * Deletes every rating in the cache.
     *
     * @return Number of deleted Every ratings.
     */
    public static int deleteAllRatings() {
        final List<Long> ids = Homestead.RATE_CACHE.getAll().stream()
                .map(Rate::getUniqueId)
                .toList();

        for (Long id : ids) {
            Homestead.RATE_CACHE.remove(id);
        }
        return ids.size();
    }

    /**
     * Removes all ratings whose land no longer exists; a player whose name is not known now may be known
     * again later.
     *
     * @return Number of removed All ratings whose land no longer exists; a player whose name is not known now may be known again laters.
     */
    public static int cleanupInvalidRatings() {
        final List<Long> toRemove = new ArrayList<>();

        for (Rate rate : Homestead.RATE_CACHE.getAll()) {
            final boolean invalidLand = rate.getLand() == null;
            if (invalidLand) {
                toRemove.add(rate.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.RATE_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
