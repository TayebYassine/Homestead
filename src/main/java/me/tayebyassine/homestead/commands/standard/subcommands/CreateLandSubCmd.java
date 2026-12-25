package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandCreateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.java.StringUtils;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.create.0");
            return true;
        }

        if (Limits.hasReachedLimit(player, null, Limits.LimitType.LANDS)) {
            Messages.send(player, "commands.create.3");
            return true;
        }

        String landName = args[0];

        if (!StringUtils.isValidLandName(landName)) {
            Messages.send(player, "commands.create.1");
            return true;
        }

        if (LandManager.isNameUsed(landName)) {
            Messages.send(player, "commands.create.2");
            return true;
        }

        Land land = LandManager.createLand(landName, player);

        LandCreateEvent createEvent = new LandCreateEvent(land, player);
        Homestead.callEvent(createEvent);
        if (createEvent.isCancelled()) {
            LandManager.deleteLand(land.getUniqueId());
            return true;
        }

        Messages.send(player, "commands.create.4", landName);

        TargetLandSession.newSession(player, land);

        return true;
    }
}



