package me.tayebyassine.homestead.flags;

import org.jetbrains.annotations.NotNull;
import java.util.*;
import org.jetbrains.annotations.Nullable;

/**
 * Enum representing control flags for land management permissions.
 */
public enum ControlFlag {
    /**
     * Allows trusting players to the land.
     */
    TRUST_PLAYERS(1L, "trust-players"),

    /**
     * Allows untrusting players in the land.
     */
    UNTRUST_PLAYERS(1L << 1, "untrust-players"),

    /**
     * Allows banning players from the land.
     */
    BAN_PLAYERS(1L << 2, "ban-players"),

    /**
     * Allows unbanning previously banned players.
     */
    UNBAN_PLAYERS(1L << 3, "unban-players"),

    /**
     * Allows claiming new chunks for the land.
     */
    CLAIM_CHUNKS(1L << 4, "claim-chunks"),

    /**
     * Allows unclaiming chunks from the land.
     */
    UNCLAIM_CHUNKS(1L << 5, "unclaim-chunks"),

    /**
     * Allows depositing money into the land bank.
     */
    DEPOSIT_MONEY(1L << 6, "deposit-money"),

    /**
     * Allows withdrawing money from the land bank.
     */
    WITHDRAW_MONEY(1L << 7, "withdraw-money"),

    /**
     * Allows setting global flags that affect all lands.
     */
    SET_GLOBAL_FLAGS(1L << 8, "set-global-flags"),

    /**
     * Allows setting world-specific flags for the land.
     */
    SET_WORLD_FLAGS(1L << 9, "set-world-flags"),

    /**
     * Allows setting member-specific flags (player flags) for land members.
     */
    SET_MEMBER_FLAGS(1L << 10, "set-member-flags"),

    /**
     * Allows setting the land's spawn point.
     */
    SET_SPAWN(1L << 11, "set-spawn"),

    /**
     * Allows creating and managing subsetareas within the land.
     */
    MANAGE_SUBSETAREAS(1L << 12, "manage-subsetareas"),

    /**
     * Allows renaming the land.
     */
    RENAME_LAND(1L << 13, "rename-land"),

    /**
     * Allows setting the land's description.
     */
    SET_DESCRIPTION(1L << 14, "set-description"),

    /**
     * Allows managing land logs (viewing, clearing).
     */
    MANAGE_LOGS(1L << 15, "manage-logs"),

    /**
     * Allows kicking players from the land.
     */
    KICK_PLAYERS(1L << 16, "kick-players"),

    /**
     * Allows setting the land's weather and time.
     */
    SET_WEATHER_AND_TIME(1L << 17, "set-weather-and-time");

    private static final Map<String, ControlFlag> BY_NAME = new LinkedHashMap<>();

    static {
        for (ControlFlag flag : values()) {
            BY_NAME.put(flag.name.toLowerCase(), flag);
        }
    }

    private final long bitmask;
    private final String name;

    /* Creates a new ControlFlag instance. */
    ControlFlag(long bitmask, String name) {
        this.bitmask = bitmask;
        this.name = name;
    }

    /**
     * Returns a sorted list of all control flag config names.
     *
     * @return Sorted list of all control flag config names.
     */
    public static List<String> getFlags() {
        final List<String> flags = new ArrayList<>(BY_NAME.keySet());
        Collections.sort(flags);
        return flags;
    }

    /**
     * Parses a flag name and returns its bitmask value.
     *
     * @param name Name to use.
     * @return Bitmask value of the flag.
     */
    public static long parse(@NotNull String name) {
        final ControlFlag flag = BY_NAME.get(name.toLowerCase());
        return flag != null ? flag.bitmask : 0;
    }

    /**
     * Returns whether the flag exist.
     * @param flag The flag.
     * @return Whether the flag exist.
     */
    public static boolean hasFlag(String flag) {
        return getFlags().contains(flag);
    }

    /**
     * Returns the config name of a flag given its bitmask value.
     *
     * @param flag Flag bitmask.
     * @return Config name of a flag given its bitmask value.
     */
    @Nullable
    public static String from(long flag) {
        for (ControlFlag f : values()) {
            if (f.bitmask == flag) return f.name;
        }
        return null;
    }

    /**
     * Returns a list of flag names that are set (enabled) in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of flag names that are set (enabled) in the given bitmask.
     */
    public static List<String> getSet(long flags) {
        final List<String> enabled = new ArrayList<>();
        for (ControlFlag f : values()) {
            if (FlagCalculator.isFlagSet(flags, f.bitmask)) {
                enabled.add(f.name);
            }
        }
        return enabled;
    }

    /**
     * Returns a list of flag names that are not set (disabled) in the given bitmask.
     *
     * @param flags Combined flag bitmask.
     * @return List of flag names that are not set (disabled) in the given bitmask.
     */
    public static List<String> getUnset(long flags) {
        final List<String> disabled = new ArrayList<>();
        for (ControlFlag f : values()) {
            if (!FlagCalculator.isFlagSet(flags, f.bitmask)) {
                disabled.add(f.name);
            }
        }
        return disabled;
    }

    /**
     * Returns the bitmask value of this flag.
     *
     * @return Bitmask value of this flag.
     */
    public long getBitmask() {
        return bitmask;
    }

    /**
     * Returns the configuration name of this flag (lowercase with hyphens).
     *
     * @return Configuration name of this flag (lowercase with hyphens).
     */
    public String getName() {
        return name;
    }
}