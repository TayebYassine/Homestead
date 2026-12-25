package me.tayebyassine.homestead.api.events.economy;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when money is deposited into a land's bank.
 */
public class BankDepositEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final double amount;

    /* Creates the bank deposit event. */
    public BankDepositEvent(@NotNull Land land, double amount) {
        this.land = land;
        this.amount = amount;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the amount. */
    public double getAmount() {
        return amount;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
