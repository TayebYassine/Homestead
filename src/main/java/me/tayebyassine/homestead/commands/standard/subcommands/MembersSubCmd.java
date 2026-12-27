package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.member.TrustedPlayersMenu;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Sub-command ({@code /hs members}) that opens the member overview of the current land.
 */
public final class MembersSubCmd extends SubCommandBuilder {

    /* Creates the members subcommand. */
    public MembersSubCmd() {
        super("members");
        setLandPermission();
        setUsages(List.of("/hs members"));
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
            Messages.send(player, "commands.members.no_selected_land");
            return true;
        }

        new TrustedPlayersMenu(player, land);

        return true;
    }
}
