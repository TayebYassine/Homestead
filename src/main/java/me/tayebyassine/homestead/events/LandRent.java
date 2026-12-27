package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.rent.RentExpireEvent;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/* Periodic task that handles land rent. */
public final class LandRent {
    private LandRent() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Trigger event for: Land Rent.
     */
    public static void trigger() {
        LandPass.run(LandRent::pass);
    }

    /* Runs one pass over all rents. */
    private static void pass() {
        for (Land land : LandManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            final SeRent rent = land.getRent();

            if (rent.hasRenter() && rent.isExpired()) {
                final OfflinePlayer renter = rent.getRenter();

                if (!land.endRent()) {
                    continue;
                }

                if (renter != null) {
                    Homestead.callEvent(new RentExpireEvent(land, null, renter, rent));

                    if (renter.isOnline()) {
                        final Player player = renter.getPlayer();
                        if (player != null) {
                            Messages.send(player, "common.rent_end", land.getName());
                        }
                    }

                    final OfflinePlayer owner = land.getOwner();
                    if (owner != null && owner.isOnline()) {
                        final Player ownerPlayer = owner.getPlayer();
                        if (ownerPlayer != null) {
                            Messages.send(ownerPlayer, "common.rent_end", land.getName());
                        }
                    }
                }
            }
        }

        for (SubsetArea subsetArea : SubsetAreaManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            final SeRent rent = subsetArea.getRent();
            final Land land = subsetArea.getLand();

            if (land != null && rent.hasRenter() && rent.isExpired()) {
                final OfflinePlayer renter = rent.getRenter();

                if (!subsetArea.endRent()) {
                    continue;
                }

                if (renter != null) {
                    Homestead.callEvent(new RentExpireEvent(land, subsetArea, renter, rent));

                    if (renter.isOnline()) {
                        final Player player = renter.getPlayer();
                        if (player != null) {
                            Messages.send(player, "common.rent_subsetarea_end", subsetArea.getName(), subsetArea.getLandName());
                        }
                    }

                    final OfflinePlayer owner = subsetArea.getLand().getOwner();
                    if (owner != null && owner.isOnline()) {
                        final Player ownerPlayer = owner.getPlayer();
                        if (ownerPlayer != null) {
                            Messages.send(ownerPlayer, "common.rent_subsetarea_end", subsetArea.getName(), subsetArea.getLandName());
                        }
                    }
                }
            }
        }
    }
}
