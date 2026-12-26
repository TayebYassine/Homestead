package me.tayebyassine.homestead.utility.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;

/* Reads the permission group of a player. */
public final class PlayerGroup {
    private PlayerGroup() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the primary permission group of the player, or null when it is not available. */
    @Nullable
    public static String getPlayerGroup(OfflinePlayer player) {
        if (Limits.getLimitsMethod() != Limits.LimitMethod.GROUPS) return null;

        try {
            if (player.isOnline()) {
                return Homestead.VAULT.getPermissions().getPrimaryGroup(player);
            }
        } catch (Exception e) {
            Logger.error("Unable to find a service provider for permissions and groups, using the default group \"default\".");
            Logger.error("Please install a plugin that supports permissions and groups. We recommend installing the LuckPerms plugin.");
            Logger.error("To ignore this warning, change the limits method to \"static\" in this setting: limits.method");
        }

        return null;
    }
}
