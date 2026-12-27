package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandCreateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Sub-command ({@code /hs create}) that creates a new land owned by the player.
 */
public final class CreateLandSubCmd extends SubCommandBuilder {

    /* Creates the create land subcommand. */
    public CreateLandSubCmd() {
        super("create");
        setLandPermission("homestead.actions.lands.create");
        setUsages(List.of("/hs create [name]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.create.missing_arguments", getUsage(0));
            return true;
        }

        final String name = args[0];

        if (!LandManager.isValidLandName(name)) {
            Messages.send(player, "commands.create.invalid_land_name");
            return true;
        }

        if (LandManager.isNameUsed(name)) {
            Messages.send(player, "commands.create.land_name_not_unique");
            return true;
        }

        if (Limits.hasReachedLimit(player, Limits.LimitType.LANDS)) {
            Messages.send(player, "commands.create.land_limit_reached");
            return true;
        }

        final Land land = LandManager.createLand(name, player);

        final LandCreateEvent createEvent = new LandCreateEvent(land, player);
        Homestead.callEvent(createEvent);

        if (createEvent.isCancelled()) {
            LandManager.deleteLand(land.getUniqueId());
            return true;
        }

        SelectedLandSession.set(player, land);

        Messages.send(player, "commands.create.land_created", name);

        return true;
    }
}
