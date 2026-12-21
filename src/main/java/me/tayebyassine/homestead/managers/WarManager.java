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
     */
    public static int getWarCount() {
        return getAll().size();
    }

    /**
     * Returns all active wars.
     */
    public static List<War> getAll() {
        return Homestead.WAR_CACHE.getAll();
    }

    /**
     * Returns all active wars (alias for semantic clarity).
     */
    public static List<War> getActiveWars() {
        return getAll();
    }

    /**
     * Retrieves the war with the exact ID.
     */
    public static War findWar(long warId) {
        return Homestead.WAR_CACHE.get(warId);
    }

    /**
     * Retrieves the war with the exact name (case-sensitive).
     */
    public static War findWar(String name) {
        return getAll().stream()
                .filter(w -> w.getName().equals(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Finds a war by name (case-insensitive).
     */
    public static War findWarIgnoreCase(String name) {
        return getAll().stream()
                .filter(w -> w.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all war names for tab-completion.
     */
    public static List<String> getWarNames() {
        return getAll().stream()
                .map(War::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns the war the given region is participating in.
     */
    public static War findWarByRegion(long regionId) {
        return getAll().stream()
                .filter(w -> w.getRegionIds().contains(regionId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all wars a region is participating in.
     */
    public static List<War> getWarsByRegion(Region region) {
        return getWarsByRegion(region.getUniqueId());
    }

    /**
     * Returns all wars a region is participating in.
     */
    public static List<War> getWarsByRegion(long regionId) {
        return getAll().stream()
                .filter(w -> w.getRegionIds().contains(regionId))
                .collect(Collectors.toList());
    }

    /**
     * Declares a new war between exactly two regions.
     */
    public static War declareWar(String name, double prize, Region regionA, Region regionB) {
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
     */
    public static War declareOwnershipWar(String name, Region regionA, Region regionB, int killsToWin, int timeout) {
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
     */
    public static boolean isOwnershipWar(War war) {
        return war != null && war.getWagerType() == War.WagerType.OWNERSHIP;
    }

    /**
     * Records a kill for the given region in an ownership war.
     */
    public static void recordKill(War war, Region killerRegion, Region victimRegion,
                                  OfflinePlayer killer, OfflinePlayer victim) {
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
     */
    public static @Nullable Region getOwnershipWinner(War war) {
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
     */
    public static @Nullable Region handleTimeout(War war) {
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
     */
    public static void endOwnershipWar(War war, Region winner) {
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
     */
    public static void transferOwnership(War war, Region loser, Region winner) {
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
     */
    public static void scheduleTimeout(War war) {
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
     */
    public static boolean canDeclareWar(Region regionA, Region regionB) {
        if (regionA.getUniqueId() == regionB.getUniqueId()) return false;
        return !isRegionInWar(regionA.getUniqueId()) && !isRegionInWar(regionB.getUniqueId());
    }

    /**
     * Adds a region to an existing war.
     */
    public static boolean addRegionToWar(War war, Region region) {
        if (war == null || isRegionInWar(region.getUniqueId())) return false;
        war.addRegionId(region.getUniqueId());
        return true;
    }

    /**
     * Ends and removes the war with the given ID.
     */
    public static void endWar(long warId) {
        Homestead.WAR_CACHE.remove(warId);
    }

    /**
     * Ends a war and declares a specific winner.
     */
    public static void forceEndWar(War war, Region winner) {
        if (war == null || !war.getRegionIds().contains(winner.getUniqueId())) return;

        List<OfflinePlayer> members = getMembersOfWar(war);
        tellPlayersWarEnded(members, winner);
        endWar(war.getUniqueId());
    }

    /**
     * Ends all active wars immediately.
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
     */
    public static long getWarDuration(War war) {
        return System.currentTimeMillis() - war.getStartedAt();
    }

    /**
     * Returns the war with the longest duration.
     */
    public static War getLongestWar() {
        return getAll().stream()
                .max(Comparator.comparingLong(WarManager::getWarDuration))
                .orElse(null);
    }

    /**
     * Returns the war with the highest prize.
     */
    public static War getRichestWar() {
        return getAll().stream()
                .max(Comparator.comparingDouble(War::getPrize))
                .orElse(null);
    }

    /**
     * Returns wars sorted by prize descending.
     */
    public static List<War> getWarLeaderboard(int limit) {
        return getAll().stream()
                .sorted(Comparator.comparingDouble(War::getPrize).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns the most recently declared wars.
     */
    public static List<War> getRecentWars(int limit) {
        return getAll().stream()
                .sorted(Comparator.comparingLong(War::getStartedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns all regions participating in a war.
     */
    public static List<Region> getWarParticipants(War war) {
        return war != null ? war.getRegions() : Collections.emptyList();
    }

    /**
     * Returns the number of regions in a war.
     */
    public static int getWarParticipantCount(War war) {
        return war != null ? war.getRegionIds().size() : 0;
    }

    /**
     * Returns the total number of unique players involved in a war.
     */
    public static int getWarMemberCount(War war) {
        return getMembersOfWar(war).size();
    }

    /**
     * Returns only online players participating in a war.
     */
    public static List<Player> getOnlineWarMembers(War war) {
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
     */
    public static List<OfflinePlayer> getMembersOfWar(long warId) {
        War war = findWar(warId);
        return getMembersOfWar(war);
    }

    /**
     * Collects all members and owners from every region in the war.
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
     */
    public static boolean isPlayerInWar(OfflinePlayer player) {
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
     */
    public static boolean isPlayerInWar(OfflinePlayer player, War war) {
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
     */
    public static boolean isRegionInWar(Region region) {
        return isRegionInWar(region.getUniqueId());
    }

    /**
     * Returns {@code true} if the given region is currently participating in any war.
     */
    public static boolean isRegionInWar(long regionId) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isWarsEnabled()) {
            return false;
        }

        return findWarByRegion(regionId) != null;
    }

    /**
     * Removes the given region from whichever war it belongs to, without ending the war.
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
     */
    public static void payPrize(War war, Region loser, Region winner) {
        double prize = loser.takeFromBank(war.getPrize());

        // The winner is being deleted, perhaps the loser too.
        if (prize > 0 && !winner.addToBank(prize, Double.POSITIVE_INFINITY)
                && !loser.addToBank(prize, Double.POSITIVE_INFINITY)) {
            OwedMoney.pay(loser.getOwnerId(), prize);
        }
    }

    /**
     * Updates the prize for a war.
     */
    public static void updateWarPrize(War war, double newPrize) {
        if (war == null) return;
        war.setPrize(newPrize);
    }

    /**
     * Sends a message to all online participants of a war.
     */
    public static void sendWarMessage(War war, String message) {
        for (Player player : getOnlineWarMembers(war)) {
            player.sendMessage(message);
        }
    }

    /**
     * Plays a sound to all online participants of a war.
     */
    public static void playWarSound(War war, Sound sound) {
        for (Player player : getOnlineWarMembers(war)) {
            player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 1f, 1f);
        }
    }

    /**
     * Notifies all war participants that the war has ended.
     */
    public static void tellPlayersWarEnded(List<OfflinePlayer> receivers, Region winner) {
        for (OfflinePlayer warPlayer : receivers) {
            if (warPlayer.isOnline()) {
                Player player = (Player) warPlayer;

                Messages.send(player, "common.war_end", winner.getName());
            }
        }
    }

    /**
     * Broadcasts the declaration of war to participants or the entire server.
     */
    public static void broadcastDeclarationOfWar(War war) {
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
     */
    public static boolean isNameUsed(String name) {
        return getAll().stream()
                .anyMatch(w -> w.getName().equalsIgnoreCase(name));
    }

    /**
     * Checks whether any active war already carries the supplied name (case-sensitive).
     */
    public static boolean isWarNameUsed(String name) {
        return getAll().stream()
                .anyMatch(w -> w.getName().equals(name));
    }

    /**
     * Removes all wars with invalid references: - Regions that no longer exist - Wars with fewer than 2
     * valid regions.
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
