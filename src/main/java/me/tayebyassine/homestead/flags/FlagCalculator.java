package me.tayebyassine.homestead.flags;

import org.jetbrains.annotations.NotNull;
import java.util.ArrayList;
import java.util.List;

/**
 * Provides bitwise helpers for combining, checking, and converting {@link PlayerFlag},
 * {@link WorldFlag}, and {@link ControlFlag} values.
 */
public final class FlagCalculator {
    private FlagCalculator() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Combines flags into a single bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return Combined bitmask.
     */
    public static long addFlag(@NotNull long... flags) {
        long combined = 0;
        for (long flag : flags) {
            combined |= flag;
        }
        return combined;
    }

    /**
     * Removes a flag from a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag bitmask.
     * @return Number of removed Flags.
     */
    public static long removeFlag(long flags, long flag) {
        return flags & ~flag;
    }

    /**
     * Checks whether a flag is set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag bitmask.
     * @return Whether a flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, long flag) {
        return (flags & flag) != 0;
    }

    /**
     * Checks whether all the given flags are set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param requiredFlags Flags that must be set.
     * @return Whether all the given flags are set in a combined bitmask.
     */
    public static boolean areAllFlagsSet(long flags, @NotNull long... requiredFlags) {
        for (long flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether at least one of the given flags is set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flagsToCheck Flags to check.
     * @return Whether at least one of the given flags is set in a combined bitmask.
     */
    public static boolean isAnyFlagSet(long flags, @NotNull long... flagsToCheck) {
        for (long flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Counts how many of the given flags are set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flagsToCheck Flags to check.
     * @return Number of flags that are set.
     */
    public static int countFlagsSet(long flags, @NotNull long... flagsToCheck) {
        int count = 0;
        for (long flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Toggles a flag, adding it if absent and removing it if present.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag bitmask.
     * @return Bitmask with the flag toggled.
     */
    public static long toggleFlag(long flags, long flag) {
        return flags ^ flag;
    }

    /**
     * Removes several flags at once from a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flagsToRemove Flags to remove.
     * @return Number of removed Several flags.
     */
    public static long removeFlags(long flags, @NotNull long... flagsToRemove) {
        long mask = 0;
        for (long flag : flagsToRemove) {
            mask |= flag;
        }
        return flags & ~mask;
    }

    /**
     * Combines multiple player flags into a single bitmask.
     *
     * @param flags Flags to combine.
     * @return Combined bitmask.
     */
    public static long addFlag(@NotNull PlayerFlag... flags) {
        long combined = 0;
        for (PlayerFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a player flag from a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to remove.
     * @return Number of removed Player flags.
     */
    public static long removeFlag(long flags, @NotNull PlayerFlag flag) {
        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a player flag is set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to check.
     * @return Whether a player flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, @NotNull PlayerFlag flag) {
        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified player flags are set.
     *
     * @param flags Combined flag bitmask.
     * @param requiredFlags Flags that must be set.
     * @return Whether all specified player flags are set.
     */
    public static boolean areAllFlagsSet(long flags, @NotNull PlayerFlag... requiredFlags) {
        for (PlayerFlag flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if any of the specified player flags are set.
     *
     * @param flags Combined flag bitmask.
     * @param flagsToCheck Flags to check.
     * @return Whether any of the specified player flags are set.
     */
    public static boolean isAnyFlagSet(long flags, @NotNull PlayerFlag... flagsToCheck) {
        for (PlayerFlag flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a player flag in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to toggle.
     * @return Bitmask with the flag toggled.
     */
    public static long toggleFlag(long flags, @NotNull PlayerFlag flag) {
        return flags ^ flag.getBitmask();
    }

    /**
     * Combines multiple world flags into a single bitmask.
     *
     * @param flags Flags to combine.
     * @return Combined bitmask.
     */
    public static long addFlag(@NotNull WorldFlag... flags) {
        long combined = 0;
        for (WorldFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a world flag from a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to remove.
     * @return Number of removed World flags.
     */
    public static long removeFlag(long flags, @NotNull WorldFlag flag) {
        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a world flag is set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to check.
     * @return Whether a world flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, @NotNull WorldFlag flag) {
        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified world flags are set.
     *
     * @param flags Combined flag bitmask.
     * @param requiredFlags Flags that must be set.
     * @return Whether all specified world flags are set.
     */
    public static boolean areAllFlagsSet(long flags, @NotNull WorldFlag... requiredFlags) {
        for (WorldFlag flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if any of the specified world flags are set.
     *
     * @param flags Combined flag bitmask.
     * @param flagsToCheck Flags to check.
     * @return Whether any of the specified world flags are set.
     */
    public static boolean isAnyFlagSet(long flags, @NotNull WorldFlag... flagsToCheck) {
        for (WorldFlag flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a world flag in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to toggle.
     * @return Bitmask with the flag toggled.
     */
    public static long toggleFlag(long flags, @NotNull WorldFlag flag) {
        return flags ^ flag.getBitmask();
    }

    /**
     * Combines multiple control flags into a single bitmask.
     *
     * @param flags Flags to combine.
     * @return Combined bitmask.
     */
    public static long addFlag(@NotNull ControlFlag... flags) {
        long combined = 0;
        for (ControlFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a control flag from a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to remove.
     * @return Number of removed Control flags.
     */
    public static long removeFlag(long flags, @NotNull ControlFlag flag) {
        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a control flag is set in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to check.
     * @return Whether a control flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, @NotNull ControlFlag flag) {
        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified control flags are set.
     *
     * @param flags Combined flag bitmask.
     * @param requiredFlags Flags that must be set.
     * @return Whether all specified control flags are set.
     */
    public static boolean areAllFlagsSet(long flags, @NotNull ControlFlag... requiredFlags) {
        for (ControlFlag flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if any of the specified control flags are set.
     *
     * @param flags Combined flag bitmask.
     * @param flagsToCheck Flags to check.
     * @return Whether any of the specified control flags are set.
     */
    public static boolean isAnyFlagSet(long flags, @NotNull ControlFlag... flagsToCheck) {
        for (ControlFlag flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a control flag in a combined bitmask.
     *
     * @param flags Combined flag bitmask.
     * @param flag Flag to toggle.
     * @return Bitmask with the flag toggled.
     */
    public static long toggleFlag(long flags, @NotNull ControlFlag flag) {
        return flags ^ flag.getBitmask();
    }

    /**
     * Converts an array of PlayerFlags to a combined bitmask.
     *
     * @param flags Flags to combine.
     * @return Combined bitmask.
     */
    public static long toBitmask(@NotNull PlayerFlag... flags) {
        return addFlag(flags);
    }

    /**
     * Converts an array of WorldFlags to a combined bitmask.
     *
     * @param flags Flags to combine.
     * @return Combined bitmask.
     */
    public static long toBitmask(@NotNull WorldFlag... flags) {
        return addFlag(flags);
    }

    /**
     * Converts an array of ControlFlags to a combined bitmask.
     *
     * @param flags Flags to combine.
     * @return Combined bitmask.
     */
    public static long toBitmask(@NotNull ControlFlag... flags) {
        return addFlag(flags);
    }

    /**
     * Returns a list of PlayerFlag enums that are set in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of PlayerFlag enums that are set in the given bitmask.
     */
    public static List<PlayerFlag> getSetPlayerFlags(long flags) {
        final List<PlayerFlag> set = new ArrayList<>();
        for (PlayerFlag flag : PlayerFlag.values()) {
            if (isFlagSet(flags, flag)) {
                set.add(flag);
            }
        }
        return set;
    }

    /**
     * Returns a list of WorldFlag enums that are set in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of WorldFlag enums that are set in the given bitmask.
     */
    public static List<WorldFlag> getSetWorldFlags(long flags) {
        final List<WorldFlag> set = new ArrayList<>();
        for (WorldFlag flag : WorldFlag.values()) {
            if (isFlagSet(flags, flag)) {
                set.add(flag);
            }
        }
        return set;
    }

    /**
     * Returns a list of ControlFlag enums that are set in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of ControlFlag enums that are set in the given bitmask.
     */
    public static List<ControlFlag> getSetControlFlags(long flags) {
        final List<ControlFlag> set = new ArrayList<>();
        for (ControlFlag flag : ControlFlag.values()) {
            if (isFlagSet(flags, flag)) {
                set.add(flag);
            }
        }
        return set;
    }

    /**
     * Returns a list of PlayerFlag enums that are NOT set in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of PlayerFlag enums that are NOT set in the given bitmask.
     */
    public static List<PlayerFlag> getUnsetPlayerFlags(long flags) {
        final List<PlayerFlag> unset = new ArrayList<>();
        for (PlayerFlag flag : PlayerFlag.values()) {
            if (!isFlagSet(flags, flag)) {
                unset.add(flag);
            }
        }
        return unset;
    }

    /**
     * Returns a list of WorldFlag enums that are NOT set in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of WorldFlag enums that are NOT set in the given bitmask.
     */
    public static List<WorldFlag> getUnsetWorldFlags(long flags) {
        final List<WorldFlag> unset = new ArrayList<>();
        for (WorldFlag flag : WorldFlag.values()) {
            if (!isFlagSet(flags, flag)) {
                unset.add(flag);
            }
        }
        return unset;
    }

    /**
     * Returns a list of ControlFlag enums that are NOT set in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of ControlFlag enums that are NOT set in the given bitmask.
     */
    public static List<ControlFlag> getUnsetControlFlags(long flags) {
        final List<ControlFlag> unset = new ArrayList<>();
        for (ControlFlag flag : ControlFlag.values()) {
            if (!isFlagSet(flags, flag)) {
                unset.add(flag);
            }
        }
        return unset;
    }
}