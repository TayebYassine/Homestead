package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.rent.RentExpireEvent;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/* Periodic task that handles region rent. */
public final class RegionRent {
    private RegionRent() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Trigger event for: Land Rent.
     */
    public static void trigger() {
        RegionPass.run(RegionRent::pass);
    }

    /* Runs one pass over all rents. */
    private static void pass() {
        for (Land region : RegionManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            SeRent rent = region.getRent();

            if (rent.hasRenter() && rent.isExpired()) {
                OfflinePlayer renter = rent.getRenter();

                if (!region.endRent()) {
                    continue;
                }

                if (renter != null) {
                    Homestead.callEvent(new RentExpireEvent(region, null, renter, rent));

                    if (renter.isOnline()) {
                        Player player = renter.getPlayer();
                        if (player != null) {
                            Messages.send(player, "common.rent_end", region.getName());
                        }
                    }

                    OfflinePlayer owner = region.getOwner();
                    if (owner != null && owner.isOnline()) {
                        Player ownerPlayer = owner.getPlayer();
                        if (ownerPlayer != null) {
                            Messages.send(ownerPlayer, "common.rent_end", region.getName());
                        }
                    }
                }
            }
        }

        for (SubsetArea subArea : SubAreaManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            SeRent rent = subArea.getRent();
            Land region = subArea.getLand();

            if (region != null && rent.hasRenter() && rent.isExpired()) {
                OfflinePlayer renter = rent.getRenter();

                if (!subArea.endRent()) {
                    continue;
                }

                if (renter != null) {
                    Homestead.callEvent(new RentExpireEvent(region, subArea, renter, rent));

                    if (renter.isOnline()) {
                        Player player = renter.getPlayer();
                        if (player != null) {
                            Messages.send(player, "common.rent_subarea_end", subArea.getName(), subArea.getLandName());
                        }
                    }

                    OfflinePlayer owner = subArea.getLand().getOwner();
                    if (owner != null && owner.isOnline()) {
                        Player ownerPlayer = owner.getPlayer();
                        if (ownerPlayer != null) {
                            Messages.send(ownerPlayer, "common.rent_subarea_end", subArea.getName(), subArea.getLandName());
                        }
                    }
                }
            }
        }
    }
}
