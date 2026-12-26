package me.tayebyassine.homestead.utility.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.OfflinePlayer;

/* Reads player bank balances. */
public final class PlayerBank {
    private PlayerBank() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the balance of the player. */
    public static double get(OfflinePlayer player) {
        if (!Homestead.VAULT.isEconomyReady()) {
            return 0.0;
        }

        return Homestead.VAULT.getEconomy().getBalance(player);
    }

    /* Checks whether the player has the amount. */
    public static boolean has(OfflinePlayer player, double amount) {
        return get(player) >= amount;
    }

    /**
     * Gives money to a player.
     *
     * @param player Player who receives the money.
     * @param amount Amount to deposit.
     * @return {@code true} if the player got the amount.
     */
    public static boolean deposit(OfflinePlayer player, double amount) {
        if (amount <= 0) {
            return true;
        }

        try {
            return player != null && Double.isFinite(amount) && Homestead.VAULT.isEconomyReady() && Homestead.VAULT.getEconomy().deposit(player, amount);
        } catch (RuntimeException e) {
            Logger.error(e);
            return false;
        }
    }

    /**
     * Takes money from a player.
     *
     * @param player Player whose money is taken.
     * @param amount Amount to withdraw.
     * @return {@code true} if the player paid the amount.
     */
    public static boolean withdraw(OfflinePlayer player, double amount) {
        if (amount <= 0) {
            return true;
        }

        try {
            return player != null && Double.isFinite(amount) && Homestead.VAULT.isEconomyReady() && Homestead.VAULT.getEconomy().withdraw(player, amount);
        } catch (RuntimeException e) {
            Logger.error(e);
            return false;
        }
    }
}
