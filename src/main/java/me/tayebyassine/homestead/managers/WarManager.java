package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.war.WarKillEvent;
import me.tayebyassine.homestead.api.events.war.WarOwnershipTransferEvent;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionMember;
import me.tayebyassine.homestead.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link War}.
 */
public final class WarManager {
    private WarManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the total number of active wars.
     *
     * @return the war count
     */
    public static int getWarCount() {
        return getAll().size();
    }

    /**
     * Returns all active wars.
     *
     * @return the all
     */
    public static List<War> getAll() {
        return Homestead.WAR_CACHE.getAll();
    }

    /**
     * Returns all active wars (alias for semantic clarity).
     *
     * @return the active wars
     */
    public static List<War> getActiveWars() {
        return getAll();
    }

    /**
     * Retrieves the war with the exact ID.
     *
     * @param warId the war id
     * @return the result
     */
    public static War findWar(long warId) {
        return Homestead.WAR_CACHE.get(warId);
    }

    /**
     * Retrieves the war with the exact name (case-sensitive).
     *
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static War findWar(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return getAll().stream()
                .filter(w -> w.getName().equals(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Finds a war by name (case-insensitive).
     *
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static War findWarIgnoreCase(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return getAll().stream()
                .filter(w -> w.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all war names for tab-completion.
     *
     * @return the war names
     */
    public static List<String> getWarNames() {
        return getAll().stream()
                .map(War::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns the war the given region is participating in.
     *
     * @param regionId the region id
     * @return the result
     */
    public static War findWarByRegion(long regionId) {
        return getAll().stream()
                .filter(w -> w.getRegionIds().contains(regionId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all wars a region is participating in.
     *
     * @param region the region
     * @return the wars by region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<War> getWarsByRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getWarsByRegion(region.getUniqueId());
    }

    /**
     * Returns all wars a region is participating in.
     *
     * @param regionId the region id
     * @return the wars by region
     */
    public static List<War> getWarsByRegion(long regionId) {
        return getAll().stream()
                .filter(w -> w.getRegionIds().contains(regionId))
                .collect(Collectors.toList());
    }

    /**
     * Declares a new war between exactly two regions.
     *
     * @param name the name
     * @param prize the prize
     * @param regionA the region a
     * @param regionB the region b
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static War declareWar(@NotNull String name, double prize, @NotNull Region regionA, @NotNull Region regionB) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (regionA == null) {
            throw new IllegalArgumentException("Parameter 'regionA' must not be null.");
        }

        if (regionB == null) {
            throw new IllegalArgumentException("Parameter 'regionB' must not be null.");
        }

        if (regionA.getUniqueId() == regionB.getUniqueId()) {
            throw new IllegalArgumentException("A war must involve two distinct regions.");
        }

        if (isRegionInWar(regionA.getUniqueId()) || isRegionInWar(regionB.getUniqueId())) {
            throw new IllegalStateException("One of the regions is currently in a war.");
        }

        War war = new War(name);

        war.setDescription(Resources.<LanguageFile>get(ResourceType.Language).getDefaultWarDescription());
        war.addRegionId(regionA.getUniqueId());
        war.addRegionId(regionB.getUniqueId());
        war.setPrize(prize);

        Homestead.WAR_CACHE.putOrUpdate(war);

        return war;
    }

    /**
     * Declares an ownership wager war between two regions.
     *
     * @param name the name
     * @param regionA the region a
     * @param regionB the region b
     * @param killsToWin the kills to win
     * @param timeout the timeout
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static War declareOwnershipWar(@NotNull String name, @NotNull Region regionA, @NotNull Region regionB, int killsToWin, int timeout) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (regionA == null) {
            throw new IllegalArgumentException("Parameter 'regionA' must not be null.");
        }

        if (regionB == null) {
            throw new IllegalArgumentException("Parameter 'regionB' must not be null.");
        }

        if (regionA.getUniqueId() == regionB.getUniqueId()) {
            throw new IllegalArgumentException("A war must involve two distinct regions.");
        }

        if (isRegionInWar(regionA.getUniqueId()) || isRegionInWar(regionB.getUniqueId())) {
            throw new IllegalStateException("One of the regions is currently in a war.");
        }

        War war = new War(name);

        war.setDescription(Resources.<LanguageFile>get(ResourceType.Language).getDefaultWarDescription());
        war.addRegionId(regionA.getUniqueId());
        war.addRegionId(regionB.getUniqueId());
        war.setWagerType(War.WagerType.OWNERSHIP);
        war.setKillsToWin(killsToWin);
        war.setAttackerKills(0);
        war.setDefenderKills(0);

        if (timeout > 0) {
            war.setTimeout(System.currentTimeMillis() + (long) timeout * 60 * 1000);
        }

        Homestead.WAR_CACHE.putOrUpdate(war);

        scheduleTimeout(war);

        return war;
    }

    /**
     * Checks if a war is an ownership wager war.
     *
     * @param war the war
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isOwnershipWar(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        return war != null && war.getWagerType() == War.WagerType.OWNERSHIP;
    }

    /**
     * Records a kill for the given region in an ownership war.
     *
     * @param war the war
     * @param killerRegion the killer region
     * @param victimRegion the victim region
     * @param killer the killer
     * @param victim the victim
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void recordKill(@NotNull War war, @NotNull Region killerRegion, @NotNull Region victimRegion,
                                  @NotNull OfflinePlayer killer, @NotNull OfflinePlayer victim) {
                                      if (war == null) {
                                          throw new IllegalArgumentException("Parameter 'war' must not be null.");
                                      }

                                      if (killerRegion == null) {
                                          throw new IllegalArgumentException("Parameter 'killerRegion' must not be null.");
                                      }

                                      if (victimRegion == null) {
                                          throw new IllegalArgumentException("Parameter 'victimRegion' must not be null.");
                                      }

                                      if (killer == null) {
                                          throw new IllegalArgumentException("Parameter 'killer' must not be null.");
                                      }

                                      if (victim == null) {
                                          throw new IllegalArgumentException("Parameter 'victim' must not be null.");
                                      }

        if (!isOwnershipWar(war)) return;

        List<Long> regionIds = war.getRegionIds();
        if (regionIds.size() != 2) return;

        boolean isAttacker = regionIds.get(0) == killerRegion.getUniqueId();

        if (isAttacker) {
            war.setAttackerKills(war.getAttackerKills() + 1);
        } else {
            war.setDefenderKills(war.getDefenderKills() + 1);
        }

        WarKillEvent killEvent = new WarKillEvent(war, killerRegion, victimRegion, killer, victim);
        Bukkit.getPluginManager().callEvent(killEvent);

        Region winner = getOwnershipWinner(war);
        if (winner != null) {
            endOwnershipWar(war, winner);
        }
    }

    /**
     * Determines the winner of an ownership war based on kill counts.
     *
     * @param war the war
     * @return the ownership winner
     * @throws IllegalArgumentException if a parameter is null
     */
    public static @Nullable Region getOwnershipWinner(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (!isOwnershipWar(war)) return null;

        int attackerKills = war.getAttackerKills();
        int defenderKills = war.getDefenderKills();
        int killsToWin = war.getKillsToWin();

        if (killsToWin <= 0) return null;

        List<Long> regionIds = war.getRegionIds();
        if (regionIds.size() != 2) return null;

        if (attackerKills >= killsToWin) {
            return RegionManager.findRegion(regionIds.get(0));
        }
        if (defenderKills >= killsToWin) {
            return RegionManager.findRegion(regionIds.get(1));
        }

        return null;
    }

    /**
     * Checks if an ownership war has timed out and declares a winner based on kills.
     *
     * @param war the war
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static @Nullable Region handleTimeout(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (!isOwnershipWar(war) || !war.hasTimedOut()) return null;

        Region winner = getHighestKillsWinner(war);
        if (winner != null) {
            endOwnershipWar(war, winner);
        } else {
            endWar(war.getUniqueId());
        }
        return winner;
    }

    /**
     * When time runs out, the region with more kills wins.
     *
     * @param war the war
     * @return the highest kills winner
     */
    private static @Nullable Region getHighestKillsWinner(War war) {
        List<Long> regionIds = war.getRegionIds();
        if (regionIds.size() != 2) return null;

        int attackerKills = war.getAttackerKills();
        int defenderKills = war.getDefenderKills();

        if (attackerKills > defenderKills) {
            return RegionManager.findRegion(regionIds.get(0));
        } else if (defenderKills > attackerKills) {
            return RegionManager.findRegion(regionIds.get(1));
        }

        return null;
    }

    /**
     * Ends an ownership war and transfers the loser's region ownership.
     *
     * @param war the war
     * @param winner the winner
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void endOwnershipWar(@NotNull War war, @NotNull Region winner) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (winner == null) {
            throw new IllegalArgumentException("Parameter 'winner' must not be null.");
        }

        List<Long> regionIds = war.getRegionIds();
        if (regionIds.size() != 2) {
            endWar(war.getUniqueId());
            return;
        }

        long loserId = regionIds.get(0) == winner.getUniqueId() ? regionIds.get(1) : regionIds.get(0);
        Region loser = RegionManager.findRegion(loserId);

        final List<OfflinePlayer> warMembers = List.copyOf(getMembersOfWar(war.getUniqueId()));

        if (loser != null) {
            transferOwnership(war, loser, winner);
        }

        tellPlayersWarEnded(warMembers, winner);
        endWar(war.getUniqueId());
    }

    /**
     * Transfers ownership of a region from its current owner to a member of the winning region.
     *
     * @param war the war
     * @param loser the loser
     * @param winner the winner
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void transferOwnership(@NotNull War war, @NotNull Region loser, @NotNull Region winner) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (loser == null) {
            throw new IllegalArgumentException("Parameter 'loser' must not be null.");
        }

        if (winner == null) {
            throw new IllegalArgumentException("Parameter 'winner' must not be null.");
        }

        OfflinePlayer oldOwner = loser.getOwner();
        if (oldOwner == null) return;

        OfflinePlayer newOwner = findEligibleRecipient(winner);
        if (newOwner == null) return;

        WarOwnershipTransferEvent transferEvent = new WarOwnershipTransferEvent(war, loser, oldOwner, newOwner);
        Bukkit.getPluginManager().callEvent(transferEvent);

        loser.setOwner(newOwner);
    }

    /**
     * Finds a member of the winning region who can receive ownership.
     *
     * @param winner the winner
     * @return the result
     */
    private static @Nullable OfflinePlayer findEligibleRecipient(Region winner) {
        List<RegionMember> members = MemberManager.getMembersOfRegion(winner);

        for (RegionMember member : members) {
            OfflinePlayer player = member.getPlayer();
            if (player != null && player.isOnline()) {
                return player;
            }
        }

        for (RegionMember member : members) {
            OfflinePlayer player = member.getPlayer();
            if (player != null) {
                return player;
            }
        }

        return winner.getOwner();
    }

    /**
     * Schedules a timeout task for an ownership war.
     *
     * @param war the war
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void scheduleTimeout(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (!isOwnershipWar(war) || war.getTimeout() <= 0) return;

        long delayMillis = war.getTimeout() - System.currentTimeMillis();
        if (delayMillis <= 0) {
            handleTimeout(war);
            return;
        }

        long delayTicks = delayMillis / 50;

        handleTimeoutLater(war.getUniqueId(), (int) Math.max(1, delayTicks / 20));
    }

    /* Ends the war when the timeout is over. */
    private static void handleTimeoutLater(long warId, int seconds) {
        Homestead.getInstance().runSyncTaskLater(() -> {
            War war = findWar(warId);

            if (war == null) return;

            // The war waits until its end can be stored.
            if (Database.acceptsChanges()) {
                handleTimeout(war);
            } else {
                handleTimeoutLater(warId, 10);
            }
        }, seconds);
    }

    /**
     * Checks if two regions can declare war (pre-flight validation).
     *
     * @param regionA the region a
     * @param regionB the region b
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean canDeclareWar(@NotNull Region regionA, @NotNull Region regionB) {
        if (regionA == null) {
            throw new IllegalArgumentException("Parameter 'regionA' must not be null.");
        }

        if (regionB == null) {
            throw new IllegalArgumentException("Parameter 'regionB' must not be null.");
        }

        if (regionA.getUniqueId() == regionB.getUniqueId()) return false;
        return !isRegionInWar(regionA.getUniqueId()) && !isRegionInWar(regionB.getUniqueId());
    }

    /**
     * Adds a region to an existing war.
     *
     * @param war the war
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean addRegionToWar(War war, @NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (war == null || isRegionInWar(region.getUniqueId())) return false;
        war.addRegionId(region.getUniqueId());
        return true;
    }

    /**
     * Ends and removes the war with the given ID.
     *
     * @param warId the war id
     */
    public static void endWar(long warId) {
        Homestead.WAR_CACHE.remove(warId);
    }

    /**
     * Ends a war and declares a specific winner.
     *
     * @param war the war
     * @param winner the winner
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void forceEndWar(War war, @NotNull Region winner) {
        if (winner == null) {
            throw new IllegalArgumentException("Parameter 'winner' must not be null.");
        }

        if (war == null || !war.getRegionIds().contains(winner.getUniqueId())) return;

        List<OfflinePlayer> members = getMembersOfWar(war);
        tellPlayersWarEnded(members, winner);
        endWar(war.getUniqueId());
    }

    /**
     * Ends all active wars immediately.
     *
     * @return the result
     */
    public static int endAllWars() {
        List<Long> toEnd = getAll().stream()
                .map(War::getUniqueId)
                .toList();

        for (Long id : toEnd) {
            endWar(id);
        }
        return toEnd.size();
    }

    /**
     * Returns how long a war has been running in milliseconds.
     *
     * @param war the war
     * @return the war duration
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long getWarDuration(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        return System.currentTimeMillis() - war.getStartedAt();
    }

    /**
     * Returns the war with the longest duration.
     *
     * @return the longest war
     */
    public static War getLongestWar() {
        return getAll().stream()
                .max(Comparator.comparingLong(WarManager::getWarDuration))
                .orElse(null);
    }

    /**
     * Returns the war with the highest prize.
     *
     * @return the richest war
     */
    public static War getRichestWar() {
        return getAll().stream()
                .max(Comparator.comparingDouble(War::getPrize))
                .orElse(null);
    }

    /**
     * Returns wars sorted by prize descending.
     *
     * @param limit the limit
     * @return the war leaderboard
     */
    public static List<War> getWarLeaderboard(int limit) {
        return getAll().stream()
                .sorted(Comparator.comparingDouble(War::getPrize).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns the most recently declared wars.
     *
     * @param limit the limit
     * @return the recent wars
     */
    public static List<War> getRecentWars(int limit) {
        return getAll().stream()
                .sorted(Comparator.comparingLong(War::getStartedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns all regions participating in a war.
     *
     * @param war the war
     * @return the war participants
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getWarParticipants(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        return war != null ? war.getRegions() : Collections.emptyList();
    }

    /**
     * Returns the number of regions in a war.
     *
     * @param war the war
     * @return the war participant count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getWarParticipantCount(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        return war != null ? war.getRegionIds().size() : 0;
    }

    /**
     * Returns the total number of unique players involved in a war.
     *
     * @param war the war
     * @return the war member count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getWarMemberCount(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        return getMembersOfWar(war).size();
    }

    /**
     * Returns only online players participating in a war.
     *
     * @param war the war
     * @return the online war members
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Player> getOnlineWarMembers(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        List<Player> online = new ArrayList<>();
        for (OfflinePlayer p : getMembersOfWar(war)) {
            if (p.isOnline()) {
                online.add((Player) p);
            }
        }
        return online;
    }

    /**
     * Collects all members and owners from every region in the war.
     *
     * @param warId the war id
     * @return the members of war
     */
    public static List<OfflinePlayer> getMembersOfWar(long warId) {
        War war = findWar(warId);
        return getMembersOfWar(war);
    }

    /**
     * Collects all members and owners from every region in the war.
     *
     * @param war the war
     * @return the members of war
     */
    public static List<OfflinePlayer> getMembersOfWar(War war) {
        if (war == null || war.getRegionIds().size() < 2) {
            return Collections.emptyList();
        }

        Set<OfflinePlayer> players = new HashSet<>();
        for (Region region : war.getRegions()) {
            MemberManager.getMembersOfRegion(region).forEach(m -> {
                OfflinePlayer p = m.getPlayer();
                if (p != null) players.add(p);
            });
            OfflinePlayer owner = region.getOwner();
            if (owner != null) players.add(owner);
        }

        return new ArrayList<>(players);
    }

    /**
     * Returns {@code true} if the given player is a member or owner of any active war.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isPlayerInWar(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (!Resources.<RegionsFile>get(ResourceType.Regions).isWarsEnabled()) return false;

        UUID pid = player.getUniqueId();
        return getAll().stream().anyMatch(war ->
                war.getRegions().stream().anyMatch(r -> {
                    OfflinePlayer owner = r.getOwner();
                    return (owner != null && owner.getUniqueId().equals(pid)) ||
                            MemberManager.getMembersOfRegion(r).stream().anyMatch(m -> m.getPlayerId().equals(pid));
                })
        );
    }

    /**
     * Returns {@code true} if the given player is a member or owner of the specified war.
     *
     * @param player the player
     * @param war the war
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isPlayerInWar(@NotNull OfflinePlayer player, War war) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (war == null || !Resources.<RegionsFile>get(ResourceType.Regions).isWarsEnabled()) return false;

        UUID pid = player.getUniqueId();

        return war.getRegions().stream().anyMatch(r -> {
            OfflinePlayer owner = r.getOwner();
            return (owner != null && owner.getUniqueId().equals(pid)) ||
                    MemberManager.getMembersOfRegion(r).stream().anyMatch(m -> m.getPlayerId().equals(pid));
        });
    }

    /**
     * Returns {@code true} if the given region is currently participating in any war.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isRegionInWar(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return isRegionInWar(region.getUniqueId());
    }

    /**
     * Returns {@code true} if the given region is currently participating in any war.
     *
     * @param regionId the region id
     * @return the result
     */
    public static boolean isRegionInWar(long regionId) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isWarsEnabled()) {
            return false;
        }

        return findWarByRegion(regionId) != null;
    }

    /**
     * Removes the given region from whichever war it belongs to, without ending the war.
     *
     * @param regionId the region id
     * @return the result
     */
    public static War removeRegionFromWar(long regionId) {
        for (War war : getAll()) {
            if (war.removeRegionId(regionId)) {
                return war;
            }
        }
        return null;
    }

    /**
     * Moves the prize of a war, as far as the loser's bank has it, into the winner's bank.
     *
     * @param war    the war
     * @param loser  the region that pays
     * @param winner the region that is paid
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void payPrize(@NotNull War war, @NotNull Region loser, @NotNull Region winner) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (loser == null) {
            throw new IllegalArgumentException("Parameter 'loser' must not be null.");
        }

        if (winner == null) {
            throw new IllegalArgumentException("Parameter 'winner' must not be null.");
        }

        double prize = loser.takeFromBank(war.getPrize());

        // The winner is being deleted, perhaps the loser too.
        if (prize > 0 && !winner.addToBank(prize, Double.POSITIVE_INFINITY)
                && !loser.addToBank(prize, Double.POSITIVE_INFINITY)) {
            OwedMoney.pay(loser.getOwnerId(), prize);
        }
    }

    /**
     * Updates the prize for a war.
     *
     * @param war the war
     * @param newPrize the new prize
     */
    public static void updateWarPrize(War war, double newPrize) {
        if (war == null) return;
        war.setPrize(newPrize);
    }

    /**
     * Sends a message to all online participants of a war.
     *
     * @param war the war
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void sendWarMessage(@NotNull War war, @NotNull String message) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        for (Player player : getOnlineWarMembers(war)) {
            player.sendMessage(message);
        }
    }

    /**
     * Plays a sound to all online participants of a war.
     *
     * @param war the war
     * @param sound the sound
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void playWarSound(@NotNull War war, @NotNull Sound sound) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        if (sound == null) {
            throw new IllegalArgumentException("Parameter 'sound' must not be null.");
        }

        for (Player player : getOnlineWarMembers(war)) {
            player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 1f, 1f);
        }
    }

    /**
     * Notifies all war participants that the war has ended.
     *
     * @param receivers the receivers
     * @param winner the winner
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void tellPlayersWarEnded(@NotNull List<OfflinePlayer> receivers, @NotNull Region winner) {
        if (receivers == null) {
            throw new IllegalArgumentException("Parameter 'receivers' must not be null.");
        }

        if (winner == null) {
            throw new IllegalArgumentException("Parameter 'winner' must not be null.");
        }

        for (OfflinePlayer warPlayer : receivers) {
            if (warPlayer.isOnline()) {
                Player player = (Player) warPlayer;

                Messages.send(player, "common.war_end", winner.getName());
            }
        }
    }

    /**
     * Broadcasts the declaration of war to participants or the entire server.
     *
     * @param war the war
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void broadcastDeclarationOfWar(@NotNull War war) {
        if (war == null) {
            throw new IllegalArgumentException("Parameter 'war' must not be null.");
        }

        String type = Resources.<RegionsFile>get(ResourceType.Regions).getWarBroadcastType();

        switch (type.toLowerCase()) {
            case "regions": {
                List<OfflinePlayer> players = WarManager.getMembersOfWar(war.getUniqueId());

                for (OfflinePlayer p : players) {
                    if (p.isOnline()) {
                        sendBroadcastMessage((Player) p, war, war.getRegions().get(0), war.getRegions().get(1));
                    }
                }

                break;
            }
            case "server": {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    sendBroadcastMessage(p, war, war.getRegions().get(0), war.getRegions().get(1));
                }

                Logger.debug("[Broadcast - War] Declaration of War: Name = " + war.getName() + ", Regions = " + war.getRegions().get(0).getName() + " & " + war.getRegions().get(1).getName());

                break;
            }
        }
    }

    /* Sends the broadcast message. */
    private static void sendBroadcastMessage(Player player, War war, Region regionA, Region regionB) {
        List<String> listString = Resources.<LanguageFile>get(ResourceType.Language).getWarDeclarationMessages(war.getWagerType());

        long timeout = war.getTimeout();

        Placeholder placeholder = new Placeholder()
                .add("{war-name}", war.getName())
                .add("{regionplayer}", regionA.getName())
                .add("{regiontarget}", regionB.getName())
                .add("{prize}", Formatter.getBalance(war.getPrize()))
                .add("{kills}", war.getKillsToWin())
                .add("{timeout}", timeout == 0 ? Formatter.getNever() : Formatter.getRemainingTime(timeout));

        player.playSound(player.getLocation(), Sound.EVENT_MOB_EFFECT_RAID_OMEN, SoundCategory.PLAYERS, 1f, 1f);

        for (String string : listString) {
            Messages.sendString(player, Formatter.applyPlaceholders(string, placeholder));
        }
    }

    /**
     * Checks whether any active war already carries the supplied name (case-insensitive).
     *
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isNameUsed(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return getAll().stream()
                .anyMatch(w -> w.getName().equalsIgnoreCase(name));
    }

    /**
     * Checks whether any active war already carries the supplied name (case-sensitive).
     *
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isWarNameUsed(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return getAll().stream()
                .anyMatch(w -> w.getName().equals(name));
    }

    /**
     * Removes all wars with invalid references: - Regions that no longer exist - Wars with fewer than 2
     * valid regions.
     *
     * @return the result
     */
    public static int cleanupInvalidWars() {
        List<Long> toRemove = new ArrayList<>();

        for (War war : Homestead.WAR_CACHE.getAll()) {
            List<Long> validRegions = new ArrayList<>();
            for (Long regionId : war.getRegionIds()) {
                if (RegionManager.findRegion(regionId) != null) {
                    validRegions.add(regionId);
                }
            }

            if (validRegions.size() < 2) {
                toRemove.add(war.getUniqueId());
            } else if (validRegions.size() != war.getRegionIds().size()) {
                war.setRegionIds(validRegions);
            }
        }

        for (Long id : toRemove) {
            endWar(id);
        }
        return toRemove.size();
    }
}
