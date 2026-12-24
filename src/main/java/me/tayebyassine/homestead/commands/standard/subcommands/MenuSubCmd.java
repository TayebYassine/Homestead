package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.region.AllRegionsMenu;
import me.tayebyassine.homestead.gui.menus.region.SelectedRegionMainMenu;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs menu}) that opens the region menu, or the region list when no region is
 * selected.
 */
public final class MenuSubCmd extends SubCommandBuilder {

    /* Creates the menu subcommand. */
    public MenuSubCmd() {
        super("menu");
        setRegionPermission();
        setUsage("/hs menu");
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
            new AllRegionsMenu(player);
        } else {
            new SelectedRegionMainMenu(player, region);
        }

        return true;
    }
}



