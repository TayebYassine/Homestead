package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs borders}) that toggles the visual display of land chunk borders.
 */
public final class BordersSubCmd extends SubCommandBuilder {

    /* Creates the borders subcommand. */
    public BordersSubCmd() {
        super("borders");
        setLandPermission();
        setUsages(List.of("/hs borders (stop)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands).isBordersEnabled()) {
            Messages.send(player, "commands.borders.feature_disabled");
            return true;
        }

        if (Homestead.CLAIM_TYPE == LandType.AREA) {
            Messages.send(player, "commands.borders.chunk_lands_only");
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("stop")) {
            ChunkBorder.stop(player);

            Messages.send(player, "commands.borders.border_viewer_disabled");

            return true;
        }

        ChunkBorder.show(player);

        Messages.send(player, "commands.borders.border_viewer_enabled");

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
            suggestions.add("stop");
        }

        return suggestions;
    }
}
