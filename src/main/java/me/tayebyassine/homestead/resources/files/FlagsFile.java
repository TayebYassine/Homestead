package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.resources.ResourceFile;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * Typed accessor for {@code flags.yml}.
 */
public final class FlagsFile extends ResourceFile {

    /* Creates a new FlagsFile instance. */
    public FlagsFile(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Returns whether a flag is disabled by the server admin.
     *
     * @param flag Name of the flag.
     * @return Whether a flag is disabled by the server admin.
     */
    public boolean isFlagDisabled(String flag) {
        return getStringList("disabled-flags").contains(flag);
    }

    /**
     * Returns whether disabled flags are hidden from flag menus.
     *
     * @return Whether disabled flags are hidden from flag menus.
     */
    public boolean hideDisabledFlags() {
        return getBoolean("flags-configuration.hide-disabled-flags", false);
    }

    /**
     * Removes disabled flags from a menu list when hiding is enabled.
     *
     * @param flags Flags to filter.
     * @return Menu flags.
     */
    public List<String> getMenuFlags(List<String> flags) {
        if (!hideDisabledFlags()) return flags;

        final List<String> disabled = getStringList("disabled-flags");
        return flags.stream().filter(flag -> !disabled.contains(flag)).toList();
    }

    /**
     * Returns whether spawners ignore the spawn-limit flag.
     *
     * @return Whether spawners ignore the spawn-limit flag.
     */
    public boolean doSpawnersIgnoreSpawnFlags() {
        return getBoolean("flags-configuration.exclude-spawners", true);
    }

    /**
     * Returns whether trusted members are automatically granted all flags.
     *
     * @return Whether trusted members are automatically granted all flags.
     */
    public boolean allowFlagsOnPlayerTrust() {
        return getBoolean("flags-configuration.allow-all-flags-for-trusted-players", true);
    }

    /**
     * Returns the bitmask of default player flags.
     *
     * @return Bitmask of default player flags.
     */
    public long getDefaultPlayerFlags() {
        final List<String> keys = getKeysUnderPath("default-players-flags");
        long flags = 0L;

        for (String key : keys) {
            if (getBoolean("default-players-flags." + key)) {
                try {
                    flags = FlagCalculator.addFlag(flags, PlayerFlag.parse(key));
                } catch (IllegalArgumentException ignored) {
                    // Skip silently
                }
            }
        }
        return flags;
    }

    /**
     * Computes the bitmask of every player flag that is not disabled.
     *
     * @return All allowed player flags excluding disabled ones.
     */
    public long getAllAllowedPlayerFlagsExcludeDisabledOnes() {
        final List<String> keys = PlayerFlag.getFlags();
        long flags = 0L;

        for (String key : keys) {
            if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(key)) continue;

            flags = FlagCalculator.addFlag(flags, PlayerFlag.parse(key));
        }

        return flags;
    }

    /**
     * Computes the bitmask of default world flags defined in the config.
     *
     * @return Default world flags.
     */
    public long getDefaultWorldFlags() {
        final List<String> keys = getKeysUnderPath("default-world-flags");
        long flags = 0L;

        for (String key : keys) {
            if (getBoolean("default-world-flags." + key)) {
                try {
                    flags = FlagCalculator.addFlag(flags, WorldFlag.parse(key));
                } catch (IllegalArgumentException ignored) {
                    // Skip silently
                }
            }
        }
        return flags;
    }

    /**
     * Computes the bitmask of every world flag that is not disabled.
     *
     * @return All allowed world flags excluding disabled ones.
     */
    public long getAllAllowedWorldFlagsExcludeDisabledOnes() {
        final List<String> keys = WorldFlag.getFlags();
        long flags = 0L;

        for (String key : keys) {
            if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(key)) continue;

            flags = FlagCalculator.addFlag(flags, WorldFlag.parse(key));
        }

        return flags;
    }

    /**
     * Whether the wilderness-flags override system is enabled.
     *
     * @return Whether the wilderness-flags override system is enabled.
     */
    public boolean isWildernessFlagsEnabled() {
        return getBoolean("wilderness-flags.enabled");
    }

    /**
     * Returns the player-flags bitmask for a specific world, or {@code -1L} if the world has no override.
     *
     * @param worldName Name of the world.
     * @return Player-flags bitmask for a specific world, or {@code -1L} if the world has no override.
     */
    public long getWorldPlayerFlags(String worldName) {
        return getLong("wilderness-flags.worlds." + worldName + ".player_flags", -1L);
    }

    /**
     * Returns the world-flags bitmask for a specific world, or {@code -1L} if the world has no override.
     *
     * @param worldName Name of the world.
     * @return World-flags bitmask for a specific world, or {@code -1L} if the world has no override.
     */
    public long getWorldWorldFlags(String worldName) {
        return getLong("wilderness-flags.worlds." + worldName + ".world_flags", -1L);
    }
}
