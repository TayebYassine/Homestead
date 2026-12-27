package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.land.Rewards;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs rewards}) that opens the rewards menu of the current land.
 */
public final class RewardsSubCmd extends SubCommandBuilder {

    /* Creates the rewards subcommand. */
    public RewardsSubCmd() {
        super("rewards");
        setLandPermission();
        setUsages(List.of("/hs rewards"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands).isRewardsEnabled()) {
            Messages.send(player, "commands.rewards.feature_disabled");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.rewards.no_selected_land");
            return true;
        }

        new Rewards(player, land, player::closeInventory);

        return true;
    }
}
