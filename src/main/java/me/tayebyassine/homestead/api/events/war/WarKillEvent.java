package me.tayebyassine.homestead.api.events.war;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.War;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a player kill is counted toward an ownership war.
 */
public class WarKillEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final War war;
    private final Land killerLand;
    private final Land victimLand;
    private final OfflinePlayer killer;
    private final OfflinePlayer victim;

    /* Creates the war kill event. */
    public WarKillEvent(@NotNull War war, @NotNull Land killerLand, @NotNull Land victimLand,
                        @NotNull OfflinePlayer killer, @NotNull OfflinePlayer victim) {
        this.war = war;
        this.killerLand = killerLand;
        this.victimLand = victimLand;
        this.killer = killer;
        this.victim = victim;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the war. */
    public @NotNull War getWar() {
        return war;
    }

    /* Returns the killer land. */
    public @NotNull Land getKillerLand() {
        return killerLand;
    }

    /* Returns the victim land. */
    public @NotNull Land getVictimLand() {
        return victimLand;
    }

    /* Returns the killer. */
    public @NotNull OfflinePlayer getKiller() {
        return killer;
    }

    /* Returns the victim. */
    public @NotNull OfflinePlayer getVictim() {
        return victim;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
