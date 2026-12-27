package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.land.LandRating;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs rate}) that opens the rating menu of a land.
 */
public final class RateLandSubCmd extends SubCommandBuilder {

    /* Creates the rate land subcommand. */
    public RateLandSubCmd() {
        super("rate");
        setLandPermission("homestead.actions.lands.rate");
        setUsages(List.of("/hs rate [land]"));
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
            Messages.send(player, "commands.rate.land_name_required");
            return true;
        }

        final String landName = args[0];

        final Land land = LandManager.findLand(landName);

        if (land == null) {
            Messages.send(player, "commands.rate.land_not_found", landName);
            return true;
        }

        new LandRating(player, land, player::closeInventory);

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(LandManager.getLandNames());
        }

        return suggestions;
    }
}
