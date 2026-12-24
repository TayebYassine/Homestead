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
    private final Land killerRegion;
    private final Land victimRegion;
    private final OfflinePlayer killer;
    private final OfflinePlayer victim;

    /* Creates the war kill event. */
    public WarKillEvent(@NotNull War war, @NotNull Land killerRegion, @NotNull Land victimRegion,
                        @NotNull OfflinePlayer killer, @NotNull OfflinePlayer victim) {
                            if (war == null) {
                                throw new IllegalArgumentException("Parameter 'war' must not be null.");
                            }

                            if (killerRegion == null) {
                                throw new IllegalArgumentException("Parameter 'killerRegion' must not be null.");
                            }

                            if (victimRegion == null) {
                                throw new IllegalArgumentException("Parameter 'victimRegion' must not be null.");
                            }

                            if (killer == null) {
                                throw new IllegalArgumentException("Parameter 'killer' must not be null.");
                            }

                            if (victim == null) {
                                throw new IllegalArgumentException("Parameter 'victim' must not be null.");
                            }

        this.war = war;
        this.killerRegion = killerRegion;
        this.victimRegion = victimRegion;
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

    /* Returns the killer region. */
    public @NotNull Land getKillerRegion() {
        return killerRegion;
    }

    /* Returns the victim region. */
    public @NotNull Land getVictimRegion() {
        return victimRegion;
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
