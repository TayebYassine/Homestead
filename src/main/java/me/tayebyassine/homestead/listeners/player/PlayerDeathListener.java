package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.item.ItemUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * Resolves active wars when a land owner dies.
 */
public final class PlayerDeathListener implements Listener {
    /* Handles the player death event. */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        final Player victim = event.getEntity();
        final Player killer = victim.getKiller();

        final List<Land> ownedLands = LandManager.getLandsOwnedByPlayer(victim);

        for (Land land : ownedLands) {
            final War war = WarManager.findWarByLand(land.getUniqueId());

            if (war == null) {
                continue;
            }

            if (WarManager.isOwnershipWar(war)) {
                handleOwnershipWarDeath(war, victim, killer, event);
                continue;
            }

            handleMoneyWarDeath(war, land, victim, event);
            break;
        }
    }

    /* Handles the ownership war death action. */
    private void handleOwnershipWarDeath(War war, Player victim, Player killer, PlayerDeathEvent event) {
        if (killer == null) return;

        final List<Long> landIds = war.getLandIds();
        if (landIds.size() != 2) return;

        final Land victimLand = LandManager.getLandsOwnedByPlayer(victim).stream().findFirst().orElse(null);
        final Land killerLand = LandManager.getLandsOwnedByPlayer(killer).stream().findFirst().orElse(null);

        if (victimLand == null || killerLand == null) return;

        if (!landIds.contains(victimLand.getUniqueId()) || !landIds.contains(killerLand.getUniqueId())) return;

        if (victimLand.getUniqueId() == killerLand.getUniqueId()) return;

        if (!Database.refusesChanges(victim)) {
            WarManager.recordKill(war, killerLand, victimLand, killer, victim);
        }

        final War updatedWar = WarManager.findWar(war.getUniqueId());
        if (updatedWar == null) return;

        final boolean keepInventory = Resources.<LandsFile>get(ResourceType.Lands).isWarKeepInventory();

        if (keepInventory) {
            event.setKeepInventory(true);
            event.getDrops().clear();
        } else {
            if (event.getKeepInventory()) {
                for (ItemStack item : victim.getInventory().getContents()) {
                    if (item != null) event.getDrops().add(item);
                }
            }
            event.setKeepInventory(false);
        }
    }

    /* Handles the money war death action. */
    private void handleMoneyWarDeath(War war, Land land, Player victim, PlayerDeathEvent event) {
        // The war goes on, and its rule for the inventory stays.
        if (!Database.refusesChanges(victim) && !endMoneyWar(war, land, victim)) {
            return;
        }

        final boolean keepInventory = Resources.<LandsFile>get(ResourceType.Lands).isWarKeepInventory();

        if (keepInventory) {
            event.setKeepInventory(true);
            event.getDrops().clear();
        } else {
            if (event.getKeepInventory()) {
                for (ItemStack item : victim.getInventory().getContents()) {
                    if (item != null) event.getDrops().add(item);
                }
            }
            event.setKeepInventory(false);
        }
    }

    /**
     * Ends the war of a land whose owner died.
     *
     * @return {@code false} if another death ended it.
     * @param war Target war.
     * @param land Target land.
     * @param victim Player who was killed.
     */
    private boolean endMoneyWar(War war, Land land, Player victim) {
        final List<OfflinePlayer> warMembers = List.copyOf(WarManager.getMembersOfWar(war.getUniqueId()));

        war = WarManager.removeLandFromWar(land.getUniqueId());

        if (war == null) {
            return false;
        }

        final Land winner = war.getWinner();

        Cooldown.startCooldown(victim, Cooldown.Type.WAR_FLAG_DISABLED);

        if (winner != null) {
            distributePrize(war, land, winner);
            giveHeadToWinner(winner, victim);

            final OfflinePlayer winnerOwner = winner.getOwner();

            if (winnerOwner != null && winnerOwner.isOnline()) {
                Cooldown.startCooldown(Objects.requireNonNull(winnerOwner.getPlayer()), Cooldown.Type.WAR_FLAG_DISABLED);
            }
        }

        WarManager.tellPlayersWarEnded(warMembers, winner);

        WarManager.endWar(war.getUniqueId());

        Messages.send(victim, "common.war_player_death");

        return true;
    }

    /* Distributes the prize. */
    private void distributePrize(War war, Land loser, Land winner) {
        if (war.getPrize() <= 0) {
            return;
        }

        WarManager.payPrize(war, loser, winner);

        final OfflinePlayer offlineOwner = winner.getOwner();
        final Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner != null) {
            Messages.send(owner, "common.war_player_winner");
        }
    }

    /* Gives the player head to the winner. */
    private void giveHeadToWinner(Land winner, Player victim) {
        if (!Resources.<LandsFile>get(ResourceType.Lands).isWarGiveHead()) {
            return;
        }

        final OfflinePlayer offlineOwner = winner.getOwner();
        final Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner == null) {
            return;
        }

        final ItemStack head = ItemUtility.getPlayerHead(victim);

        if (owner.getInventory().firstEmpty() == -1) {
            owner.getWorld().dropItemNaturally(owner.getLocation(), head);
        } else {
            owner.getInventory().addItem(head);
        }
    }
}