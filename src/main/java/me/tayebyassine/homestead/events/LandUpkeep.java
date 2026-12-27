package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.economy.UpkeepUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/* Periodic task that charges land upkeep. */
public final class LandUpkeep {
    private LandUpkeep() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Trigger event for: Land Upkeep.
     */
    public static void trigger() {
        LandPass.run(LandUpkeep::pass);
    }

    /* Runs one pass over all lands. */
    private static void pass() {
        for (Land land : LandManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            // A land in a war keeps its bank and land until the war ends; the upkeep stays due.
            if (WarManager.isLandInWar(land)) {
                continue;
            }

            if (System.currentTimeMillis() > land.getUpkeepAt()) {
                final double amountToPay = UpkeepUtility.getAmountToPay(land);

                if (!land.payFromBank(amountToPay)) {
                    final int chunksToRemove = UpkeepUtility.getChunksToRemove(land);

                    if (chunksToRemove > 0) {
                        for (int i = 0; i < chunksToRemove; i++) {
                            ChunkManager.removeRandomChunk(land.getUniqueId());
                        }
                    }

                    final OfflinePlayer owner = land.getOwner();

                    if (owner != null && owner.isOnline()) {
                        final Player landOwner = (Player) land.getOwner();

                        final Placeholder placeholder = new Placeholder()
                                .add("{amount}", Formatter.getBalance(amountToPay))
                                .add("{land}", land.getName())
                                .add("{chunks}", String.valueOf(chunksToRemove));

                        Messages.send(landOwner, "common.upkeep_error_cannot_pay", placeholder);
                    }
                } else {
                    land.setUpkeepAt(UpkeepUtility.getNewUpkeepAt());

                    final OfflinePlayer owner = land.getOwner();

                    if (owner != null && owner.isOnline()) {
                        final Player landOwner = (Player) land.getOwner();

                        final Placeholder placeholder = new Placeholder()
                                .add("{amount}", Formatter.getBalance(amountToPay))
                                .add("{land}", land.getName())
                                .add("{bank}", Formatter.getBalance(land.getBank()));

                        Messages.send(landOwner, "common.upkeep_success", placeholder);
                    }
                }
            }
        }
    }
}
