package me.tayebyassine.homestead.util.minecraft.players;

import me.tayebyassine.homestead.Homestead;
import org.bukkit.OfflinePlayer;

public final class PlayerBank {
    private PlayerBank() {
    }

    public static double get(OfflinePlayer player) {
        if (!Homestead.VAULT.isEconomyReady()) {
            return 0.0;
        }

        return Homestead.VAULT.getEconomy().getBalance(player);
    }

    public static boolean has(OfflinePlayer player, double amount) {
        return get(player) >= amount;
    }

    public static void deposit(OfflinePlayer player, double amount) {
        if (!Homestead.VAULT.isEconomyReady()) {
            return;
        }

        Homestead.VAULT.getEconomy().deposit(player, amount);
    }

    /**
     * Takes money from a player.
     *
     * @return {@code true} if the player paid the amount
     */
    public static boolean withdraw(OfflinePlayer player, double amount) {
        if (amount <= 0) {
            return true;
        }

        return Double.isFinite(amount) && Homestead.VAULT.isEconomyReady()
                && Homestead.VAULT.getEconomy().withdraw(player, amount);
    }
}
