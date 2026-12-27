package me.tayebyassine.homestead.listeners.protection;

import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Paper-only listener: whoever may not hurt an entity in a claim does not push it either.
 */
public final class EntityPushListener extends ProtectionHandler implements Listener {

    /**
     * @return {@code true} if the Paper {@code EntityPushedByEntityAttackEvent} is available on the server.
     */
    public static boolean isClassFound() {
        try {
            Class.forName("io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /* Handles the entity pushed event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityPushed(EntityPushedByEntityAttackEvent event) {
        final Entity pusher = event.getPushedBy();
        final Player player = pusher instanceof Player direct ? direct
                : pusher instanceof TNTPrimed tnt && tnt.getSource() instanceof Player owner ? owner : shooter(pusher);

        if (player != null && player != event.getEntity() && !mayHurt(player, event.getEntity())) {
            event.setCancelled(true);
        }
    }
}
