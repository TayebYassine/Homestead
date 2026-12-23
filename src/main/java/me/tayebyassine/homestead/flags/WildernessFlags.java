package me.tayebyassine.homestead.flags;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.util.minecraft.chunks.ProtectionMode;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

/* Checks wilderness flags for worlds. */
public final class WildernessFlags {
    /* Creates a new WildernessFlags instance. */
    private WildernessFlags() {
    }

    /* Checks whether wilderness flags are enabled. */
    public static boolean isEnabled() {
        return Resources.<FlagsFile>get(ResourceType.Flags).isWildernessFlagsEnabled();
    }

    /* Returns the player flags. */
    private static long getPlayerFlags(String worldName) {
        return Resources.<FlagsFile>get(ResourceType.Flags).getWorldPlayerFlags(worldName);
    }

    /* Returns the world flags. */
    private static long getWorldFlags(String worldName) {
        return Resources.<FlagsFile>get(ResourceType.Flags).getWorldWorldFlags(worldName);
    }

    /* Checks whether the player flag is allowed. */
    public static boolean isPlayerFlagAllowed(@NotNull World world, @NotNull PlayerFlag flag) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return isPlayerFlagAllowed(world, flag.getBitmask());
    }

    /* Checks whether the player flag is allowed. */
    public static boolean isPlayerFlagAllowed(World world, long flag) {
        if (world == null) return true;

        return isPlayerFlagAllowed(world.getName(), flag);
    }

    /* Checks whether the player flag is allowed. */
    public static boolean isPlayerFlagAllowed(@NotNull String worldName, long flag) {
        if (worldName == null) {
            throw new IllegalArgumentException("Parameter 'worldName' must not be null.");
        }

        if (ProtectionMode.isEnabled()) return false;

        if (!isEnabled()) return true;

        long flags = getPlayerFlags(worldName);

        if (flags == -1) return true;

        return FlagCalculator.isFlagSet(flags, flag);
    }

    /* Checks whether the world flag is allowed. */
    public static boolean isWorldFlagAllowed(@NotNull World world, @NotNull WorldFlag flag) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return isWorldFlagAllowed(world, flag.getBitmask());
    }

    /* Checks whether the world flag is allowed. */
    public static boolean isWorldFlagAllowed(World world, long flag) {
        if (world == null) return true;

        return isWorldFlagAllowed(world.getName(), flag);
    }

    /* Checks whether the world flag is allowed. */
    public static boolean isWorldFlagAllowed(@NotNull String worldName, long flag) {
        if (worldName == null) {
            throw new IllegalArgumentException("Parameter 'worldName' must not be null.");
        }

        if (ProtectionMode.isEnabled()) return false;

        if (!isEnabled()) return true;

        long flags = getWorldFlags(worldName);

        if (flags == -1) return true;

        return FlagCalculator.isFlagSet(flags, flag);
    }
}
