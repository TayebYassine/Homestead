package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.items.ItemUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * Resolves active wars when a region owner dies.
 */
public final class PlayerDeathListener implements Listener {
    /* Handles the player death event. */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        List<Land> ownedRegions = RegionManager.getRegionsOwnedByPlayer(victim);

        for (Land region : ownedRegions) {
            War war = WarManager.findWarByRegion(region.getUniqueId());

            if (war == null) {
                continue;
            }

            if (WarManager.isOwnershipWar(war)) {
                handleOwnershipWarDeath(war, victim, killer, event);
                continue;
            }

            handleMoneyWarDeath(war, region, victim, event);
            break;
        }
    }

    /* Handles the ownership war death action. */
    private void handleOwnershipWarDeath(War war, Player victim, Player killer, PlayerDeathEvent event) {
        if (killer == null) return;

        List<Long> landIds = war.getLandIds();
        if (landIds.size() != 2) return;

        Land victimRegion = RegionManager.getRegionsOwnedByPlayer(victim).stream().findFirst().orElse(null);
        Land killerRegion = RegionManager.getRegionsOwnedByPlayer(killer).stream().findFirst().orElse(null);

        if (victimRegion == null || killerRegion == null) return;

        if (!landIds.contains(victimRegion.getUniqueId()) || !landIds.contains(killerRegion.getUniqueId())) return;

        if (victimRegion.getUniqueId() == killerRegion.getUniqueId()) return;

        if (!Database.refusesChanges(victim)) {
            WarManager.recordKill(war, killerRegion, victimRegion, killer, victim);
        }

        War updatedWar = WarManager.findWar(war.getUniqueId());
        if (updatedWar == null) return;

        boolean keepInventory = Resources.<RegionsFile>get(ResourceType.Regions).isWarKeepInventory();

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
    private void handleMoneyWarDeath(War war, Land region, Player victim, PlayerDeathEvent event) {
        // The war goes on, and its rule for the inventory stays.
        if (!Database.refusesChanges(victim) && !endMoneyWar(war, region, victim)) {
            return;
        }

        boolean keepInventory = Resources.<RegionsFile>get(ResourceType.Regions).isWarKeepInventory();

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
     * Ends the war of a region whose owner died.
     *
     * @return {@code false} if another death ended it
     * @param war the war
     * @param region the region
     * @param victim the victim
     */
    private boolean endMoneyWar(War war, Land region, Player victim) {
        final List<OfflinePlayer> warMembers = List.copyOf(WarManager.getMembersOfWar(war.getUniqueId()));

        war = WarManager.removeRegionFromWar(region.getUniqueId());

        if (war == null) {
            return false;
        }

        Land winner = war.getWinner();

        Cooldown.startCooldown(victim, Cooldown.Type.WAR_FLAG_DISABLED);

        if (winner != null) {
            distributePrize(war, region, winner);
            giveHeadToWinner(winner, victim);

            OfflinePlayer winnerOwner = winner.getOwner();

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

        OfflinePlayer offlineOwner = winner.getOwner();
        Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner != null) {
            Messages.send(owner, "common.war_player_winner");
        }
    }

    /* Gives the player head to the winner. */
    private void giveHeadToWinner(Land winner, Player victim) {
        if (!Resources.<RegionsFile>get(ResourceType.Regions).isWarGiveHead()) {
            return;
        }

        OfflinePlayer offlineOwner = winner.getOwner();
        Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner == null) {
            return;
        }

        ItemStack head = ItemUtility.getPlayerHead(victim);

        if (owner.getInventory().firstEmpty() == -1) {
            owner.getWorld().dropItemNaturally(owner.getLocation(), head);
        } else {
            owner.getInventory().addItem(head);
        }
    }
}