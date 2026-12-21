package me.tayebyassine.homestead.util.minecraft.players;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.threads.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/* Teleports a player after a delay. */
public final class DelayedTeleport {
    public static final Map<UUID, TaskHandle> tasks = new ConcurrentHashMap<>();
    public static final Map<UUID, Location> initialLocations = new ConcurrentHashMap<>();
    public static final Map<UUID, BossBar> activeBossBars = new ConcurrentHashMap<>();
    public static final Map<UUID, TaskHandle> bossBarTaskHandles = new ConcurrentHashMap<>();

    /* Creates a new DelayedTeleport instance. */
    public DelayedTeleport(Player player, Location location) {
        UUID playerId = player.getUniqueId();

        if (tasks.containsKey(playerId)) {
            cancelTeleport(playerId);
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.REGION_TELEPORT)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        boolean delayedTeleportEnabled = Resources.<RegionsFile>get(ResourceType.Regions).isDelayedTeleportEnabled();

        if (!delayedTeleportEnabled) {
            teleportPlayer(player, location);
            return;
        }

        boolean ignoreOperators = Resources.<RegionsFile>get(ResourceType.Regions).isDelayedTeleportIgnoreOperators();

        if (ignoreOperators && PlayerUtility.isOperator(player)) {
            teleportPlayer(player, location);
            return;
        }

        Messages.send(player, "common.teleport_started");

        int delay = Resources.<RegionsFile>get(ResourceType.Regions).getDelayedTeleportDelay();

        initialLocations.put(playerId, player.getLocation().clone());

        boolean bossBarEnabled = Resources.<RegionsFile>get(ResourceType.Regions).isDelayedTeleportBossBarEnabled();
        if (bossBarEnabled && delay > 0) {
            setupBossBar(player, delay);
        }

        TaskHandle task = Homestead.getInstance().runPlayerTaskLater(player, () -> {
            tasks.remove(playerId);
            initialLocations.remove(playerId);
            removeBossBar(playerId);

            double price = Resources.<RegionsFile>get(ResourceType.Regions).getDelayedTeleportPrice();
            if (price > 0 && (PlayerBank.get(player) < price || !PlayerBank.withdraw(player, price))) {
                Messages.send(player, "common.teleport_error_cannot_pay", Formatter.getBalance(price));
                return;
            }

            teleportPlayer(player, location);
        }, delay);

        tasks.put(playerId, task);
    }

    /* Cancels the teleport. */
    public static void cancelTeleport(UUID playerId) {
        TaskHandle task = tasks.remove(playerId);

        if (task != null) {
            task.cancel();
        }

        initialLocations.remove(playerId);
        removeBossBar(playerId);
    }

    /* Removes the countdown boss bar. */
    private static void removeBossBar(UUID playerId) {
        TaskHandle countdownTask = bossBarTaskHandles.remove(playerId);
        if (countdownTask != null) {
            countdownTask.cancel();
        }

        BossBar bossBar = activeBossBars.remove(playerId);
        if (bossBar != null) {
            bossBar.removeAll();
        }
    }

    /* Removes the teleport state of the player. */
    public static void cleanup() {
        for (UUID playerId : activeBossBars.keySet()) {
            removeBossBar(playerId);
        }
        tasks.clear();
        initialLocations.clear();
    }

    /* Creates the countdown boss bar. */
    private void setupBossBar(Player player, int totalSeconds) {
        UUID playerId = player.getUniqueId();
        RegionsFile config = Resources.get(ResourceType.Regions);

        String titleTemplate = config.getString("delayed-teleport.boss-bar.title", "&cTeleporting in &e{seconds}s");
        String colorName = config.getString("delayed-teleport.boss-bar.color", "RED");
        String styleName = config.getString("delayed-teleport.boss-bar.style", "SEGMENTED_10");
        String countdownMode = config.getString("delayed-teleport.boss-bar.countdown-mode", "DEPLETE");

        BarColor color;
        try {
            color = BarColor.valueOf(colorName.toUpperCase());
        } catch (IllegalArgumentException e) {
            color = BarColor.RED;
        }

        BarStyle style;
        try {
            style = BarStyle.valueOf(styleName.toUpperCase());
        } catch (IllegalArgumentException e) {
            style = BarStyle.SEGMENTED_10;
        }

        String title = ColorTranslator.translate(titleTemplate.replace("{seconds}", String.valueOf(totalSeconds)));

        BossBar bossBar = Bukkit.createBossBar(title, color, style);
        bossBar.setProgress(1.0);
        bossBar.addPlayer(player);
        activeBossBars.put(playerId, bossBar);

        AtomicInteger ticksElapsed = new AtomicInteger(0);
        int totalTicks = totalSeconds * 20;

        TaskHandle countdownTask = Homestead.getInstance().runPlayerTaskTimer(player, () -> {
            int elapsed = ticksElapsed.incrementAndGet();

            if (elapsed >= totalTicks) {
                TaskHandle handle = bossBarTaskHandles.remove(playerId);
                if (handle != null) handle.cancel();
                return;
            }

            int remainingSeconds = (int) Math.ceil((totalTicks - elapsed) / 20.0);

            String updatedTitle = ColorTranslator.translate(titleTemplate.replace("{seconds}", String.valueOf(remainingSeconds)));
            bossBar.setTitle(updatedTitle);

            double progress = (double) (totalTicks - elapsed) / totalTicks;
            if (countdownMode.equalsIgnoreCase("FILL")) {
                progress = 1.0 - progress;
            }
            bossBar.setProgress(Math.max(0.0, Math.min(1.0, progress)));
        }, 1L, 1L);

        bossBarTaskHandles.put(playerId, countdownTask);
    }

    /* Teleports the player to the target. */
    private void teleportPlayer(Player player, Location location) {
        UUID playerId = player.getUniqueId();
        removeBossBar(playerId);

        if (location == null) {
            Messages.send(player, "common.teleport_error_null");
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.REGION_TELEPORT);

        PlayerUtility.teleportPlayer(player, location);

        PlayerSound.play(player, PlayerSound.PredefinedSound.TELEPORT);

        Messages.send(player, "common.teleport_success", Formatter.getLocation(location));
    }
}