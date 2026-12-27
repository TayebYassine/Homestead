package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.war.WarKillEvent;
import me.tayebyassine.homestead.api.events.war.WarOwnershipTransferEvent;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.OwedMoney;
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
     * @return Total number of active wars.
     */
    public static int getWarCount() {
        return getAll().size();
    }

    /**
     * Returns all active wars.
     *
     * @return All active wars.
     */
    public static List<War> getAll() {
        return Homestead.WAR_CACHE.getAll();
    }

    /**
     * Returns all active wars (alias for semantic clarity).
     *
     * @return All active wars (alias for semantic clarity).
     */
    public static List<War> getActiveWars() {
        return getAll();
    }

    /**
     * Retrieves the war with the exact ID.
     *
     * @param warId ID of the war.
     * @return War with the exact ID.
     */
    @Nullable
    public static War findWar(long warId) {
        return Homestead.WAR_CACHE.get(warId);
    }

    /**
     * Retrieves the war with the exact name (case-sensitive).
     *
     * @param name Name to look up.
     * @return War with the exact name (case-sensitive).
     */
    @Nullable
    public static War findWar(@NotNull String name) {
        return getAll().stream()
                .filter(w -> w.getName().equals(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Finds a war by name (case-insensitive).
     *
     * @param name Name to look up.
     * @return War by name (case-insensitive), or {@code null} if none exists.
     */
    @Nullable
    public static War findWarIgnoreCase(@NotNull String name) {
        return getAll().stream()
                .filter(w -> w.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all war names for tab-completion.
     *
     * @return All war names for tab-completion.
     */
    public static List<String> getWarNames() {
        return getAll().stream()
                .map(War::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns the war the given land is participating in.
     *
     * @param landId ID of the land.
     * @return War the given land is participating in.
     */
    @Nullable
    public static War findWarByLand(long landId) {
        return getAll().stream()
                .filter(w -> w.getLandIds().contains(landId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all wars a land is participating in.
     *
     * @param land Target land.
     * @return All wars a land is participating in.
     */
    public static List<War> getWarsByLand(@NotNull Land land) {
        return getWarsByLand(land.getUniqueId());
    }

    /**
     * Returns all wars a land is participating in.
     *
     * @param landId ID of the land.
     * @return All wars a land is participating in.
     */
    public static List<War> getWarsByLand(long landId) {
        return getAll().stream()
                .filter(w -> w.getLandIds().contains(landId))
                .collect(Collectors.toList());
    }

    /**
     * Declares a new war between exactly two lands.
     *
     * @param name Name to use.
     * @param prize Prize amount.
     * @param landA First land.
     * @param landB Second land.
     * @return New war between exactly two lands.
     */
    public static War declareWar(@NotNull String name, double prize, @NotNull Land landA, @NotNull Land landB) {
        if (landA.getUniqueId() == landB.getUniqueId()) {
            throw new IllegalArgumentException("A war must involve two distinct lands.");
        }

        if (isLandInWar(landA.getUniqueId()) || isLandInWar(landB.getUniqueId())) {
            throw new IllegalStateException("One of the lands is currently in a war.");
        }

        final War war = new War(name);

        war.setDescription(Resources.<LanguageFile>get(ResourceType.Language).getDefaultWarDescription());
        war.addLandId(landA.getUniqueId());
        war.addLandId(landB.getUniqueId());
        war.setPrize(prize);

        Homestead.WAR_CACHE.putOrUpdate(war);

        return war;
    }

    /**
     * Declares an ownership wager war between two lands.
     *
     * @param name Name to use.
     * @param landA First land.
     * @param landB Second land.
     * @param killsToWin Kills needed to win.
     * @param timeout Timeout timestamp.
     * @return Ownership wager war between two lands.
     */
    public static War declareOwnershipWar(@NotNull String name, @NotNull Land landA, @NotNull Land landB, int killsToWin, int timeout) {
        if (landA.getUniqueId() == landB.getUniqueId()) {
            throw new IllegalArgumentException("A war must involve two distinct lands.");
        }

        if (isLandInWar(landA.getUniqueId()) || isLandInWar(landB.getUniqueId())) {
            throw new IllegalStateException("One of the lands is currently in a war.");
        }

        final War war = new War(name);

        war.setDescription(Resources.<LanguageFile>get(ResourceType.Language).getDefaultWarDescription());
        war.addLandId(landA.getUniqueId());
        war.addLandId(landB.getUniqueId());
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
     * @param war Target war.
     * @return Whether a war is an ownership wager war.
     */
    public static boolean isOwnershipWar(@NotNull War war) {
        return war != null && war.getWagerType() == War.WagerType.OWNERSHIP;
    }

    /**
     * Records a kill for the given land in an ownership war.
     *
     * @param war Target war.
     * @param killerLand Land of the killer.
     * @param victimLand Land of the victim.
     * @param killer Player who killed the victim.
     * @param victim Player who was killed.
     */
    public static void recordKill(@NotNull War war, @NotNull Land killerLand, @NotNull Land victimLand,
                                  @NotNull OfflinePlayer killer, @NotNull OfflinePlayer victim) {
        if (!isOwnershipWar(war)) return;

        final List<Long> landIds = war.getLandIds();
        if (landIds.size() != 2) return;

        final boolean isAttacker = landIds.get(0) == killerLand.getUniqueId();

        if (isAttacker) {
            war.setAttackerKills(war.getAttackerKills() + 1);
        } else {
            war.setDefenderKills(war.getDefenderKills() + 1);
        }

        final WarKillEvent killEvent = new WarKillEvent(war, killerLand, victimLand, killer, victim);
        Bukkit.getPluginManager().callEvent(killEvent);

        final Land winner = getOwnershipWinner(war);
        if (winner != null) {
            endOwnershipWar(war, winner);
        }
    }

    /**
     * Determines the winner of an ownership war based on kill counts.
     *
     * @param war Target war.
     * @return Ownership winner.
     */
    public static @Nullable Land getOwnershipWinner(@NotNull War war) {
        if (!isOwnershipWar(war)) return null;

        final int attackerKills = war.getAttackerKills();
        final int defenderKills = war.getDefenderKills();
        final int killsToWin = war.getKillsToWin();

        if (killsToWin <= 0) return null;

        final List<Long> landIds = war.getLandIds();
        if (landIds.size() != 2) return null;

        if (attackerKills >= killsToWin) {
            return LandManager.findLand(landIds.get(0));
        }
        if (defenderKills >= killsToWin) {
            return LandManager.findLand(landIds.get(1));
        }

        return null;
    }

    /**
     * Checks if an ownership war has timed out and declares a winner based on kills.
     *
     * @param war Target war.
     * @return Whether an ownership war has timed out and declares a winner based on kills.
     */
    public static @Nullable Land handleTimeout(@NotNull War war) {
        if (!isOwnershipWar(war) || !war.hasTimedOut()) return null;

        final Land winner = getHighestKillsWinner(war);
        if (winner != null) {
            endOwnershipWar(war, winner);
        } else {
            endWar(war.getUniqueId());
        }
        return winner;
    }

    /**
     * When time runs out, the land with more kills wins.
     *
     * @param war Target war.
     * @return Highest kills winner.
     */
    private static @Nullable Land getHighestKillsWinner(War war) {
        final List<Long> landIds = war.getLandIds();
        if (landIds.size() != 2) return null;

        final int attackerKills = war.getAttackerKills();
        final int defenderKills = war.getDefenderKills();

        if (attackerKills > defenderKills) {
            return LandManager.findLand(landIds.get(0));
        } else if (defenderKills > attackerKills) {
            return LandManager.findLand(landIds.get(1));
        }

        return null;
    }

    /**
     * Ends an ownership war and transfers the loser's land ownership.
     *
     * @param war Target war.
     * @param winner Land that receives the prize.
     */
    public static void endOwnershipWar(@NotNull War war, @NotNull Land winner) {
        final List<Long> landIds = war.getLandIds();
        if (landIds.size() != 2) {
            endWar(war.getUniqueId());
            return;
        }

        final long loserId = landIds.get(0) == winner.getUniqueId() ? landIds.get(1) : landIds.get(0);
        final Land loser = LandManager.findLand(loserId);

        final List<OfflinePlayer> warMembers = List.copyOf(getMembersOfWar(war.getUniqueId()));

        if (loser != null) {
            transferOwnership(war, loser, winner);
        }

        tellPlayersWarEnded(warMembers, winner);
        endWar(war.getUniqueId());
    }

    /**
     * Transfers ownership of a land from its current owner to a member of the winning land.
     *
     * @param war Target war.
     * @param loser Land that pays the prize.
     * @param winner Land that receives the prize.
     */
    public static void transferOwnership(@NotNull War war, @NotNull Land loser, @NotNull Land winner) {
        final OfflinePlayer oldOwner = loser.getOwner();
        if (oldOwner == null) return;

        final OfflinePlayer newOwner = findEligibleRecipient(winner);
        if (newOwner == null) return;

        final WarOwnershipTransferEvent transferEvent = new WarOwnershipTransferEvent(war, loser, oldOwner, newOwner);
        Bukkit.getPluginManager().callEvent(transferEvent);

        loser.setOwner(newOwner);
    }

    /**
     * Finds a member of the winning land who can receive ownership.
     *
     * @param winner Land that receives the prize.
     * @return Member of the winning land who can receive ownership, or {@code null} if none exists.
     */
    private static @Nullable OfflinePlayer findEligibleRecipient(Land winner) {
        final List<Member> members = MemberManager.getMembersOfLand(winner);

        for (Member member : members) {
            final OfflinePlayer player = member.getPlayer();
            if (player != null && player.isOnline()) {
                return player;
            }
        }

        for (Member member : members) {
            final OfflinePlayer player = member.getPlayer();
            if (player != null) {
                return player;
            }
        }

        return winner.getOwner();
    }

    /**
     * Schedules a timeout task for an ownership war.
     *
     * @param war Target war.
     */
    public static void scheduleTimeout(@NotNull War war) {
        if (!isOwnershipWar(war) || war.getTimeout() <= 0) return;

        final long delayMillis = war.getTimeout() - System.currentTimeMillis();
        if (delayMillis <= 0) {
            handleTimeout(war);
            return;
        }

        final long delayTicks = delayMillis / 50;

        handleTimeoutLater(war.getUniqueId(), (int) Math.max(1, delayTicks / 20));
    }

    /* Ends the war when the timeout is over. */
    private static void handleTimeoutLater(long warId, int seconds) {
        Homestead.getInstance().runSyncTaskLater(() -> {
            final War war = findWar(warId);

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
     * Checks if two lands can declare war (pre-flight validation).
     *
     * @param landA First land.
     * @param landB Second land.
     * @return Whether two lands can declare war (pre-flight validation).
     */
    public static boolean canDeclareWar(@NotNull Land landA, @NotNull Land landB) {
        if (landA.getUniqueId() == landB.getUniqueId()) return false;
        return !isLandInWar(landA.getUniqueId()) && !isLandInWar(landB.getUniqueId());
    }

    /**
     * Adds a land to an existing war.
     *
     * @param war Target war.
     * @param land Target land.
     * @return Whether the addition succeeded.
     */
    public static boolean addLandToWar(War war, @NotNull Land land) {
        if (war == null || isLandInWar(land.getUniqueId())) return false;
        war.addLandId(land.getUniqueId());
        return true;
    }

    /**
     * Ends and removes the war with the given ID.
     *
     * @param warId ID of the war.
     */
    public static void endWar(long warId) {
        Homestead.WAR_CACHE.remove(warId);
    }

    /**
     * Ends a war and declares a specific winner.
     *
     * @param war Target war.
     * @param winner Land that receives the prize.
     */
    public static void forceEndWar(War war, @NotNull Land winner) {
        if (war == null || !war.getLandIds().contains(winner.getUniqueId())) return;

        final List<OfflinePlayer> members = getMembersOfWar(war);
        tellPlayersWarEnded(members, winner);
        endWar(war.getUniqueId());
    }

    /**
     * Ends all active wars immediately.
     *
     * @return All active wars immediately.
     */
    public static int endAllWars() {
        final List<Long> toEnd = getAll().stream()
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
     * @param war Target war.
     * @return How long a war has been running in milliseconds.
     */
    public static long getWarDuration(@NotNull War war) {
        return System.currentTimeMillis() - war.getStartedAt();
    }

    /**
     * Returns the war with the longest duration.
     *
     * @return War with the longest duration.
     */
    @Nullable
    public static War getLongestWar() {
        return getAll().stream()
                .max(Comparator.comparingLong(WarManager::getWarDuration))
                .orElse(null);
    }

    /**
     * Returns the war with the highest prize.
     *
     * @return War with the highest prize.
     */
    @Nullable
    public static War getRichestWar() {
        return getAll().stream()
                .max(Comparator.comparingDouble(War::getPrize))
                .orElse(null);
    }

    /**
     * Returns wars sorted by prize descending.
     *
     * @param limit Maximum number of entries to return.
     * @return Wars sorted by prize descending.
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
     * @param limit Maximum number of entries to return.
     * @return Most recently declared wars.
     */
    public static List<War> getRecentWars(int limit) {
        return getAll().stream()
                .sorted(Comparator.comparingLong(War::getStartedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Returns all lands participating in a war.
     *
     * @param war Target war.
     * @return All lands participating in a war.
     */
    public static List<Land> getWarParticipants(@NotNull War war) {
        return war != null ? war.getLands() : Collections.emptyList();
    }

    /**
     * Returns the number of lands in a war.
     *
     * @param war Target war.
     * @return Number of lands in a war.
     */
    public static int getWarParticipantCount(@NotNull War war) {
        return war != null ? war.getLandIds().size() : 0;
    }

    /**
     * Returns the total number of unique players involved in a war.
     *
     * @param war Target war.
     * @return Total number of unique players involved in a war.
     */
    public static int getWarMemberCount(@NotNull War war) {
        return getMembersOfWar(war).size();
    }

    /**
     * Returns only online players participating in a war.
     *
     * @param war Target war.
     * @return Only online players participating in a war.
     */
    public static List<Player> getOnlineWarMembers(@NotNull War war) {
        final List<Player> online = new ArrayList<>();
        for (OfflinePlayer p : getMembersOfWar(war)) {
            if (p.isOnline()) {
                online.add((Player) p);
            }
        }
        return online;
    }

    /**
     * Collects all members and owners from every land in the war.
     *
     * @param warId ID of the war.
     * @return Members of war.
     */
    public static List<OfflinePlayer> getMembersOfWar(long warId) {
        final War war = findWar(warId);
        return getMembersOfWar(war);
    }

    /**
     * Collects all members and owners from every land in the war.
     *
     * @param war Target war.
     * @return Members of war.
     */
    public static List<OfflinePlayer> getMembersOfWar(War war) {
        if (war == null || war.getLandIds().size() < 2) {
            return Collections.emptyList();
        }

        final Set<OfflinePlayer> players = new HashSet<>();
        for (Land land : war.getLands()) {
            MemberManager.getMembersOfLand(land).forEach(m -> {
                final OfflinePlayer p = m.getPlayer();
                if (p != null) players.add(p);
            });
            final OfflinePlayer owner = land.getOwner();
            if (owner != null) players.add(owner);
        }

        return new ArrayList<>(players);
    }

    /**
     * Returns {@code true} if the given player is a member or owner of any active war.
     *
     * @param player Player to check.
     * @return {@code true} if the given player is a member or owner of any active war.
     */
    public static boolean isPlayerInWar(@NotNull OfflinePlayer player) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()) return false;

        final UUID pid = player.getUniqueId();
        return getAll().stream().anyMatch(war ->
                war.getLands().stream().anyMatch(r -> {
                    final OfflinePlayer owner = r.getOwner();
                    return (owner != null && owner.getUniqueId().equals(pid)) ||
                            MemberManager.getMembersOfLand(r).stream().anyMatch(m -> m.getPlayerId().equals(pid));
                })
        );
    }

    /**
     * Returns {@code true} if the given player is a member or owner of the specified war.
     *
     * @param player Player to check.
     * @param war Target war.
     * @return {@code true} if the given player is a member or owner of the specified war.
     */
    public static boolean isPlayerInWar(@NotNull OfflinePlayer player, War war) {
        if (war == null || !Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()) return false;

        final UUID pid = player.getUniqueId();

        return war.getLands().stream().anyMatch(r -> {
            final OfflinePlayer owner = r.getOwner();
            return (owner != null && owner.getUniqueId().equals(pid)) ||
                    MemberManager.getMembersOfLand(r).stream().anyMatch(m -> m.getPlayerId().equals(pid));
        });
    }

    /**
     * Returns {@code true} if the given land is currently participating in any war.
     *
     * @param land Target land.
     * @return {@code true} if the given land is currently participating in any war.
     */
    public static boolean isLandInWar(@NotNull Land land) {
        return isLandInWar(land.getUniqueId());
    }

    /**
     * Returns {@code true} if the given land is currently participating in any war.
     *
     * @param landId ID of the land.
     * @return {@code true} if the given land is currently participating in any war.
     */
    public static boolean isLandInWar(long landId) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()) {
            return false;
        }

        return findWarByLand(landId) != null;
    }

    /**
     * Removes the given land from whichever war it belongs to, without ending the war.
     *
     * @param landId ID of the land.
     * @return War after the removal, or {@code null} if the war ended.
     */
    @Nullable
    public static War removeLandFromWar(long landId) {
        for (War war : getAll()) {
            if (war.removeLandId(landId)) {
                return war;
            }
        }
        return null;
    }

    /**
     * Moves the prize of a war, as far as the loser's bank has it, into the winner's bank.
     *
     * @param war Target war.
     * @param loser Land that pays.
     * @param winner Land that is paid.
     */
    public static void payPrize(@NotNull War war, @NotNull Land loser, @NotNull Land winner) {
        final double prize = loser.takeFromBank(war.getPrize());

        // The winner is being deleted, perhaps the loser too.
        if (prize > 0 && !winner.addToBank(prize, Double.POSITIVE_INFINITY)
                && !loser.addToBank(prize, Double.POSITIVE_INFINITY)) {
            OwedMoney.pay(loser.getOwnerId(), prize);
        }
    }

    /**
     * Updates the prize for a war.
     *
     * @param war Target war.
     * @param newPrize New prize amount.
     */
    public static void updateWarPrize(War war, double newPrize) {
        if (war == null) return;
        war.setPrize(newPrize);
    }

    /**
     * Sends a message to all online participants of a war.
     *
     * @param war Target war.
     * @param message Message to send.
     */
    public static void sendWarMessage(@NotNull War war, @NotNull String message) {
        for (Player player : getOnlineWarMembers(war)) {
            player.sendMessage(message);
        }
    }

    /**
     * Plays a sound to all online participants of a war.
     *
     * @param war Target war.
     * @param sound Sound to play.
     */
    public static void playWarSound(@NotNull War war, @NotNull Sound sound) {
        for (Player player : getOnlineWarMembers(war)) {
            player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 1f, 1f);
        }
    }

    /**
     * Notifies all war participants that the war has ended.
     *
     * @param receivers Players who receive the message.
     * @param winner Land that receives the prize.
     */
    public static void tellPlayersWarEnded(@NotNull List<OfflinePlayer> receivers, @NotNull Land winner) {
        for (OfflinePlayer warPlayer : receivers) {
            if (warPlayer.isOnline()) {
                final Player player = (Player) warPlayer;

                Messages.send(player, "common.war_end", winner.getName());
            }
        }
    }

    /**
     * Broadcasts the declaration of war to participants or the entire server.
     *
     * @param war Target war.
     */
    public static void broadcastDeclarationOfWar(@NotNull War war) {
        final String type = Resources.<LandsFile>get(ResourceType.Lands).getWarBroadcastType();

        switch (type.toLowerCase()) {
            case "lands": {
                final List<OfflinePlayer> players = WarManager.getMembersOfWar(war.getUniqueId());

                for (OfflinePlayer p : players) {
                    if (p.isOnline()) {
                        sendBroadcastMessage((Player) p, war, war.getLands().get(0), war.getLands().get(1));
                    }
                }

                break;
            }
            case "server": {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    sendBroadcastMessage(p, war, war.getLands().get(0), war.getLands().get(1));
                }

                Logger.debug("[Broadcast - War] Declaration of War: Name = " + war.getName() + ", Lands = " + war.getLands().get(0).getName() + " & " + war.getLands().get(1).getName());

                break;
            }
        }
    }

    /* Sends the broadcast message. */
    private static void sendBroadcastMessage(Player player, War war, Land landA, Land landB) {
        final List<String> listString = Resources.<LanguageFile>get(ResourceType.Language).getWarDeclarationMessages(war.getWagerType());

        final long timeout = war.getTimeout();

        final Placeholder placeholder = new Placeholder()
                .add("{war-name}", war.getName())
                .add("{landplayer}", landA.getName())
                .add("{landtarget}", landB.getName())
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
     * @param name Name to use.
     * @return Whether any active war already carries the supplied name (case-insensitive).
     */
    public static boolean isNameUsed(@NotNull String name) {
        return getAll().stream()
                .anyMatch(w -> w.getName().equalsIgnoreCase(name));
    }

    /**
     * Checks whether any active war already carries the supplied name (case-sensitive).
     *
     * @param name Name to use.
     * @return Whether any active war already carries the supplied name (case-sensitive).
     */
    public static boolean isWarNameUsed(@NotNull String name) {
        return getAll().stream()
                .anyMatch(w -> w.getName().equals(name));
    }

    /**
     * Removes all wars with invalid references: - Lands that no longer exist - Wars with fewer than 2
     * valid lands.
     *
     * @return Number of removed All wars.
     */
    public static int cleanupInvalidWars() {
        final List<Long> toRemove = new ArrayList<>();

        for (War war : Homestead.WAR_CACHE.getAll()) {
            final List<Long> validLands = new ArrayList<>();
            for (Long landId : war.getLandIds()) {
                if (LandManager.findLand(landId) != null) {
                    validLands.add(landId);
                }
            }

            if (validLands.size() < 2) {
                toRemove.add(war.getUniqueId());
            } else if (validLands.size() != war.getLandIds().size()) {
                war.setLandIds(validLands);
            }
        }

        for (Long id : toRemove) {
            endWar(id);
        }
        return toRemove.size();
    }
}
