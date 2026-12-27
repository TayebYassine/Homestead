package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.gui.menus.land.LandInfoMenu;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs info}) that opens the info menu of a land, or of the land the sender is
 * standing in when none is specified.
 */
public final class LandInfoSubCmd extends SubCommandBuilder {

    /* Creates the land info subcommand. */
    public LandInfoSubCmd() {
        super("info");
        setLandPermission();
        setUsages(List.of("/hs info (land)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length > 0) {
            final String landName = args[0];

            final Land land = LandManager.findLand(landName);

            if (land == null) {
                Messages.send(player, "commands.info.land_not_found", landName);
                return true;
            }

            new LandInfoMenu(player, land, player::closeInventory);
        } else {
            Land land = ChunkManager.getLandOwnsTheChunk(player.getLocation().getChunk());

            if (land == null) {
                final Area area = AreaManager.findAreaAt(player.getLocation());

                if (area != null) {
                    land = area.getLand();
                }
            }

            if (land == null) {
                Messages.send(player, "commands.info.wilderness");
                return true;
            }

            new LandInfoMenu(player, land, player::closeInventory);
        }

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
