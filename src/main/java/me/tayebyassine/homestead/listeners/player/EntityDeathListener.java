package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LevelsFile;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.NumberUtils;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.rewards.LevelRewards;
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
 * Awards region XP when the region owner kills a rewarded entity inside their own claimed chunks
 * (or an Ender Dragon anywhere), subject to a configurable cooldown.
 */
public final class EntityDeathListener implements Listener {
    /**
     * Every entry leaves with its time, not with its player: joining again must not end a cooldown.
     */
    private static final Set<UUID> COOLDOWN = ConcurrentHashMap.newKeySet();

    /* Returns the display name of the entity. */
    private static String getBeautifulName(Entity entity) {
        String rawName = entity.getType().name();
        String[] words = rawName.split("_");
        StringBuilder nameBuilder = new StringBuilder();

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
        boolean levelsEnabled = Resources.<LevelsFile>get(ResourceType.Levels).isEnabled();

        if (!levelsEnabled) {
            return;
        }

        LivingEntity entity = event.getEntity();
        Location location = entity.getLocation();
        Chunk chunk = location.getChunk();
        EntityType type = entity.getType();
        Player killer = entity.getKiller();

        if (entity instanceof Player || killer == null || COOLDOWN.contains(killer.getUniqueId())) {
            return;
        }

        if (!LevelRewards.hasEntityKillReward(type)) {
            return;
        }

        int[] xpRange = LevelRewards.getEntityKillReward(type);

        if (xpRange == null) {
            return;
        }

        Land region = TargetRegionSession.getLand(killer);

        if (region == null || !region.isOwner(killer)) {
            return;
        }

        if (!(entity instanceof EnderDragon) && !ChunkManager.isChunkClaimedByRegion(region, chunk)) {
            return;
        }

        if (Database.refusesChanges(killer)) {
            return;
        }

        long amount = LevelManager.addRandomXp(region.getUniqueId(), xpRange[0], xpRange[1]);

        Messages.send(killer, "common.level_entity_kill", new Placeholder()
                .add("{region}", region.getName())
                .add("{entity}", getBeautifulName(entity))
                .add("{xp}", NumberUtils.convertToBalance(amount))
        );

        killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);

        int timeout = Resources.<LevelsFile>get(ResourceType.Levels).getTimeout();

        if (timeout > 0) {
            COOLDOWN.add(killer.getUniqueId());

            Homestead.getInstance().runAsyncTaskLater(() -> {
                COOLDOWN.remove(killer.getUniqueId());
            }, timeout);
        }
    }
}
