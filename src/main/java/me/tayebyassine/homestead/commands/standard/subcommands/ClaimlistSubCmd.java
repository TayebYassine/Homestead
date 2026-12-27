package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.land.ClaimedAreasMenu;
import me.tayebyassine.homestead.gui.menus.land.ClaimedChunksMenu;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs claimlist}) that shows the claimed chunk count of the current land,
 * optionally as a GUI ({@code /hs claimlist gui}).
 */
public final class ClaimlistSubCmd extends SubCommandBuilder {

    /* Creates the claimlist subcommand. */
    public ClaimlistSubCmd() {
        super("claimlist");
        setLandPermission();
        setUsages(List.of("/hs claimlist (gui)"));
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
            Messages.send(player, "commands.claimlist.no_selected_land");
            return true;
        }

        if (land.isArea()) {
            if (args.length == 1 && args[0].equals("gui")) {
                new ClaimedAreasMenu(player, land);
                return true;
            }

            Messages.send(player, "commands.claimlist.areas_summary", land.getName(), AreaManager.getAreaCount(land));
            return true;
        }

        if (args.length == 1 && args[0].equals("gui")) {
            new ClaimedChunksMenu(player, land);
            return true;
        }

        Messages.send(player, "commands.claimlist.chunks_summary", land.getName(), ChunkManager.getChunkCount(land));

        return true;
    }
}
