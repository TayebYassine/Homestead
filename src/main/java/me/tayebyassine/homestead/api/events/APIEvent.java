package me.tayebyassine.homestead.api.events;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/* Base class for API events. */
public class APIEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    /* Returns the event handlers. */
    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }
}
