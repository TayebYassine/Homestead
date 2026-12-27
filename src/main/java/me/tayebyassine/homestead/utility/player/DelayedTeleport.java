package me.tayebyassine.homestead.utility.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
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
        final UUID playerId = player.getUniqueId();

        if (tasks.containsKey(playerId)) {
            cancelTeleport(playerId);
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_TELEPORT)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        final boolean delayedTeleportEnabled = Resources.<LandsFile>get(ResourceType.Lands).isDelayedTeleportEnabled();

        if (!delayedTeleportEnabled) {
            teleportPlayer(player, location);
            return;
        }

        final boolean ignoreOperators = Resources.<LandsFile>get(ResourceType.Lands).isDelayedTeleportIgnoreOperators();

        if (ignoreOperators && PlayerPermissions.isOperator(player)) {
            teleportPlayer(player, location);
            return;
        }

        Messages.send(player, "common.teleport_started");

        final int delay = Resources.<LandsFile>get(ResourceType.Lands).getDelayedTeleportDelay();

        initialLocations.put(playerId, player.getLocation().clone());

        final boolean bossBarEnabled = Resources.<LandsFile>get(ResourceType.Lands).isDelayedTeleportBossBarEnabled();
        if (bossBarEnabled && delay > 0) {
            setupBossBar(player, delay);
        }

        final TaskHandle task = Homestead.getInstance().runPlayerTaskLater(player, () -> {
            tasks.remove(playerId);
            initialLocations.remove(playerId);
            removeBossBar(playerId);

            final double price = Resources.<LandsFile>get(ResourceType.Lands).getDelayedTeleportPrice();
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
        final TaskHandle task = tasks.remove(playerId);

        if (task != null) {
            task.cancel();
        }

        initialLocations.remove(playerId);
        removeBossBar(playerId);
    }

    /* Removes the countdown boss bar. */
    private static void removeBossBar(UUID playerId) {
        final TaskHandle countdownTask = bossBarTaskHandles.remove(playerId);
        if (countdownTask != null) {
            countdownTask.cancel();
        }

        final BossBar bossBar = activeBossBars.remove(playerId);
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
        final UUID playerId = player.getUniqueId();
        final LandsFile config = Resources.get(ResourceType.Lands);

        final String titleTemplate = config.getString("delayed-teleport.boss-bar.title", "&cTeleporting in &e{seconds}s");
        final String colorName = config.getString("delayed-teleport.boss-bar.color", "RED");
        final String styleName = config.getString("delayed-teleport.boss-bar.style", "SEGMENTED_10");
        final String countdownMode = config.getString("delayed-teleport.boss-bar.countdown-mode", "DEPLETE");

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

        final String title = ColorTranslator.translate(titleTemplate.replace("{seconds}", String.valueOf(totalSeconds)));

        final BossBar bossBar = Bukkit.createBossBar(title, color, style);
        bossBar.setProgress(1.0);
        bossBar.addPlayer(player);
        activeBossBars.put(playerId, bossBar);

        final AtomicInteger ticksElapsed = new AtomicInteger(0);
        final int totalTicks = totalSeconds * 20;

        final TaskHandle countdownTask = Homestead.getInstance().runPlayerTaskTimer(player, () -> {
            final int elapsed = ticksElapsed.incrementAndGet();

            if (elapsed >= totalTicks) {
                final TaskHandle handle = bossBarTaskHandles.remove(playerId);
                if (handle != null) handle.cancel();
                return;
            }

            final int remainingSeconds = (int) Math.ceil((totalTicks - elapsed) / 20.0);

            final String updatedTitle = ColorTranslator.translate(titleTemplate.replace("{seconds}", String.valueOf(remainingSeconds)));
            bossBar.setTitle(updatedTitle);

            double progress = (double) (totalTicks - elapsed) / totalTicks;
            if (countdownMode.equalsIgnoreCase("FILL")) {
                progress = 1.0 - progress;
            }
            bossBar.setProgress(Math.clamp(progress, 0.0, 1.0));
        }, 1L, 1L);

        bossBarTaskHandles.put(playerId, countdownTask);
    }

    /* Teleports the player to the target. */
    private void teleportPlayer(Player player, Location location) {
        final UUID playerId = player.getUniqueId();
        removeBossBar(playerId);

        if (location == null) {
            Messages.send(player, "common.teleport_error_null");
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_TELEPORT);

        PlayerTeleport.teleportPlayer(player, location);

        PlayerSound.play(player, PlayerSound.PredefinedSound.TELEPORT);

        Messages.send(player, "common.teleport_success", Formatter.getLocation(location));
    }
}