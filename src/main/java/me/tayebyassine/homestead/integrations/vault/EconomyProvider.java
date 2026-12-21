package me.tayebyassine.homestead.integrations.vault;

import org.bukkit.OfflinePlayer;

/* Common interface for economy providers. */
public interface EconomyProvider {
    /* Returns the name. */
    String getName();

    /* Returns the balance. */
    double getBalance(OfflinePlayer player);

    /* Checks whether the player has the amount. */
    boolean has(OfflinePlayer player, double amount);

    /* Withdraws money from a player. */
    boolean withdraw(OfflinePlayer player, double amount);

    /* Deposits money to a player. */
    boolean deposit(OfflinePlayer player, double amount);
}