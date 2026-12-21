package me.tayebyassine.homestead.cooldown;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/* Manages per player cooldowns. */
public final class Cooldown {
    private static final Homestead INSTANCE = Homestead.getInstance();
    private static final Map<UUID, CooldownData> COOLDOWNS = new ConcurrentHashMap<>();

    /* Starts the cooldown. */
    public static void startCooldown(Player player, Type type) {
        int cooldown = type.getCooldown();
        if (cooldown <= 1) return;

        startCooldownSync(player.getUniqueId(), addCooldown(player.getUniqueId(), type), cooldown);
    }

    /* Adds the cooldown. */
    private static CooldownData addCooldown(UUID id, Type type) {
        long endTime = System.currentTimeMillis() + (type.getCooldown() * 1000L);
        CooldownData data = new CooldownData(type, endTime);
        COOLDOWNS.put(id, data);
        return data;
    }

    /* Removes the player cooldown. */
    public static void removePlayerCooldown(UUID id) {
        COOLDOWNS.remove(id);
    }

    /* Checks whether the player has a cooldown. */
    public static boolean hasCooldown(Player player) {
        CooldownData data = COOLDOWNS.get(player.getUniqueId());

        if (data != null) {
            return !(data.type().ignoreOperators() && PlayerUtility.isOperator(player));
        }

        return false;
    }

    /* Checks whether the player has a cooldown. */
    public static boolean hasCooldown(Player player, Type type) {
        CooldownData data = COOLDOWNS.get(player.getUniqueId());

        if (data != null) {
            int cooldown = type.getCooldown();
            if (data.type() == type && cooldown <= 1) return false;

            return data.type() == type && !(type.ignoreOperators() && PlayerUtility.isOperator(player));
        }

        return false;
    }

    /* Returns the remaining time. */
    public static long getRemainingTime(Player player) {
        CooldownData data = COOLDOWNS.get(player.getUniqueId());
        if (data == null) {
            return 0;
        }

        return Math.max(0, data.endTime() - System.currentTimeMillis());
    }

    /* Starts the cooldown sync. */
    private static void startCooldownSync(UUID id, CooldownData data, int duration) {
        if (duration <= 0) {
            return;
        }

        Homestead.getInstance().runSyncTaskLater(() -> {
            // A later cooldown ends with its own time.
            COOLDOWNS.remove(id, data);
        }, duration);
    }

    /* Sends the cooldown message. */
    public static void sendCooldownMessage(Player player) {
        long remaining = getRemainingTime(player);

        Messages.send(player, "common.cooldown", Formatter.getDuration(remaining));
    }

    /* Cooldown actions and their configuration keys. */
    public enum Type {
        FLAG_CHANGE_STATE("flag-change-state"),
        REGION_SPAWN_CHANGE("region-spawn-change"),
        REGION_RENAME_CHANGE("region-rename-change"),
        REGION_DESCRIPTION_CHANGE("region-description-change"),
        REGION_TRANSFER_OWNERSHIP("region-transfer-ownership"),
        REGION_DYNAMIC_MAP_SETTINGS_CHANGE("region-dynamic-map-settings-change"),
        REGION_CHUNK_CLAIM("region-chunk-claim"),
        REGION_CHUNK_UNCLAIM("region-chunk-unclaim"),
        REGION_TELEPORT("region-teleport"),
        SELECTION_TOOL("selection-tool"),
        WAR_FLAG_DISABLED("war-flag-disabled");

        private final String key;

        /* Creates a new Type instance. */
        Type(String key) {
            this.key = key;
        }

        /* Checks whether operators ignore this cooldown. */
        public boolean ignoreOperators() {
            return Resources.<RegionsFile>get(ResourceType.Regions).isCooldownIgnoreOperators(key);
        }

        /* Returns the cooldown. */
        public int getCooldown() {
            return Resources.<RegionsFile>get(ResourceType.Regions).getCooldownValue(key);
        }
    }

    /* Stores a player's active cooldown. */
    private record CooldownData(Type type, long endTime) {
    }
}