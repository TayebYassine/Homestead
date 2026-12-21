package me.tayebyassine.homestead.util.minecraft.plugins;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/* Helpers for plugin integrations. */
public final class IntegrationUtility {
    /* Creates a new IntegrationUtility instance. */
    private IntegrationUtility() {
    }

    /* Returns the plugin instance. */
    public static Plugin getInstance(Integration plugin) {
        return Bukkit.getServer().getPluginManager().getPlugin(plugin.getName());
    }

    /* Returns the plugin instance. */
    public static Plugin getInstance(String pluginName) {
        return Bukkit.getServer().getPluginManager().getPlugin(pluginName);
    }

    /* Checks whether the integration plugin is enabled. */
    public static boolean isEnabled(Integration plugin) {
        Plugin instance = getInstance(plugin);

        return instance != null && instance.isEnabled();
    }

    /* Checks whether the named plugin is enabled. */
    public static boolean isEnabled(String pluginName) {
        Plugin instance = getInstance(pluginName);

        return instance != null && instance.isEnabled();
    }

    /* Supported plugin integrations. */
    public enum Integration {
        VAULT("Vault"),
        PAPI("PlaceholderAPI"),
        DYNMAP("dynmap"),
        PL3XMAP("Pl3xMap"),
        SQUAREMAP("squaremap"),
        BLUEMAP("BlueMap"),
        NEXO("Nexo"),
        ITEMSADDER("ItemsAdder"),
        CRAFTENGINE("CraftEngine");


        private final String name;

        /* Creates a new Integration instance. */
        Integration(String name) {
            this.name = name;
        }

        /* Returns the name. */
        public String getName() {
            return this.name;
        }
    }
}
