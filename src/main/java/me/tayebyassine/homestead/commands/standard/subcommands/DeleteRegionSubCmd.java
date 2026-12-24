package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.region.RegionDeleteEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Sub-command ({@code /hs delete}) that deletes the current region after confirmation.
 */
public final class DeleteRegionSubCmd extends SubCommandBuilder {

    /* Creates the delete region subcommand. */
    public DeleteRegionSubCmd() {
        super("delete");
        setRegionPermission("homestead.actions.regions.delete");
        setUsage("/hs delete [confirm]");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.delete.0");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.delete.1");
            return true;
        }

        final UUID ownerId = region.getOwnerId();

        if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
            Messages.send(player, "commands.delete.2");
            return true;
        }

        if (!args[0].equalsIgnoreCase("confirm")) {
            Messages.send(player, "commands.delete.1");
            return true;
        }

        if (WarManager.isRegionInWar(region)) {
            Messages.send(player, "commands.delete.5");
            return true;
        }

        RegionDeleteEvent deleteEvent = new RegionDeleteEvent(region);
        Homestead.callEvent(deleteEvent);
        if (deleteEvent.isCancelled()) return true;

        final String regionName = region.getName();

        if (!RegionManager.payBankToOwner(region, ownerId)) {
            Messages.send(player, "commands.delete.4");
            return true;
        }

        RegionManager.deleteRegion(region.getUniqueId());

        Messages.send(player, "commands.delete.3", regionName);

        TargetRegionSession.randomizeRegion(player);

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.add("confirm");
        }

        return suggestions;
    }
}



