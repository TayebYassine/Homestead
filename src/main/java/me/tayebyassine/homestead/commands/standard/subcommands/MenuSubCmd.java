package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.land.AllLandsMenu;
import me.tayebyassine.homestead.gui.menus.land.SelectedLandMainMenu;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs menu}) that opens the land menu, or the land list when no land is
 * selected.
 */
public final class MenuSubCmd extends SubCommandBuilder {

    /* Creates the menu subcommand. */
    public MenuSubCmd() {
        super("menu");
        setLandPermission();
        setUsages(List.of("/hs menu"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            new AllLandsMenu(player);
        } else {
            new SelectedLandMainMenu(player, land);
        }

        return true;
    }
}
