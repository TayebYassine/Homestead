package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LevelsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.reward.LevelRewards;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Awards land XP when the land owner kills a rewarded entity inside their own claimed chunks
 * (or an Ender Dragon anywhere), subject to a configurable cooldown.
 */
public final class EntityDeathListener implements Listener {
    /**
     * Every entry leaves with its time, not with its player: joining again must not end a cooldown.
     */
    private static final Set<UUID> COOLDOWN = ConcurrentHashMap.newKeySet();

    /* Returns the display name of the entity. */
    private static String getBeautifulName(Entity entity) {
        final String rawName = entity.getType().name();
        final String[] words = rawName.split("_");
        final StringBuilder nameBuilder = new StringBuilder();

        for (String word : words) {
            nameBuilder.append(word.substring(0, 1).toUpperCase())
                    .append(word.substring(1).toLowerCase())
                    .append(" ");
        }

        return nameBuilder.toString().trim();
    }

    /* Handles the entity death event. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        final boolean levelsEnabled = Resources.<LevelsFile>get(ResourceType.Levels).isEnabled();

        if (!levelsEnabled) {
            return;
        }

        final LivingEntity entity = event.getEntity();
        final Location location = entity.getLocation();
        final Chunk chunk = location.getChunk();
        final EntityType type = entity.getType();
        final Player killer = entity.getKiller();

        if (entity instanceof Player || killer == null || COOLDOWN.contains(killer.getUniqueId())) {
            return;
        }

        if (!LevelRewards.hasEntityKillReward(type)) {
            return;
        }

        final int[] xpRange = LevelRewards.getEntityKillReward(type);

        if (xpRange == null) {
            return;
        }

        final Land land = SelectedLandSession.get(killer);

        if (land == null || !land.isOwner(killer)) {
            return;
        }

        if (!(entity instanceof EnderDragon) && !ChunkManager.isChunkClaimedByLand(land, chunk)) {
            return;
        }

        if (Database.refusesChanges(killer)) {
            return;
        }

        final long amount = LevelManager.addRandomXp(land.getUniqueId(), xpRange[0], xpRange[1]);

        Messages.send(killer, "common.level_entity_kill", new Placeholder()
                .add("{land}", land.getName())
                .add("{entity}", getBeautifulName(entity))
                .add("{xp}", NumberUtility.convertToBalance(amount))
        );

        killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);

        final int timeout = Resources.<LevelsFile>get(ResourceType.Levels).getTimeout();

        if (timeout > 0) {
            COOLDOWN.add(killer.getUniqueId());

            Homestead.getInstance().runAsyncTaskLater(() -> {
                COOLDOWN.remove(killer.getUniqueId());
            }, timeout);
        }
    }
}
