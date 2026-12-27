package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.member.BannedPlayersMenu;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs banlist}) that shows the banned players of the current land, optionally as
 * a GUI ({@code /hs banlist gui}).
 */
public final class BanlistSubCmd extends SubCommandBuilder {

    /* Creates the banlist subcommand. */
    public BanlistSubCmd() {
        super("banlist");
        setLandPermission();
        setUsages(List.of("/hs banlist (gui)"));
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
            Messages.send(player, "commands.banlist.no_selected_land");
            return true;
        }

        if (args.length == 1 && args[0].equals("gui")) {
            new BannedPlayersMenu(player, land);
            return true;
        }

        Messages.send(player, "commands.banlist.banlist_summary", land.getName(), BanManager.getBanCount(land));

        return true;
    }
}
