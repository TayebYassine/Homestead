package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.War;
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
 *
 * <p>For money wager wars: If the dead player owned a region that is currently at war, the war ends
 * and the opposing region is declared the winner (receiving the prize and the loser's head, if configured).</p>
 *
 * <p>For ownership wager wars: Player kills are tracked toward the kill goal.
 * The war ends when a team reaches the kill goal or on timeout.</p>
 */
public final class PlayerDeathListener implements Listener {
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        List<Region> ownedRegions = RegionManager.getRegionsOwnedByPlayer(victim);

        for (Region region : ownedRegions) {
            if (!WarManager.isRegionInWar(region.getUniqueId())) {
                continue;
            }

            War war = WarManager.findWarByRegion(region.getUniqueId());

            if (WarManager.isOwnershipWar(war)) {
                handleOwnershipWarDeath(war, victim, killer, event);
                continue;
            }

            handleMoneyWarDeath(war, region, victim, event);
            break;
        }
    }

    private void handleOwnershipWarDeath(War war, Player victim, Player killer, PlayerDeathEvent event) {
        if (killer == null) return;

        List<Long> regionIds = war.getRegionIds();
        if (regionIds.size() != 2) return;

        Region victimRegion = RegionManager.getRegionsOwnedByPlayer(victim).stream().findFirst().orElse(null);
        Region killerRegion = RegionManager.getRegionsOwnedByPlayer(killer).stream().findFirst().orElse(null);

        if (victimRegion == null || killerRegion == null) return;

        if (!regionIds.contains(victimRegion.getUniqueId()) || !regionIds.contains(killerRegion.getUniqueId())) return;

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

    private void handleMoneyWarDeath(War war, Region region, Player victim, PlayerDeathEvent event) {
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
     */
    private boolean endMoneyWar(War war, Region region, Player victim) {
        final List<OfflinePlayer> warMembers = List.copyOf(WarManager.getMembersOfWar(war.getUniqueId()));

        war = WarManager.removeRegionFromWar(region.getUniqueId());

        if (war == null) {
            return false;
        }

        Region winner = war.getWinner();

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

    private void distributePrize(War war, Region loser, Region winner) {
        double prize = war.getPrize();

        if (prize <= 0) {
            return;
        }

        double available = Math.min(prize, loser.getBank());

        if (available > 0) {
            loser.withdrawBank(available);
            winner.depositBank(available);
        }

        OfflinePlayer offlineOwner = winner.getOwner();
        Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner != null) {
            Messages.send(owner, "common.war_player_winner");
        }
    }

    private void giveHeadToWinner(Region winner, Player victim) {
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