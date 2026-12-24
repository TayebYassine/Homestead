package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.economy.UpkeepUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/* Periodic task that charges region upkeep. */
public final class RegionUpkeep {
    private RegionUpkeep() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Trigger event for: Land Upkeep.
     */
    public static void trigger() {
        RegionPass.run(RegionUpkeep::pass);
    }

    /* Runs one pass over all regions. */
    private static void pass() {
        for (Land region : RegionManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            // A region in a war keeps its bank and land until the war ends; the upkeep stays due.
            if (WarManager.isRegionInWar(region)) {
                continue;
            }

            if (System.currentTimeMillis() > region.getUpkeepAt()) {
                double amountToPay = UpkeepUtility.getAmountToPay(region);

                if (!region.payFromBank(amountToPay)) {
                    int chunksToRemove = UpkeepUtility.getChunksToRemove(region);

                    if (chunksToRemove > 0) {
                        for (int i = 0; i < chunksToRemove; i++) {
                            ChunkManager.removeRandomChunk(region.getUniqueId());
                        }
                    }

                    OfflinePlayer owner = region.getOwner();

                    if (owner != null && owner.isOnline()) {
                        Player regionOwner = (Player) region.getOwner();

                        Placeholder placeholder = new Placeholder()
                                .add("{amount}", Formatter.getBalance(amountToPay))
                                .add("{region}", region.getName())
                                .add("{chunks}", String.valueOf(chunksToRemove));

                        Messages.send(regionOwner, "common.upkeep_error_cannot_pay", placeholder);
                    }
                } else {
                    region.setUpkeepAt(UpkeepUtility.getNewUpkeepAt());

                    OfflinePlayer owner = region.getOwner();

                    if (owner != null && owner.isOnline()) {
                        Player regionOwner = (Player) region.getOwner();

                        Placeholder placeholder = new Placeholder()
                                .add("{amount}", Formatter.getBalance(amountToPay))
                                .add("{region}", region.getName())
                                .add("{bank}", Formatter.getBalance(region.getBank()));

                        Messages.send(regionOwner, "common.upkeep_success", placeholder);
                    }
                }
            }
        }
    }
}
