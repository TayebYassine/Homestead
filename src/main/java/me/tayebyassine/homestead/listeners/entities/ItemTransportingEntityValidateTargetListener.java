package me.tayebyassine.homestead.listeners.entities;

import io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent;
import me.tayebyassine.homestead.flags.WildernessFlags;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Paper-only listener that governs whether Copper Golems may pick up / move items across land
 * boundaries using the {@link me.tayebyassine.homestead.flags.WorldFlag#ENTITY_GRIEFING} flag.
 */
public final class ItemTransportingEntityValidateTargetListener implements Listener {

    /**
     * Returns {@code true} if the Paper {@code ItemTransportingEntityValidateTargetEvent} is available on
     * the server.
     *
     * @return {@code true} if the Paper {@code ItemTransportingEntityValidateTargetEvent} is available on the server.
     */
    public static boolean isClassFound() {
        try {
            Class.forName("io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /* Handles the item transport validate event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemTransportValidate(ItemTransportingEntityValidateTargetEvent event) {
        final Entity entity = event.getEntity();

        if (!(entity instanceof CopperGolem golem)) {
            return;
        }

        final Block targetBlock = event.getBlock();
        final Chunk targetChunk = targetBlock.getLocation().getChunk();

        final Land targetLand = ChunkManager.getLandOwnsTheChunk(targetChunk);

        final Long spawnLandId = CopperGolemTracker.getSpawnLandId(golem);

        if (targetLand != null) {
            final Long targetLandId = targetLand.getUniqueId();

            if (spawnLandId != null && spawnLandId.equals(targetLandId)) {
                return;
            }

            if (!targetLand.isWorldFlagSet(WorldFlag.ENTITY_GRIEFING.getBitmask())) {
                event.setAllowed(false);
            }
        } else {
            if (spawnLandId == null && !WildernessFlags.isWorldFlagAllowed(targetChunk.getWorld(), WorldFlag.ENTITY_GRIEFING.getBitmask())) {
                entity.remove();
            }
        }
    }
}
