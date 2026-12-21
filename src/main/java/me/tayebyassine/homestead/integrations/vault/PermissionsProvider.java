package me.tayebyassine.homestead.integrations.vault;

import org.bukkit.OfflinePlayer;

/* Common interface for permission providers. */
public interface PermissionsProvider {
    /* Returns the permissions name. */
    String getPermissionsName();

    /* Checks whether the player has the permission. */
    boolean has(OfflinePlayer player, String permission);

    /* Returns the primary group of the player. */
    String getPrimaryGroup(OfflinePlayer player);

    /* Returns the groups of the player. */
    String[] getGroups(OfflinePlayer player);

    /* Checks whether the player is in a group. */
    boolean inGroup(OfflinePlayer player, String group);
}