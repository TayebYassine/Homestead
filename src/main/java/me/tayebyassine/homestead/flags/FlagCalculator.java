package me.tayebyassine.homestead.flags;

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
     */
    public static long addFlag(long... flags) {
        long combined = 0;
        for (long flag : flags) {
            combined |= flag;
        }
        return combined;
    }

    /**
     * Removes a flag from a combined bitmask.
     */
    public static long removeFlag(long flags, long flag) {
        return flags & ~flag;
    }

    /**
     * Checks whether a flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, long flag) {
        return (flags & flag) != 0;
    }

    /**
     * Checks whether all the given flags are set in a combined bitmask.
     */
    public static boolean areAllFlagsSet(long flags, long... requiredFlags) {
        for (long flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether at least one of the given flags is set in a combined bitmask.
     */
    public static boolean isAnyFlagSet(long flags, long... flagsToCheck) {
        for (long flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Counts how many of the given flags are set in a combined bitmask.
     */
    public static int countFlagsSet(long flags, long... flagsToCheck) {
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
     */
    public static long toggleFlag(long flags, long flag) {
        return flags ^ flag;
    }

    /**
     * Removes several flags at once from a combined bitmask.
     */
    public static long removeFlags(long flags, long... flagsToRemove) {
        long mask = 0;
        for (long flag : flagsToRemove) {
            mask |= flag;
        }
        return flags & ~mask;
    }

    /**
     * Combines multiple player flags into a single bitmask.
     */
    public static long addFlag(PlayerFlag... flags) {
        long combined = 0;
        for (PlayerFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a player flag from a combined bitmask.
     */
    public static long removeFlag(long flags, PlayerFlag flag) {
        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a player flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, PlayerFlag flag) {
        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified player flags are set.
     */
    public static boolean areAllFlagsSet(long flags, PlayerFlag... requiredFlags) {
        for (PlayerFlag flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if any of the specified player flags are set.
     */
    public static boolean isAnyFlagSet(long flags, PlayerFlag... flagsToCheck) {
        for (PlayerFlag flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a player flag in a combined bitmask.
     */
    public static long toggleFlag(long flags, PlayerFlag flag) {
        return flags ^ flag.getBitmask();
    }

    /**
     * Combines multiple world flags into a single bitmask.
     */
    public static long addFlag(WorldFlag... flags) {
        long combined = 0;
        for (WorldFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a world flag from a combined bitmask.
     */
    public static long removeFlag(long flags, WorldFlag flag) {
        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a world flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, WorldFlag flag) {
        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified world flags are set.
     */
    public static boolean areAllFlagsSet(long flags, WorldFlag... requiredFlags) {
        for (WorldFlag flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if any of the specified world flags are set.
     */
    public static boolean isAnyFlagSet(long flags, WorldFlag... flagsToCheck) {
        for (WorldFlag flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a world flag in a combined bitmask.
     */
    public static long toggleFlag(long flags, WorldFlag flag) {
        return flags ^ flag.getBitmask();
    }

    /**
     * Combines multiple control flags into a single bitmask.
     */
    public static long addFlag(ControlFlag... flags) {
        long combined = 0;
        for (ControlFlag flag : flags) {
            combined |= flag.getBitmask();
        }
        return combined;
    }

    /**
     * Removes a control flag from a combined bitmask.
     */
    public static long removeFlag(long flags, ControlFlag flag) {
        return flags & ~flag.getBitmask();
    }

    /**
     * Checks if a control flag is set in a combined bitmask.
     */
    public static boolean isFlagSet(long flags, ControlFlag flag) {
        return (flags & flag.getBitmask()) != 0;
    }

    /**
     * Checks if all specified control flags are set.
     */
    public static boolean areAllFlagsSet(long flags, ControlFlag... requiredFlags) {
        for (ControlFlag flag : requiredFlags) {
            if (!isFlagSet(flags, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if any of the specified control flags are set.
     */
    public static boolean isAnyFlagSet(long flags, ControlFlag... flagsToCheck) {
        for (ControlFlag flag : flagsToCheck) {
            if (isFlagSet(flags, flag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a control flag in a combined bitmask.
     */
    public static long toggleFlag(long flags, ControlFlag flag) {
        return flags ^ flag.getBitmask();
    }

    /**
     * Converts an array of PlayerFlags to a combined bitmask.
     */
    public static long toBitmask(PlayerFlag... flags) {
        return addFlag(flags);
    }

    /**
     * Converts an array of WorldFlags to a combined bitmask.
     */
    public static long toBitmask(WorldFlag... flags) {
        return addFlag(flags);
    }

    /**
     * Converts an array of ControlFlags to a combined bitmask.
     */
    public static long toBitmask(ControlFlag... flags) {
        return addFlag(flags);
    }

    /**
     * Returns a list of PlayerFlag enums that are set in the given bitmask.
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