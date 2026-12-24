package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.region.RegionInfoMenu;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs info}) that opens the info menu of a region, or of the region the sender is
 * standing in when none is specified.
 */
public final class RegionInfoSubCmd extends SubCommandBuilder {

    /* Creates the region info subcommand. */
    public RegionInfoSubCmd() {
        super("info");
        setRegionPermission();
        setUsage("/hs info (region)");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length > 0) {
            String regionName = args[0];

            Land region = RegionManager.findRegion(regionName);

            if (region == null) {
                Messages.send(player, "commands.info.0", regionName);
                return true;
            }

            new RegionInfoMenu(player, region, player::closeInventory);
        } else {
            Land region = ChunkManager.getRegionOwnsTheChunk(player.getLocation().getChunk());

            if (region == null) {
                Messages.send(player, "commands.info.1");
                return true;
            }

            new RegionInfoMenu(player, region, player::closeInventory);
        }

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
            suggestions.addAll(RegionManager.getRegionNames());
        }

        return suggestions;
    }
}



