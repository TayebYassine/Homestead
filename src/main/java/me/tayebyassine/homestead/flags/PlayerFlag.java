package me.tayebyassine.homestead.flags;

import org.jetbrains.annotations.NotNull;
import java.util.*;
import org.jetbrains.annotations.Nullable;

/**
 * Enum representing player flags that control individual player permissions within a land.
 */
public enum PlayerFlag {
    /**
     * Allows breaking blocks in the land.
     */
    BREAK_BLOCKS(1L, "break-blocks"),

    /**
     * Allows placing blocks in the land.
     */
    PLACE_BLOCKS(1L << 1, "place-blocks"),

    /**
     * Allows opening and accessing containers (chests, furnaces, barrels, etc.).
     */
    CONTAINERS(1L << 2, "containers"),

    /**
     * Allows opening and closing wooden doors.
     */
    DOORS(1L << 3, "doors"),

    /**
     * Allows opening and closing trapdoors.
     */
    TRAP_DOORS(1L << 4, "trap-doors"),

    /**
     * Allows opening and closing fence gates.
     */
    FENCE_GATES(1L << 5, "fence-gates"),

    /**
     * Allows using anvils for repairing and renaming items.
     */
    USE_ANVIL(1L << 6, "use-anvil"),

    /**
     * Allows interacting with redstone components, excluding buttons, levers, and pressure plates.
     */
    REDSTONE(1L << 7, "redstone"),

    /**
     * Allows using levers.
     */
    LEVERS(1L << 8, "levers"),

    /**
     * Allows pressing buttons.
     */
    BUTTONS(1L << 9, "buttons"),

    /**
     * Allows activating pressure plates.
     */
    PRESSURE_PLATES(1L << 10, "pressure-plates"),

    /**
     * Allows ringing bells.
     */
    USE_BELLS(1L << 11, "use-bells"),

    /**
     * Allows triggering tripwire hooks.
     */
    TRIGGER_TRIPWIRE(1L << 12, "trigger-tripwire"),

    /**
     * Allows Frost Walker enchantment to create ice on water.
     */
    FROST_WALKER(1L << 13, "frost-walker"),

    /**
     * Allows harvesting fully grown crops.
     */
    HARVEST_CROPS(1L << 14, "harvest-crops"),

    /**
     * Prevents trampling farmland when walking/jumping on it.
     */
    BLOCK_TRAMPLING(1L << 15, "block-trampling"),

    /**
     * Allows general interaction with blocks.
     */
    GENERAL_INTERACTION(1L << 16, "general-interaction"),

    /**
     * Allows interacting with armor stands.
     */
    ARMOR_STANDS(1L << 17, "armor-stands"),

    /**
     * Allows interacting with entities.
     */
    INTERACT_ENTITIES(1L << 18, "interact-entities"),

    /**
     * Allows interacting with item frames and glow item frames.
     */
    ITEM_FRAME_INTERACTION(1L << 19, "item-frame-interaction"),

    /**
     * Allows damaging passive entities (animals, villagers).
     */
    DAMAGE_PASSIVE_ENTITIES(1L << 20, "damage-passive-entities"),

    /**
     * Allows damaging hostile entities (mobs, monsters).
     */
    DAMAGE_HOSTILE_ENTITIES(1L << 21, "damage-hostile-entities"),

    /**
     * Allows trading with villagers.
     */
    TRADE_VILLAGERS(1L << 22, "trade-villagers"),

    /**
     * Allows igniting blocks.
     */
    IGNITE(1L << 23, "ignite"),

    /**
     * Allows entering and controlling vehicles (boats, minecarts, horses).
     */
    VEHICLES(1L << 24, "vehicles"),

    /**
     * Allows teleporting to the land's spawn point.
     */
    TELEPORT_SPAWN(1L << 25, "teleport-spawn"),

    /**
     * Allows passing through land borders without permission checks.
     */
    PASSTHROUGH(1L << 26, "passthrough"),

    /**
     * Allows PvP combat with other players in the land.
     */
    PVP(1L << 27, "pvp"),

    /**
     * Allows taking fall damage in the land.
     */
    TAKE_FALL_DAMAGE(1L << 28, "take-fall-damage"),

    /**
     * Allows teleporting in the land.
     */
    TELEPORT(1L << 29, "teleport"),

    /**
     * Allows throwing splash/lingering potions in the land.
     */
    THROW_POTIONS(1L << 30, "throw-potions"),

    /**
     * Allows picking up items from the ground in the land.
     */
    PICKUP_ITEMS(1L << 31, "pickup-items"),

    /**
     * Allows sleeping in beds in the land.
     */
    SLEEP(1L << 32, "sleep"),

    /**
     * Allows triggering raid events in the land.
     */
    TRIGGER_RAID(1L << 33, "trigger-raid"),

    /**
     * Allows using elytra for gliding in the land.
     */
    ELYTRA(1L << 34, "elytra"),

    /**
     * Allows spawning entities in the land.
     */
    SPAWN_ENTITIES(1L << 35, "spawn-entities"),

    /**
     * Allows punching sulfur cubes (custom gameplay mechanic).
     *
     * @deprecated Due to heavy main-thread CPU overhead from constant raycasting and high
     * vulnerability to client-side bypasses. Use {@link PlayerFlag#INTERACT_ENTITIES} instead.
     */
    @Deprecated
    PUNCH_SULFUR_CUBES(1L << 36, "punch-sulfur-cubes"),

    /**
     * Allows throwing eggs.
     */
    THROW_EGGS(1L << 37, "throw-eggs");

    private static final Map<String, PlayerFlag> BY_NAME = new HashMap<>();

    static {
        for (PlayerFlag flag : values()) {
            if (flag == PUNCH_SULFUR_CUBES) continue;

            BY_NAME.put(flag.name.toLowerCase(), flag);
        }
    }

    private final long bitmask;
    private final String name;

    /* Creates a new PlayerFlag instance. */
    PlayerFlag(long bitmask, String name) {
        this.bitmask = bitmask;
        this.name = name;
    }

    /**
     * Returns a sorted list of all player flag config names.
     *
     * @return Sorted list of all player flag config names.
     */
    public static List<String> getFlags() {
        final List<String> flags = new ArrayList<>(BY_NAME.keySet());
        Collections.sort(flags);
        return flags;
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
     * Parses a flag name and returns its bitmask value.
     *
     * @param name Name to use.
     * @return Bitmask value of the flag.
     */
    public static long parse(@NotNull String name) {
        final PlayerFlag flag = BY_NAME.get(name.toLowerCase());
        return flag != null ? flag.bitmask : 0;
    }

    /**
     * Returns the config name of a flag given its bitmask value.
     *
     * @param flag Flag bitmask.
     * @return Config name of a flag given its bitmask value.
     */
    @Nullable
    public static String from(long flag) {
        for (PlayerFlag f : values()) {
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
        for (PlayerFlag f : values()) {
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
        for (PlayerFlag f : values()) {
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