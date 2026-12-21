package me.tayebyassine.homestead.util.minecraft.chunks;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.Bukkit;

/* Temporary mode that disables protection checks. */
public final class ProtectionMode {
    private static volatile boolean ENABLED = false;
    private static volatile boolean MANUALLY_DISABLED = false;
    private static volatile boolean MANUALLY_ENABLED = false;

    /* Creates a new ProtectionMode instance. */
    private ProtectionMode() {
    }

    /* Checks whether protection mode is enabled. */
    public static boolean isEnabled() {
        return ENABLED;
    }

    /* Sets whether protection mode is enabled. */
    public static void setEnabled(boolean value) {
        if (value) {
            MANUALLY_ENABLED = true;
            enable();
        } else {
            disable();
        }
    }

    /* Enables protection mode for a while. */
    public static void enableAutomatic() {
        if (MANUALLY_DISABLED) {
            return;
        }

        enable();
    }

    /* Enables protection mode. */
    public static void enable() {
        if (ENABLED) {
            return;
        }

        ENABLED = true;
        MANUALLY_DISABLED = false;

        Logger.error("============================================================");
        Logger.error("PROTECTION MODE HAS BEEN ENABLED");
        Logger.error("The plugin encountered a critical failure and can no longer");
        Logger.error("operate normally. Every region claim is now locked down and");
        Logger.error("no player can modify claimed chunks, including server OPs.");
        Logger.error("Use '/hsadmin protectionmode false' to disable it manually once");
        Logger.error("the underlying issue is resolved.");
        Logger.error("============================================================");

        Bukkit.broadcast("§c[HOMESTEAD] Protection mode has been enabled. All region claims are locked down.", "homestead.commands.homesteadadmin");
        Bukkit.broadcast(MANUALLY_ENABLED
                ? "§c[HOMESTEAD] It stays enabled until an operator runs §7/hsadmin protectionmode false§c."
                : "§c[HOMESTEAD] The plugin is not fully functional. It resumes by itself once the region data can be loaded and stored again.", "homestead.commands.homesteadadmin");
        Bukkit.broadcast("§c[HOMESTEAD] Please check the console for more details.", "homestead.commands.homesteadadmin");
    }

    /* Disables protection mode. */
    public static void disable() {
        if (!Database.isImported()) {
            Logger.error("Protection mode stays enabled: the region data has not been loaded yet.");
            return;
        }

        if (!ENABLED) {
            MANUALLY_DISABLED = true;
            return;
        }

        end();
        MANUALLY_DISABLED = true;
    }

    /**
     * End protection mode without preventing it from being enabled automatically later.
     */
    public static void end() {
        MANUALLY_ENABLED = false;

        if (!ENABLED) {
            return;
        }

        ENABLED = false;

        Logger.info("Protection mode disabled. The plugin has resumed normal operation.");

        Bukkit.broadcast("§a[HOMESTEAD] Protection mode has been disabled. Region claims are no longer locked down.", "homestead.commands.homesteadadmin");
    }

    /**
     * End protection mode, unless an operator turned it on.
     */
    public static void endAutomatic() {
        if (!MANUALLY_ENABLED) {
            end();
        }
    }

    /* Clears the manual override. */
    public static void clearManualOverride() {
        MANUALLY_DISABLED = false;
    }
}
