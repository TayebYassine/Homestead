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

public final class Cooldown {
    private static final Homestead INSTANCE = Homestead.getInstance();
    private static final Map<UUID, CooldownData> COOLDOWNS = new ConcurrentHashMap<>();

    public static void startCooldown(Player player, Type type) {
        int cooldown = type.getCooldown();
        if (cooldown <= 1) return;

        startCooldownSync(player.getUniqueId(), addCooldown(player.getUniqueId(), type), cooldown);
    }

    private static CooldownData addCooldown(UUID id, Type type) {
        long endTime = System.currentTimeMillis() + (type.getCooldown() * 1000L);
        CooldownData data = new CooldownData(type, endTime);
        COOLDOWNS.put(id, data);
        return data;
    }

    public static void removePlayerCooldown(UUID id) {
        COOLDOWNS.remove(id);
    }

    public static boolean hasCooldown(Player player) {
        CooldownData data = COOLDOWNS.get(player.getUniqueId());

        if (data != null) {
            return !(data.type().ignoreOperators() && PlayerUtility.isOperator(player));
        }

        return false;
    }

    public static boolean hasCooldown(Player player, Type type) {
        CooldownData data = COOLDOWNS.get(player.getUniqueId());

        if (data != null) {
            int cooldown = type.getCooldown();
            if (data.type() == type && cooldown <= 1) return false;

            return data.type() == type && !(type.ignoreOperators() && PlayerUtility.isOperator(player));
        }

        return false;
    }

    public static long getRemainingTime(Player player) {
        CooldownData data = COOLDOWNS.get(player.getUniqueId());
        if (data == null) {
            return 0;
        }

        return Math.max(0, data.endTime() - System.currentTimeMillis());
    }

    private static void startCooldownSync(UUID id, CooldownData data, int duration) {
        if (duration <= 0) {
            return;
        }

        Homestead.getInstance().runSyncTaskLater(() -> {
            // A later cooldown ends with its own time.
            COOLDOWNS.remove(id, data);
        }, duration);
    }

    public static void sendCooldownMessage(Player player) {
        long remaining = getRemainingTime(player);

        Messages.send(player, "common.cooldown", Formatter.getDuration(remaining));
    }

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

        Type(String key) {
            this.key = key;
        }

        public boolean ignoreOperators() {
            return Resources.<RegionsFile>get(ResourceType.Regions).isCooldownIgnoreOperators(key);
        }

        public int getCooldown() {
            return Resources.<RegionsFile>get(ResourceType.Regions).getCooldownValue(key);
        }
    }

    private record CooldownData(Type type, long endTime) {
    }
}