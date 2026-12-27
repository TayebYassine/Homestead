package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.gui.menus.land.LandLevels;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LevelsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Sub-command ({@code /hs levels}) that opens the level overview of the current land.
 */
public final class LevelsSubCmd extends SubCommandBuilder {

    /* Creates the levels subcommand. */
    public LevelsSubCmd() {
        super("levels");
        setLandPermission();
        setUsages(List.of("/hs levels"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()) {
            Messages.send(player, "commands.levels.feature_disabled");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.levels.no_selected_land");
            return true;
        }

        LevelManager.getOrCreateLevel(land.getUniqueId());

        new LandLevels(player, land, player::closeInventory);

        return true;
    }
}
