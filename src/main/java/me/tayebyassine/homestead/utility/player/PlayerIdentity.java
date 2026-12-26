package me.tayebyassine.homestead.utility.player;

import org.bukkit.OfflinePlayer;

/* Compares players by their unique ID. */
public final class PlayerIdentity {
    private PlayerIdentity() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Checks whether both players share the same unique ID. */
    public static boolean equals(OfflinePlayer first, OfflinePlayer second) {
        return first.getUniqueId().equals(second.getUniqueId());
    }
}
