package me.tayebyassine.homestead.integrations.vault;

import me.tayebyassine.homestead.Homestead;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.Nullable;

/* Economy provider for legacy Vault. */
public class LegacyVaultProvider implements EconomyProvider, PermissionsProvider {
    private final Homestead plugin;
    private Economy economy;
    private Permission permissions;

    /* Creates the legacy vault provider. */
    public LegacyVaultProvider(Homestead plugin) {
        this.plugin = plugin;
    }

    /* Sets up the economy provider. */
    public boolean setupEconomy() {
        final RegisteredServiceProvider<Economy> rsp = this.plugin.getServer().getServicesManager()
                .getRegistration(Economy.class);

        if (rsp == null) {
            return false;
        }

        economy = rsp.getProvider();

        return economy != null;
    }

    /* Sets up the permissions provider. */
    public boolean setupPermissions() {
        final RegisteredServiceProvider<Permission> rsp = this.plugin.getServer().getServicesManager()
                .getRegistration(Permission.class);

        if (rsp == null) {
            return false;
        }

        permissions = rsp.getProvider();

        return permissions != null;
    }

    /* Returns the name. */
    @Override
    public String getName() {
        return economy != null ? economy.getName() : "None";
    }

    /* Returns the balance. */
    @Override
    public double getBalance(OfflinePlayer player) {
        if (economy == null) {
            return 0.0;
        }
        return economy.getBalance(player);
    }

    /* Checks whether the player has the amount. */
    @Override
    public boolean has(OfflinePlayer player, double amount) {
        if (economy == null) {
            return false;
        }
        return economy.has(player, amount);
    }

    /* Withdraws money from a player. */
    @Override
    public boolean withdraw(OfflinePlayer player, double amount) {
        if (economy == null) {
            return false;
        }
        final EconomyResponse response = economy.withdrawPlayer(player, amount);
        return response.transactionSuccess();
    }

    /* Deposits money to a player. */
    @Override
    public boolean deposit(OfflinePlayer player, double amount) {
        if (economy == null) {
            return false;
        }
        final EconomyResponse response = economy.depositPlayer(player, amount);
        return response.transactionSuccess();
    }

    /* Returns the permissions name. */
    @Override
    public String getPermissionsName() {
        return permissions != null ? permissions.getName() : "None";
    }

    /* Checks whether the player has the permission. */
    @Override
    public boolean has(OfflinePlayer player, String permission) {
        if (permissions == null || player.getName() == null) return false;
        return permissions.playerHas(null, player, permission);
    }

    /* Returns the primary group of the player. */
    @Override
    @Nullable
    public String getPrimaryGroup(OfflinePlayer player) {
        if (permissions == null || player.getName() == null) return null;
        return permissions.getPrimaryGroup(null, player);
    }

    /* Returns the groups of the player. */
    @Override
    public String[] getGroups(OfflinePlayer player) {
        if (permissions == null || player.getName() == null) return new String[0];
        return permissions.getPlayerGroups(null, player);
    }

    /* Checks whether the player is in a group. */
    @Override
    public boolean inGroup(OfflinePlayer player, String group) {
        if (permissions == null || player.getName() == null) return false;
        return permissions.playerInGroup(null, player, group);
    }

    /* Returns the economy. */
    public EconomyProvider getEconomy() {
        return this;
    }

    /* Returns the permissions. */
    public PermissionsProvider getPermissions() {
        return this;
    }
}