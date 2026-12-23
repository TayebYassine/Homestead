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
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long addFlag(@NotNull long... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        long combined = 0;
        for (long flag : flags) {
            combined |= flag;
        }
        return combined;
    }

    /**
     * Removes a flag from a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     */
    public static long removeFlag(long flags, long flag) {
        return flags & ~flag;
    }

    /**
     * Checks whether a flag is set in a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     */
    public static boolean isFlagSet(long flags, long flag) {
        return (flags & flag) != 0;
    }

    /**
     * Checks whether all the given flags are set in a combined bitmask.
     *
     * @param flags the flags
     * @param requiredFlags the required flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean areAllFlagsSet(long flags, @NotNull long... requiredFlags) {
        if (requiredFlags == null) {
            throw new IllegalArgumentException("Parameter 'requiredFlags' must not be null.");
        }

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
     * @param flags the flags
     * @param flagsToCheck the flags to check
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isAnyFlagSet(long flags, @NotNull long... flagsToCheck) {
        if (flagsToCheck == null) {
            throw new IllegalArgumentException("Parameter 'flagsToCheck' must not be null.");
        }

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
     * @param flags the flags
     * @param flagsToCheck the flags to check
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int countFlagsSet(long flags, @NotNull long... flagsToCheck) {
        if (flagsToCheck == null) {
            throw new IllegalArgumentException("Parameter 'flagsToCheck' must not be null.");
        }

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
     * @param flags the flags
     * @param flag the flag
     * @return the result
     */
    public static long toggleFlag(long flags, long flag) {
        return flags ^ flag;
    }

    /**
     * Removes several flags at once from a combined bitmask.
     *
     * @param flags the flags
     * @param flagsToRemove the flags to remove
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long removeFlags(long flags, @NotNull long... flagsToRemove) {
        if (flagsToRemove == null) {
            throw new IllegalArgumentException("Parameter 'flagsToRemove' must not be null.");
        }

        long mask = 0;
        for (long flag : flagsToRemove) {
            mask |= flag;
        }
        return flags & ~mask;
    }

    /**
     * Combines multiple player flags into a single bitmask.
     *
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long addFlag(@NotNull PlayerFlag... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        long combined = 0;
        for (PlayerFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a player flag from a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long removeFlag(long flags, @NotNull PlayerFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a player flag is set in a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isFlagSet(long flags, @NotNull PlayerFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified player flags are set.
     *
     * @param flags the flags
     * @param requiredFlags the required flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean areAllFlagsSet(long flags, @NotNull PlayerFlag... requiredFlags) {
        if (requiredFlags == null) {
            throw new IllegalArgumentException("Parameter 'requiredFlags' must not be null.");
        }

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
     * @param flags the flags
     * @param flagsToCheck the flags to check
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isAnyFlagSet(long flags, @NotNull PlayerFlag... flagsToCheck) {
        if (flagsToCheck == null) {
            throw new IllegalArgumentException("Parameter 'flagsToCheck' must not be null.");
        }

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
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long toggleFlag(long flags, @NotNull PlayerFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return flags ^ flag.getBitmask();
    }

    /**
     * Combines multiple world flags into a single bitmask.
     *
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long addFlag(@NotNull WorldFlag... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        long combined = 0;
        for (WorldFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a world flag from a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long removeFlag(long flags, @NotNull WorldFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a world flag is set in a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isFlagSet(long flags, @NotNull WorldFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified world flags are set.
     *
     * @param flags the flags
     * @param requiredFlags the required flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean areAllFlagsSet(long flags, @NotNull WorldFlag... requiredFlags) {
        if (requiredFlags == null) {
            throw new IllegalArgumentException("Parameter 'requiredFlags' must not be null.");
        }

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
     * @param flags the flags
     * @param flagsToCheck the flags to check
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isAnyFlagSet(long flags, @NotNull WorldFlag... flagsToCheck) {
        if (flagsToCheck == null) {
            throw new IllegalArgumentException("Parameter 'flagsToCheck' must not be null.");
        }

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
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long toggleFlag(long flags, @NotNull WorldFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return flags ^ flag.getBitmask();
    }

    /**
     * Combines multiple control flags into a single bitmask.
     *
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long addFlag(@NotNull ControlFlag... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        long combined = 0;
        for (ControlFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a control flag from a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long removeFlag(long flags, @NotNull ControlFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a control flag is set in a combined bitmask.
     *
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isFlagSet(long flags, @NotNull ControlFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified control flags are set.
     *
     * @param flags the flags
     * @param requiredFlags the required flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean areAllFlagsSet(long flags, @NotNull ControlFlag... requiredFlags) {
        if (requiredFlags == null) {
            throw new IllegalArgumentException("Parameter 'requiredFlags' must not be null.");
        }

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
     * @param flags the flags
     * @param flagsToCheck the flags to check
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isAnyFlagSet(long flags, @NotNull ControlFlag... flagsToCheck) {
        if (flagsToCheck == null) {
            throw new IllegalArgumentException("Parameter 'flagsToCheck' must not be null.");
        }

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
     * @param flags the flags
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long toggleFlag(long flags, @NotNull ControlFlag flag) {
        if (flag == null) {
            throw new IllegalArgumentException("Parameter 'flag' must not be null.");
        }

        return flags ^ flag.getBitmask();
    }

    /**
     * Converts an array of PlayerFlags to a combined bitmask.
     *
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long toBitmask(@NotNull PlayerFlag... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        return addFlag(flags);
    }

    /**
     * Converts an array of WorldFlags to a combined bitmask.
     *
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long toBitmask(@NotNull WorldFlag... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        return addFlag(flags);
    }

    /**
     * Converts an array of ControlFlags to a combined bitmask.
     *
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long toBitmask(@NotNull ControlFlag... flags) {
        if (flags == null) {
            throw new IllegalArgumentException("Parameter 'flags' must not be null.");
        }

        return addFlag(flags);
    }

    /**
     * Returns a list of PlayerFlag enums that are set in the given bitmask.
     *
     * @param flags the flags
     * @return the set player flags
     */
    public static List<PlayerFlag> getSetPlayerFlags(long flags) {
        List<PlayerFlag> set = new ArrayList<>();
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
     * @param flags the flags
     * @return the set world flags
     */
    public static List<WorldFlag> getSetWorldFlags(long flags) {
        List<WorldFlag> set = new ArrayList<>();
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
     * @param flags the flags
     * @return the set control flags
     */
    public static List<ControlFlag> getSetControlFlags(long flags) {
        List<ControlFlag> set = new ArrayList<>();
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
     * @param flags the flags
     * @return the unset player flags
     */
    public static List<PlayerFlag> getUnsetPlayerFlags(long flags) {
        List<PlayerFlag> unset = new ArrayList<>();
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
     * @param flags the flags
     * @return the unset world flags
     */
    public static List<WorldFlag> getUnsetWorldFlags(long flags) {
        List<WorldFlag> unset = new ArrayList<>();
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
     * @param flags the flags
     * @return the unset control flags
     */
    public static List<ControlFlag> getUnsetControlFlags(long flags) {
        List<ControlFlag> unset = new ArrayList<>();
        for (ControlFlag flag : ControlFlag.values()) {
            if (!isFlagSet(flags, flag)) {
                unset.add(flag);
            }
        }
        return unset;
    }
}